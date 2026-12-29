package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

/**
 * Roles disponibles dentro del Ministerio de Evangelismo.
 */
enum class UserRole(val value: String, val labelEs: String) {
    SUPER_ADMIN("super_admin", "Super Administrador"),
    LEADER("leader", "Administrador"),
    SEMILLA_LEADER("semilla_leader", "Líder de Semilla"),
    DOOR_SERVER("door_server", "Servidor en puerta"),
    MEMBER("member", "Colaborador");

    val isAdminOrAbove: Boolean
        get() = this == SUPER_ADMIN || this == LEADER

    val isSemillaLeader: Boolean
        get() = this == SEMILLA_LEADER

    val isDoorServer: Boolean
        get() = this == DOOR_SERVER

    val canDeleteOwnDecisions: Boolean
        get() = isAdminOrAbove || this == SEMILLA_LEADER

    companion object {
        fun fromRaw(raw: String?): UserRole = when (raw?.lowercase()) {
            "super_admin" -> SUPER_ADMIN
            "leader", "admin" -> LEADER
            "semilla_leader", "lider_semilla" -> SEMILLA_LEADER
            "door_server", "servidor_puerta", "puerta" -> DOOR_SERVER
            else -> MEMBER
        }
    }
}

/**
 * Tipo de decisión espiritual registrada durante el culto o actividad evangelística.
 */
enum class DecisionType(val value: String, val labelEs: String, val subtitleEs: String) {
    ACCEPTANCE(
        value = "ACCEPTANCE",
        labelEs = "Aceptación",
        subtitleEs = "Recibe a Cristo por primera vez"
    ),
    RECONCILIATION(
        value = "RECONCILIATION",
        labelEs = "Reconciliación",
        subtitleEs = "Vuelve a caminar con el Señor"
    );

    companion object {
        fun fromRaw(raw: String?): DecisionType =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: ACCEPTANCE
    }
}

/**
 * Estados del ciclo de seguimiento y discipulado inicial.
 */
enum class FollowUpStatus(val value: String, val labelEs: String) {
    NEW("NEW", "Pendiente de llamada"),
    CONTACTED("CONTACTED", "Contactado"),
    VISITED("VISITED", "Visitado"),
    CONNECTED("CONNECTED", "Semilla"),
    NO_RESPONSE("NO_RESPONSE", "Sin respuesta");

    companion object {
        fun fromRaw(raw: String?): FollowUpStatus =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: NEW
    }
}

/**
 * Cuenta Gmail autorizada por el Super Administrador o Administrador (`/authorized_emails/{emailKey}`).
 */
@Keep
@IgnoreExtraProperties
data class AuthorizedEmail(
    @DocumentId val id: String = "",
    val email: String = "",
    val name: String = "",
    val role: String = UserRole.MEMBER.value,
    val active: Boolean = true,
    val canRegisterInSemilla: Boolean = false,
    val canEditAuditorium: Boolean = false,
    val canAccessDoorMode: Boolean = false,
    val phone: String? = null,
    val whatsapp: String? = null,
    val photoBase64: String? = null,
    val invitedByUid: String = "",
    val invitedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole
        get() = UserRole.fromRaw(role)

    val effectiveWhatsApp: String?
        get() = whatsapp?.trim()?.takeIf { it.isNotEmpty() }
            ?: phone?.trim()?.takeIf { it.isNotEmpty() }
}

/**
 * Perfil de integrante autorizado almacenado en `/users/{userId}`.
 */
@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = UserRole.MEMBER.value,
    val active: Boolean = true,
    val canRegisterInSemilla: Boolean = false,
    val canEditAuditorium: Boolean = false,
    val canAccessDoorMode: Boolean = false,
    val phone: String? = null,
    val whatsapp: String? = null,
    val photoBase64: String? = null,
    val lastChatReadAtMillis: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole
        get() = UserRole.fromRaw(role)

    val effectiveWhatsApp: String?
        get() = whatsapp?.trim()?.takeIf { it.isNotEmpty() }
            ?: phone?.trim()?.takeIf { it.isNotEmpty() }
}

