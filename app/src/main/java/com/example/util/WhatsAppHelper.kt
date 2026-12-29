package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

enum class WhatsAppTemplate(val label: String) {
    WELCOME("Bienvenida"),
    PRAYER("Oración"),
    INVITATION("Invitación")
}

object WhatsAppHelper {
    private const val PACKAGE_WHATSAPP = "com.whatsapp"
    private const val PACKAGE_WHATSAPP_BUSINESS = "com.whatsapp.w4b"

    /**
     * Normaliza un teléfono humano (+52 55-1234-5678, (503) 7123-4567, 0052...)
     * a dígitos limpios para usar con WhatsApp (`api.whatsapp.com/send`).
     */
    fun normalizePhoneForWhatsApp(rawPhone: String): String? {
        val trimmed = rawPhone.trim()
        val withoutDoubleZero = if (trimmed.startsWith("00")) trimmed.drop(2) else trimmed
        val digits = withoutDoubleZero.filter { it.isDigit() }
        return digits.takeIf { it.length >= 7 }
    }

    fun buildTemplateMessage(
        template: WhatsAppTemplate,
        fullName: String,
        eventOrService: String,
        semillaName: String? = null,
        semillaAddress: String? = null
    ): String {
        val firstName = fullName.trim()
            .substringBefore(" ")
            .ifBlank { "amigo/a" }
        val eventText = eventOrService.trim().ifBlank { "nuestra reunión" }
        val cleanSemilla = semillaName?.trim()?.takeIf { it.isNotEmpty() }
        val cleanAddress = semillaAddress?.trim()?.takeIf { it.isNotEmpty() }
        val semillaLine = buildString {
            if (cleanSemilla != null) {
                append(" Te invitamos a nuestra Semilla Hogar «$cleanSemilla»")
                if (cleanAddress != null) {
                    append(" ($cleanAddress)")
                }
                append(".")
            }
        }

        return when (template) {
            WhatsAppTemplate.WELCOME ->
                "¡Hola $firstName! Te saludamos con cariño del equipo de CAPES JUDA. Qué alegría tu decisión de fe en $eventText. Estamos orando por ti y a tu disposición.$semillaLine"
            WhatsAppTemplate.PRAYER ->
                "¡Hola $firstName! Te saludamos de CAPES JUDA. Seguimos orando por ti esta semana. ¿Hay algún motivo especial por el que podamos orar?"
            WhatsAppTemplate.INVITATION ->
                "¡Hola $firstName! Nos encantará verte en nuestra próxima reunión de iglesia. Cuenta con nosotros para acompañarte en tus primeros pasos.$semillaLine"
        }
    }

    fun buildWhatsAppUri(digits: String, message: String): Uri {
        val trimmedMsg = message.trim()
        val builder = Uri.parse("https://api.whatsapp.com/send")
            .buildUpon()
            .appendQueryParameter("phone", digits)
        if (trimmedMsg.isNotEmpty()) {
            builder.appendQueryParameter("text", trimmedMsg)
        }
        return builder.build()
    }

    fun openWhatsAppChat(
        context: Context,
        rawPhone: String,
        message: String
    ): Result<Unit> {
        val digits = normalizePhoneForWhatsApp(rawPhone)
            ?: return Result.failure(
                IllegalArgumentException("El número de teléfono no es válido para WhatsApp.")
            )

        val uri = buildWhatsAppUri(digits, message)
        val installedWhatsApp = findInstalledWhatsAppPackage(context.packageManager)

        if (installedWhatsApp != null) {
            val targetedIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage(installedWhatsApp)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(targetedIntent)
                return Result.success(Unit)
            } catch (_: ActivityNotFoundException) {
                // Continuar al fallback web/universal abajo
            }
        }

        val fallbackIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(fallbackIntent)
            Result.success(Unit)
        } catch (_: ActivityNotFoundException) {
            Result.failure(
                IllegalStateException("No se encontró WhatsApp ni un navegador compatible en este dispositivo.")
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun findInstalledWhatsAppPackage(packageManager: PackageManager): String? {
        return listOf(PACKAGE_WHATSAPP, PACKAGE_WHATSAPP_BUSINESS).firstOrNull { pkg ->
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    packageManager.getPackageInfo(pkg, 0)
                }
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }
    }
}
