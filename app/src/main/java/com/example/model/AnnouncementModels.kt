package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

/**
 * Mensaje o anuncio compartido en el chat exclusivo de Líderes de Semilla y Administradores
 * (`/announcements/{messageId}`).
 */
@Keep
@IgnoreExtraProperties
data class AnnouncementMessage(
    @DocumentId val id: String = "",
    val text: String = "",
    val important: Boolean = false,
    val senderUid: String = "",
    val senderName: String = "",
    val senderRole: String = UserRole.SEMILLA_LEADER.value,
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val parsedSenderRole: UserRole
        get() = UserRole.fromRaw(senderRole)

    val sentDate: Date?
        get() = createdAtMillis.takeIf { it > 0L }?.let(::Date) ?: createdAt?.toDate()

    val effectiveMillis: Long
        get() = createdAtMillis.takeIf { it > 0L } ?: (createdAt?.toDate()?.time ?: 0L)
}

/**
 * Lógica pura para calcular mensajes no leídos por un usuario.
 */
object AnnouncementUnreadCounter {
    fun countUnread(
        messages: List<AnnouncementMessage>,
        currentUserId: String,
        lastReadAtMillis: Long
    ): Int {
        if (currentUserId.isBlank()) return 0
        return messages.count { msg ->
            msg.senderUid != currentUserId && msg.effectiveMillis > lastReadAtMillis
        }
    }

    fun latestTimestampMillis(messages: List<AnnouncementMessage>): Long {
        return messages.maxOfOrNull { it.effectiveMillis } ?: 0L
    }
}
