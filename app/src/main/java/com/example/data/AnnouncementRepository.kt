package com.example.data

import com.example.model.AnnouncementMessage
import com.example.model.SyncedCollection
import com.example.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Repositorio de anuncios y chat interno exclusivo para Super Administrador,
 * Administradores y Líderes de Semilla (`/announcements/{messageId}`).
 */
class AnnouncementRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Debes iniciar sesión con Google para continuar.")
    }

    fun observeAnnouncements(currentUserId: String): Flow<SyncedCollection<AnnouncementMessage>> = flow {
        if (currentUserId.isBlank()) {
            emit(SyncedCollection(emptyList()))
            return@flow
        }
        emitAll(
            db.collection(ANNOUNCEMENTS_COLLECTION)
                .orderBy("createdAtMillis", Query.Direction.ASCENDING)
                .limitToLast(MAX_LOADED_MESSAGES)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    val list = snapshot.toObjects(
                        AnnouncementMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.effectiveMillis }
                    SyncedCollection(
                        items = list,
                        isFromCache = snapshot.metadata.isFromCache,
                        hasPendingWrites = snapshot.metadata.hasPendingWrites()
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: (error as? Exception)
                    if (rootError != null && auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(rootError, OperationType.LIST, ANNOUNCEMENTS_COLLECTION)
                    }
                    throw error
                }
        )
    }

    suspend fun sendAnnouncement(
        text: String,
        important: Boolean,
        senderName: String,
        senderRole: UserRole
    ): Result<String> {
        var path = ANNOUNCEMENTS_COLLECTION
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.isNotEmpty() && cleanText.length <= MAX_MESSAGE_LENGTH) {
                "El mensaje debe tener entre 1 y $MAX_MESSAGE_LENGTH caracteres."
            }
            require(senderRole != UserRole.MEMBER) {
                "Solo Líderes de Semilla y Administradores pueden escribir en este chat."
            }
            val cleanName = senderName.trim().ifBlank { senderRole.labelEs }.take(100)
            val safeRole = when (senderRole) {
                UserRole.SUPER_ADMIN -> UserRole.SUPER_ADMIN.value
                UserRole.LEADER -> UserRole.LEADER.value
                else -> UserRole.SEMILLA_LEADER.value
            }
            val docRef = db.collection(ANNOUNCEMENTS_COLLECTION).document()
            path = docRef.path
            val nowMillis = System.currentTimeMillis()
            val payload = mapOf(
                "text" to cleanText,
                "important" to important,
                "senderUid" to uid,
                "senderName" to cleanName,
                "senderRole" to safeRole,
                "createdAtMillis" to nowMillis,
                "createdAt" to FieldValue.serverTimestamp()
            )
            val task = docRef.set(payload)
            task.addOnFailureListener { handleFirestoreError(it, OperationType.CREATE, path) }
            withTimeoutOrNull(4000L) { task.await() }
            if (task.isComplete && !task.isSuccessful) {
                throw (task.exception ?: IllegalStateException("No se pudo enviar el mensaje."))
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(messageId: String): Result<Unit> {
        val path = "$ANNOUNCEMENTS_COLLECTION/$messageId"
        return try {
            requireUserId()
            require(messageId.isNotBlank()) { "Mensaje inválido." }
            val task = db.collection(ANNOUNCEMENTS_COLLECTION).document(messageId).delete()
            task.addOnFailureListener { handleFirestoreError(it, OperationType.DELETE, path) }
            withTimeoutOrNull(4000L) { task.await() }
            if (task.isComplete && !task.isSuccessful) {
                throw (task.exception ?: IllegalStateException("No se pudo eliminar el mensaje."))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncementsBatch(messageIds: List<String>): Result<Int> {
        return try {
            requireUserId()
            val validIds = messageIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (validIds.isEmpty()) return Result.success(0)
            var deleted = 0
            // Firestore batches allow up to 500 ops; chunk at 400 safely
            validIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.delete(db.collection(ANNOUNCEMENTS_COLLECTION).document(id))
                }
                val task = batch.commit()
                task.addOnFailureListener {
                    handleFirestoreError(it, OperationType.DELETE, ANNOUNCEMENTS_COLLECTION)
                }
                withTimeoutOrNull(8000L) { task.await() }
                if (task.isComplete && !task.isSuccessful) {
                    throw (task.exception ?: IllegalStateException("Error eliminando mensajes."))
                }
                deleted += chunk.size
            }
            Result.success(deleted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ANNOUNCEMENTS_COLLECTION)
            Result.failure(e)
        }
    }

    suspend fun markChatRead(userId: String, readAtMillis: Long): Result<Unit> {
        if (userId.isBlank()) return Result.success(Unit)
        val path = "${EvangelismRepository.USERS_COLLECTION}/$userId"
        return try {
            val safeMillis = readAtMillis.coerceAtLeast(1L)
            val task = db.collection(EvangelismRepository.USERS_COLLECTION)
                .document(userId)
                .update(
                    mapOf(
                        "lastChatReadAtMillis" to safeMillis,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            task.addOnFailureListener { handleFirestoreError(it, OperationType.UPDATE, path) }
            withTimeoutOrNull(3000L) { task.await() }
            if (task.isComplete && !task.isSuccessful) {
                throw (task.exception ?: IllegalStateException("No se pudo actualizar la lectura."))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val ANNOUNCEMENTS_COLLECTION = "announcements"
        const val MAX_MESSAGE_LENGTH = 1000
        const val MAX_LOADED_MESSAGES = 200L
    }
}
