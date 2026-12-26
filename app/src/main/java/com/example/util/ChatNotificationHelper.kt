package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Administra la notificación del chat de anuncios y el contador numérico (badge)
 * en el icono de la aplicación en el teléfono.
 */
object ChatNotificationHelper {
    const val CHANNEL_ID = "capes_juda_announcements"
    const val NOTIFICATION_ID = 4107
    const val EXTRA_OPEN_CHAT = "extra_open_announcements_chat"

    private const val PREFS_NAME = "capes_juda_chat_prefs"
    private const val KEY_LAST_READ_PREFIX = "last_read_at_millis_"

    fun getLocalLastReadMillis(context: Context, userId: String): Long {
        if (userId.isBlank()) return 0L
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_READ_PREFIX + userId, 0L)
    }

    fun saveLocalLastReadMillis(context: Context, userId: String, millis: Long) {
        if (userId.isBlank()) return
        val current = getLocalLastReadMillis(context, userId)
        if (millis > current) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_READ_PREFIX + userId, millis)
                .apply()
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.chat_notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.chat_notification_channel_desc)
                setShowBadge(true)
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    /**
     * Publica o actualiza la notificación con el número exacto de mensajes no leídos
     * para mostrar el badge numérico en el icono del launcher (compatible con Android 8+).
     * Si [unreadCount] <= 0, cancela la notificación para limpiar el icono.
     */
    fun updateUnreadBadge(
        context: Context,
        unreadCount: Int,
        latestSenderName: String?,
        latestMessagePreview: String?,
        shouldAlert: Boolean
    ) {
        val notificationManager = NotificationManagerCompat.from(context)
        if (unreadCount <= 0) {
            notificationManager.cancel(NOTIFICATION_ID)
            return
        }
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CHAT, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (unreadCount == 1) {
            context.getString(R.string.chat_notification_title_single)
        } else {
            context.getString(R.string.chat_notification_title_plural, unreadCount)
        }
        val previewText = buildString {
            if (!latestSenderName.isNullOrBlank()) {
                append(latestSenderName.trim())
                append(": ")
            }
            append(
                latestMessagePreview?.trim()?.take(140)
                    ?.ifBlank { context.getString(R.string.chat_notification_fallback_body) }
                    ?: context.getString(R.string.chat_notification_fallback_body)
            )
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_announcement)
            .setContentTitle(title)
            .setContentText(previewText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(previewText))
            .setNumber(unreadCount)
            .setBadgeIconType(NotificationCompat.BADGE_ICON_SMALL)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setOnlyAlertOnce(!shouldAlert)
            .setSilent(!shouldAlert)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            notificationManager.notify(NOTIFICATION_ID, notification)
        }
    }

    fun clearBadge(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
}
