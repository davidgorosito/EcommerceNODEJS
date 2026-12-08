package com.asistentevoz.app

import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract

/**
 * Abre otras apps con todo listo. Cada función devuelve un mensaje de error, o null si salió bien.
 * WhatsApp y el correo quedan abiertos con el texto escrito: el usuario toca Enviar.
 */
object Launchers {

    private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")

    fun whatsApp(context: Context, number: String?, message: String): String? {
        val pkg = WHATSAPP_PACKAGES.firstOrNull { isInstalled(context, it) }
            ?: return "WhatsApp no está instalado en este teléfono."
        val intent = if (number != null) {
            Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=$number&text=${Uri.encode(message)}"))
        } else {
            // Sin contacto: WhatsApp muestra la lista de chats para elegir.
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
        }
        return start(context, intent.setPackage(pkg), "No pude abrir WhatsApp.")
    }

    fun email(context: Context, to: String, subject: String, body: String): String? {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
            if (to.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(to.trim()))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        return start(context, intent, "No encontré una app de correo (Gmail).")
    }

    fun calendarEvent(context: Context, eventId: Long): String? {
        val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
        return start(context, Intent(Intent.ACTION_VIEW, uri), "No pude abrir el calendario.")
    }

    fun shareText(context: Context, text: String): String? {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        return start(context, Intent.createChooser(send, "Compartir nota"), "No hay apps para compartir.")
    }

    private fun isInstalled(context: Context, pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    private fun start(context: Context, intent: Intent, errorMessage: String): String? = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        null
    } catch (e: ActivityNotFoundException) {
        errorMessage
    }
}