/**
 * Nota de seguimiento pastoral almacenada en `decisions/{decisionId}.followUpNotes`.
 */
@Keep
@IgnoreExtraProperties
data class FollowUpNote(
    val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val comment: String = "",
    val createdAtMillis: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "authorUid" to authorUid,
        "authorName" to authorName,
        "comment" to comment,
        "createdAtMillis" to createdAtMillis
    )
}

/**
 * Registro principal de una persona que tomó una decisión de fe (`/decisions/{decisionId}`).
 */
@Keep
@IgnoreExtraProperties
data class Decision(
    @DocumentId val id: String = "",
    val fullName: String = "",
    val phone: String = "",
    val email: String? = null,
    val address: String? = null,
    val ageRange: String? = null,
    val decisionType: String = DecisionType.ACCEPTANCE.value,
    val eventOrService: String = "",
    val prayerRequest: String? = null,
    val registeredByUid: String = "",
    val registeredByName: String = "",
    val assignedToUid: String? = null,
    val assignedToName: String? = null,
    val semillaId: String? = null,
    val semillaName: String? = null,
    val semillaLatitude: Double? = null,
    val semillaLongitude: Double? = null,
    val followUpStatus: String = FollowUpStatus.NEW.value,
    val followUpNotes: List<FollowUpNote> = emptyList(),
    val registeredAtMillis: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedDecisionType: DecisionType
        get() = DecisionType.fromRaw(decisionType)

    val parsedStatus: FollowUpStatus
        get() = FollowUpStatus.fromRaw(followUpStatus)

    val registrationDate: Date?
        get() = registeredAtMillis?.takeIf { it > 0L }?.let(::Date) ?: createdAt?.toDate()
}

/**
 * Datos de entrada capturados desde el formulario rápido de "Nueva decisión".
 */
data class DecisionDraft(
    val fullName: String,
    val phone: String,
    val email: String?,
    val address: String? = null,
    val ageRange: String?,
    val decisionType: DecisionType,
    val eventOrService: String,
    val prayerRequest: String?,
    val selfAssign: Boolean = false,
    val semillaId: String? = null,
    val semillaName: String? = null,
    val semillaLatitude: Double? = null,
    val semillaLongitude: Double? = null,
    val registeredAtMillis: Long = System.currentTimeMillis()
)

/**
 * Estado de autorización de acceso tras autenticar con Google.
 */
sealed interface AccessStatus {
    data object Loading : AccessStatus
    data class Authorized(val profile: UserProfile) : AccessStatus
    data class Unauthorized(val email: String, val reason: String) : AccessStatus
    data class Error(val message: String) : AccessStatus
}

/**
 * Estado reactivo de un documento en tiempo real para distinguir pendiente vs eliminado.
 */
sealed interface LiveDocState<out T> {
    data object Pending : LiveDocState<Nothing>
    data class Exists<T>(val data: T) : LiveDocState<T>
    data object Missing : LiveDocState<Nothing>
}

/**
 * Estado agregado con metadatos de sincronización offline/nube de Firestore.
 */
data class SyncedCollection<T>(
    val items: List<T>,
    val isFromCache: Boolean = false,
    val hasPendingWrites: Boolean = false
)

/**
 * Contadores clave para el Panel de Resumen del Administrador.
 */
data class MinistryMetrics(
    val totalDecisions: Int = 0,
    val totalAcceptances: Int = 0,
    val totalReconciliations: Int = 0,
    val pendingContact: Int = 0,
    val inProgressCount: Int = 0,
    val connectedCount: Int = 0,
    val noResponseCount: Int = 0,
    val unassignedCount: Int = 0,
    val byEvent: List<Pair<String, Int>> = emptyList(),
    val byVolunteer: List<Pair<String, Int>> = emptyList()
)

/**
 * Estado genérico de interfaz para cargas reactivas.
 */
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
