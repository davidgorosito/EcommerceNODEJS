package com.asistentevoz.app

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Fechas en castellano: "Mañana (jueves 10 de diciembre) a las 10:00". */
object Format {
    private val locale: Locale = Locale.forLanguageTag("es-AR")
    private val dayFormat = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", locale)
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", locale)
    private val stampFormat = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", locale)

    fun date(d: LocalDate, today: LocalDate = LocalDate.now()): String {
        val full = dayFormat.format(d)
        val relative = when (d) {
            today -> "Hoy"
            today.plusDays(1) -> "Mañana"
            today.plusDays(2) -> "Pasado mañana"
            else -> null
        }
        return relative?.let { "$it ($full)" } ?: full.replaceFirstChar { it.titlecase(locale) }
    }

    fun dateTime(d: LocalDate, t: LocalTime?): String =
        date(d) + (t?.let { " a las ${timeFormat.format(it)}" } ?: " · todo el día")

    fun timestamp(epochMillis: Long): String =
        stampFormat.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))
}
