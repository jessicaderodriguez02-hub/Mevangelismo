package com.example.data

import com.example.model.Decision
import com.example.model.DecisionType
import com.example.model.Semilla
import com.example.model.SemillaDraft
import com.example.model.SemillaGeo
import com.example.model.SemillaLogoStyle
import com.example.model.SyncedCollection
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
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
 * Repositorio para gestionar grupos en hogares ("Semillas") en `/semillas/{semillaId}`.
 */
class SemillaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Debes iniciar sesión con Google para continuar.")
    }

    fun observeSemillas(currentUserId: String): Flow<SyncedCollection<Semilla>> = flow {
        if (currentUserId.isBlank()) {
            emit(SyncedCollection(emptyList()))
            return@flow
        }
        emitAll(
            db.collection(EvangelismRepository.SEMILLAS_COLLECTION)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    val list = snapshot.toObjects(
                        Semilla::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<Semilla> { it.safeTotalCount }
                            .thenBy { it.name.lowercase() }
                    )
                    SyncedCollection(
                        items = list,
                        isFromCache = snapshot.metadata.isFromCache,
                        hasPendingWrites = snapshot.metadata.hasPendingWrites()
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val exceptionToLog = fsError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(
                            exceptionToLog,
                            OperationType.LIST,
                            EvangelismRepository.SEMILLAS_COLLECTION
                        )
                    }
                    throw error
                }
        )
    }

    /**
     * Crea o actualiza una Semilla (solo Administrador / Super Admin para crear o cambiar líder/nombre/estado;
     * un líder de semilla asignado puede actualizar dirección, horario, teléfono y coordenadas).
     */
    suspend fun saveSemilla(
        draft: SemillaDraft,
        isAdmin: Boolean
    ): Result<String> {
        var docPath = EvangelismRepository.SEMILLAS_COLLECTION
        return try {
            val uid = requireUserId()
            val cleanName = draft.name.trim()
            val cleanZone = draft.zone.trim()
            val cleanAddress = draft.address.trim().take(240)
            val cleanSchedule = draft.meetingSchedule.trim().take(120)
            val cleanLeaderUid = draft.leaderUid?.trim()?.takeIf { it.isNotEmpty() }
            val cleanLeaderName = draft.leaderName?.trim()?.takeIf { it.isNotEmpty() }?.take(100)
            val cleanLeaderPhone = draft.leaderPhone?.trim()?.takeIf { it.isNotEmpty() }?.take(30)

            require(cleanName.length in 2..100) {
                "El nombre de la semilla debe tener entre 2 y 100 caracteres."
            }
            require(cleanZone.length in 2..80) {
                "Selecciona o escribe el municipio o zona (2 a 80 caracteres)."
            }
            require(SemillaGeo.isValidCoordinates(draft.latitude, draft.longitude)) {
                "Ingresa coordenadas válidas (latitud entre -90 y 90, longitud entre -180 y 180)."
            }

            val collection = db.collection(EvangelismRepository.SEMILLAS_COLLECTION)
            if (draft.id.isNullOrBlank()) {
                require(isAdmin) { "Solo un Administrador puede crear nuevas semillas." }
                val docRef = collection.document()
                docPath = docRef.path
                val payload = mutableMapOf<String, Any?>(
                    "name" to cleanName,
                    "zone" to cleanZone,
                    "address" to cleanAddress.ifEmpty { null },
                    "meetingSchedule" to cleanSchedule.ifEmpty { null },
                    "latitude" to draft.latitude,
                    "longitude" to draft.longitude,
                    "leaderUid" to cleanLeaderUid,
                    "leaderName" to cleanLeaderName,
                    "leaderPhone" to cleanLeaderPhone,
                    "active" to draft.active,
                    "acceptancesCount" to 0,
                    "reconciliationsCount" to 0,
                    "totalDecisionsCount" to 0,
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                val task = docRef.set(payload)
                withTimeoutOrNull(3500L) { task.await() }
                if (task.isComplete && !task.isSuccessful) {
                    throw (task.exception ?: IllegalStateException("No se pudo crear la semilla."))
                }
                Result.success(docRef.id)
            } else {
                val docRef = collection.document(draft.id)
                docPath = docRef.path
                val updates: Map<String, Any> = if (isAdmin) {
                    mapOf(
                        "name" to cleanName,
                        "zone" to cleanZone,
                        "address" to (cleanAddress.ifEmpty { FieldValue.delete() }),
                        "meetingSchedule" to (cleanSchedule.ifEmpty { FieldValue.delete() }),
                        "latitude" to draft.latitude,
                        "longitude" to draft.longitude,
                        "leaderUid" to (cleanLeaderUid ?: FieldValue.delete()),
                        "leaderName" to (cleanLeaderName ?: FieldValue.delete()),
                        "leaderPhone" to (cleanLeaderPhone ?: FieldValue.delete()),
                        "active" to draft.active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                } else {
                    mapOf(
                        "address" to (cleanAddress.ifEmpty { FieldValue.delete() }),
                        "meetingSchedule" to (cleanSchedule.ifEmpty { FieldValue.delete() }),
                        "latitude" to draft.latitude,
                        "longitude" to draft.longitude,
                        "leaderPhone" to (cleanLeaderPhone ?: FieldValue.delete()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                }

                val task = docRef.update(updates)
                withTimeoutOrNull(3500L) { task.await() }
                if (task.isComplete && !task.isSuccessful) {
                    throw (task.exception ?: IllegalStateException("No se pudo actualizar la semilla."))
                }
                Result.success(draft.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSemilla(semillaId: String): Result<Unit> {
        val docPath = "${EvangelismRepository.SEMILLAS_COLLECTION}/$semillaId"
        return try {
            requireUserId()
            require(semillaId.isNotBlank()) { "ID de semilla inválido." }
            val task = db.collection(EvangelismRepository.SEMILLAS_COLLECTION)
                .document(semillaId)
                .delete()
            withTimeoutOrNull(3000L) { task.await() }
            if (task.isComplete && !task.isSuccessful) {
                throw (task.exception ?: IllegalStateException("No se pudo eliminar la semilla."))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Permite a un Administrador recalcular y sincronizar los contadores de cada semilla
     * a partir de los registros existentes en `/decisions`.
     */
    suspend fun recalculateCounters(
        semillas: List<Semilla>,
        allDecisions: List<Decision>
    ): Result<Int> {
        return try {
            requireUserId()
            val bySemilla = allDecisions
                .filter { !it.semillaId.isNullOrBlank() }
                .groupBy { it.semillaId.orEmpty() }

            val batch = db.batch()
            var updatedCount = 0
            semillas.forEach { semilla ->
                val linked = bySemilla[semilla.id].orEmpty()
                val acc = linked.count { it.parsedDecisionType == DecisionType.ACCEPTANCE }
                val rec = linked.count { it.parsedDecisionType == DecisionType.RECONCILIATION }
                val total = acc + rec
                val latest = linked.mapNotNull { it.registrationDate?.time }.maxOrNull()

                if (semilla.acceptancesCount != acc ||
                    semilla.reconciliationsCount != rec ||
                    semilla.totalDecisionsCount != total ||
                    (latest != null && semilla.lastDecisionAtMillis != latest)
                ) {
                    val updates = mutableMapOf<String, Any>(
                        "acceptancesCount" to acc,
                        "reconciliationsCount" to rec,
                        "totalDecisionsCount" to total,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (latest != null) {
                        updates["lastDecisionAtMillis"] = latest
                    }
                    batch.update(
                        db.collection(EvangelismRepository.SEMILLAS_COLLECTION).document(semilla.id),
                        updates
                    )
                    updatedCount++
                }
            }
            if (updatedCount > 0) {
                val task = batch.commit()
                withTimeoutOrNull(4500L) { task.await() }
                if (task.isComplete && !task.isSuccessful) {
                    throw (task.exception ?: IllegalStateException("No se pudieron recalcular las estadísticas."))
                }
            }
            Result.success(updatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, EvangelismRepository.SEMILLAS_COLLECTION)
            Result.failure(e)
        }
    }

    fun observeSemillaLogoStyle(currentUserId: String): Flow<SemillaLogoStyle> = flow {
        if (currentUserId.isBlank()) {
            emit(SemillaLogoStyle.SEMILLA)
            return@flow
        }
        emitAll(
            db.collection(APP_SETTINGS_COLLECTION)
                .document(MAP_STYLE_DOC)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    SemillaLogoStyle.fromRaw(snapshot.getString("semillaLogo"))
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(SemillaLogoStyle.SEMILLA)
                }
        )
    }

    suspend fun updateSemillaLogoStyle(style: SemillaLogoStyle): Result<Unit> {
        val docPath = "$APP_SETTINGS_COLLECTION/$MAP_STYLE_DOC"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "semillaLogo" to style.value,
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val task = db.collection(APP_SETTINGS_COLLECTION)
                .document(MAP_STYLE_DOC)
                .set(payload)
            withTimeoutOrNull(3500L) { task.await() }
            if (task.isComplete && !task.isSuccessful) {
                throw (task.exception ?: IllegalStateException("No se pudo guardar el logo seleccionado."))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        const val APP_SETTINGS_COLLECTION = "app_settings"
        const val MAP_STYLE_DOC = "map_style"
    }
}
