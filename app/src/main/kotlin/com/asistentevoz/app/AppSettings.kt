package com.asistentevoz.app

import android.content.Context
import androidx.core.content.edit

/** Preferencias guardadas en el teléfono. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    /** Código de país para armar números de WhatsApp que no lo tienen (54 = Argentina). */
    var countryCode: String
        get() = prefs.getString(KEY_COUNTRY, DEFAULT_COUNTRY) ?: DEFAULT_COUNTRY
        set(value) = prefs.edit { putString(KEY_COUNTRY, value.filter(Char::isDigit)) }

    /** Guardar cada nota también como evento de todo el día en Google Calendar. */
    var notesToCalendar: Boolean
        get() = prefs.getBoolean(KEY_NOTES_TO_CALENDAR, true)
        set(value) = prefs.edit { putBoolean(KEY_NOTES_TO_CALENDAR, value) }

    /** Empezar a escuchar apenas se abre la app. */
    var listenOnStart: Boolean
        get() = prefs.getBoolean(KEY_LISTEN_ON_START, true)
        set(value) = prefs.edit { putBoolean(KEY_LISTEN_ON_START, value) }

    /** Calendario elegido; -1 = elegir automáticamente el principal de Google. */
    var calendarId: Long
        get() = prefs.getLong(KEY_CALENDAR, -1L)
        set(value) = prefs.edit { putLong(KEY_CALENDAR, value) }

    private companion object {
        const val DEFAULT_COUNTRY = "54"
        const val KEY_COUNTRY = "country"
        const val KEY_NOTES_TO_CALENDAR = "notes_to_calendar"
        const val KEY_LISTEN_ON_START = "listen_on_start"
        const val KEY_CALENDAR = "calendar_id"
    }
}
