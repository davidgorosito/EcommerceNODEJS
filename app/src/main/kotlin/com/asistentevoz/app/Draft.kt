package com.asistentevoz.app

import com.asistentevoz.parser.EventKind
import java.time.LocalDate
import java.time.LocalTime

/** Lo que el asistente entendió, listo para que el usuario lo revise y confirme. */
sealed interface Draft {

    data class Event(
        val title: String,
        val kind: EventKind,
        val date: LocalDate,
        val time: LocalTime?,
        val reminderMinutes: Int?,
        val calendar: CalendarInfo?,
    ) : Draft

    data class Note(val text: String, val alsoCalendar: Boolean) : Draft

    data class WhatsApp(
        val query: String?,
        val matches: List<ContactMatch>,
        val selected: ContactMatch?,
        val message: String,
    ) : Draft

    data class Email(
        val query: String?,
        val matches: List<ContactMatch>,
        val to: String,
        val subject: String,
        val body: String,
    ) : Draft

    data class NotUnderstood(val text: String) : Draft
}

enum class Screen(val label: String) {
    ASSISTANT("Asistente"),
    NOTES("Notas"),
    SETTINGS("Ajustes"),
    HELP("Ayuda"),
}

data class Status(val message: String, val isError: Boolean, val eventId: Long? = null)
