package com.asistentevoz.parser

import java.time.LocalDate
import java.time.LocalTime

/** Tipo de entrada de calendario que pidió el usuario. */
enum class EventKind { EVENT, REMINDER, TASK }

/** Resultado de interpretar una frase dictada. */
sealed interface Command {

    /** Evento, recordatorio o tarea para Google Calendar. [time] nulo = todo el día. */
    data class CreateEvent(
        val title: String,
        val kind: EventKind,
        val date: LocalDate,
        val time: LocalTime?,
        val reminderMinutes: Int?,
    ) : Command

    /** Nota o idea para guardar. */
    data class SaveNote(val text: String) : Command

    /** Mensaje de WhatsApp. [recipient] es el nombre tal como se dijo (o nulo). */
    data class SendWhatsApp(val recipient: String?, val message: String) : Command

    /** Email. [recipient] es un nombre de contacto o una dirección dictada. */
    data class SendEmail(val recipient: String?, val subject: String, val body: String) : Command

    /** No se reconoció ninguna orden. */
    data class Unknown(val text: String) : Command
}
