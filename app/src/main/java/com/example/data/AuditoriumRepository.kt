package com.example.data

import com.example.model.AuditoriumConfig
import com.example.model.SeatGroupInfo
import com.example.model.SeatStatus
import com.example.model.WaitingGuest
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

data class AuditoriumRemoteState(
    val seatStatuses: Map<String, SeatStatus> = emptyMap(),
    val seatNames: Map<String, String> = emptyMap(),
    val waitingGuests: List<WaitingGuest> = emptyList(),
    val seatGroups: Map<String, SeatGroupInfo> = emptyMap(),
    val exists: Boolean = false,
    val isFromCache: Boolean = false,
    val hasPendingWrites: Boolean = false,
    val updatedByName: String? = null
)

/**
 * Repositorio compartido en Cloud Firestore para el Mapa de Sillas - Auditorio (`/auditorium_maps/main`).
 * Todos los roles autorizados pueden leer, descargar, imprimir y compartir; solo Administradores
 * y usuarios autorizados (canEditAuditorium = true) pueden modificarlo.
 */
class AuditoriumRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Debes iniciar sesión con Google para continuar.")
    }

    fun observeAuditoriumMap(currentUserId: String): Flow<AuditoriumRemoteState> = flow {
        if (currentUserId.isBlank()) {
            emit(AuditoriumRemoteState())
            return@flow
        }
        val mainRef = db.collection(COLLECTION_NAME).document(MAIN_DOC_ID)
        val queueRef = db.collection(COLLECTION_NAME).document(DOOR_QUEUE_DOC_ID)
        val path = "$COLLECTION_NAME/$MAIN_DOC_ID"
        emitAll(
            combine(
                mainRef.snapshots(MetadataChanges.INCLUDE),
                queueRef.snapshots(MetadataChanges.INCLUDE)
            ) { mainSnap, queueSnap ->
                val rawMainJson = mainSnap.getString("seatsJson")
                val decodedMain = AuditoriumConfig.deserializeStateFromJson(rawMainJson)
                val resolvedQueue = if (queueSnap.exists()) {
                    AuditoriumConfig.deserializeWaitingQueueJson(queueSnap.getString("queueJson"))
                } else {
                    decodedMain.waitingGuests
                }
                val resolvedUpdatedBy = mainSnap.getString("updatedByName")?.takeIf { it.isNotBlank() }
                    ?: queueSnap.getString("updatedByName")?.takeIf { it.isNotBlank() }
                AuditoriumRemoteState(
                    seatStatuses = decodedMain.seatStatuses,
                    seatNames = decodedMain.seatNames,
                    waitingGuests = resolvedQueue,
                    seatGroups = decodedMain.seatGroups,
                    exists = mainSnap.exists() || queueSnap.exists(),
                    isFromCache = mainSnap.metadata.isFromCache || queueSnap.metadata.isFromCache,
                    hasPendingWrites = mainSnap.metadata.hasPendingWrites() || queueSnap.metadata.hasPendingWrites(),
                    updatedByName = resolvedUpdatedBy
                )
            }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: (error as? Exception)
                    if (rootError != null && auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(rootError, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveAuditoriumSeats(
        seatStatuses: Map<String, SeatStatus>,
        updatedByName: String,
        seatNames: Map<String, String> = emptyMap(),
        waitingGuests: List<WaitingGuest> = emptyList(),
        seatGroups: Map<String, SeatGroupInfo> = emptyMap()
    ): Result<Unit> {
        val path = "$COLLECTION_NAME/$MAIN_DOC_ID"
        return try {
            val uid = requireUserId()
            val serialized = AuditoriumConfig.serializeStateToJson(seatStatuses, seatNames, waitingGuests, seatGroups)
            require(serialized.length <= MAX_SEATS_JSON_LENGTH) {
                "El mapa de sillas supera el tamaño máximo permitido."
            }
            val cleanName = updatedByName.trim().ifBlank { "Equipo" }.take(100)
            val payload = mapOf(
                "seatsJson" to serialized,
                "updatedByUid" to uid,
                "updatedByName" to cleanName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val task = db.collection(COLLECTION_NAME).document(MAIN_DOC_ID).set(payload)
            task.addOnFailureListener { handleFirestoreError(it, OperationType.WRITE, path) }
            withTimeoutOrNull(4000L) { task.await() }
            if (task.isComplete && !task.isSuccessful) {
                throw (task.exception ?: IllegalStateException("No se pudo guardar el Mapa de Sillas."))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveDoorQueue(
        waitingGuests: List<WaitingGuest>,
        updatedByName: String
    ): Result<Unit> {
        val path = "$COLLECTION_NAME/$DOOR_QUEUE_DOC_ID"
        return try {
            val uid = requireUserId()
            val serialized = AuditoriumConfig.serializeWaitingQueueJson(waitingGuests)
            require(serialized.length <= MAX_SEATS_JSON_LENGTH) {
                "La lista de recepción en puerta supera el tamaño máximo permitido."
            }
            val cleanName = updatedByName.trim().ifBlank { "Puerta" }.take(100)
            val payload = mapOf(
                "queueJson" to serialized,
                "updatedByUid" to uid,
                "updatedByName" to cleanName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val task = db.collection(COLLECTION_NAME).document(DOOR_QUEUE_DOC_ID).set(payload)
            task.addOnFailureListener { handleFirestoreError(it, OperationType.WRITE, path) }
            withTimeoutOrNull(4000L) { task.await() }
            if (task.isComplete && !task.isSuccessful) {
                throw (task.exception ?: IllegalStateException("No se pudo guardar la recepción en puerta."))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val COLLECTION_NAME = "auditorium_maps"
        const val MAIN_DOC_ID = "main"
        const val DOOR_QUEUE_DOC_ID = "door_queue"
        const val MAX_SEATS_JSON_LENGTH = 20_000
    }
}
