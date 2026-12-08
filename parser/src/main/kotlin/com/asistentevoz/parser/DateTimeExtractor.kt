package com.asistentevoz.parser

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

internal data class DateTimeResult(val date: LocalDate?, val time: LocalTime?) {
    val isEmpty: Boolean get() = date == null && time == null
}

/**
 * Encuentra y consume expresiones de fecha y hora en español rioplatense:
 * "mañana a las 10", "el viernes a las 3 de la tarde", "en media hora", "el 15 de diciembre".
 */
internal class DateTimeExtractor(private val now: LocalDateTime) {

    private val today: LocalDate = now.toLocalDate()

    private var date: LocalDate? = null
    private var hour: Int? = null
    private var minute = 0
    private var period: String? = null
    private var meridiem: String? = null
    private var exact: LocalDateTime? = null

    fun extract(m: Masked): DateTimeResult {
        takeRelative(m)
        takeTime(m)
        takePeriods(m)
        takeDates(m)
        return resolve()
    }

    private fun takeRelative(m: Masked) {
        val r = m.take(RELATIVE) ?: return
        val amount = r.groupValues[1]
        val unit = r.groupValues[2]
        val plusHalf = r.groupValues[3].isNotEmpty()
        val n = (if (amount == "media") 0 else SpanishNumbers.parse(amount) ?: 1).toLong()
        when {
            unit.startsWith("minuto") -> exact = now.plusMinutes(n)
            unit.startsWith("hora") -> {
                val minutes = if (amount == "media") 30 else n * 60 + if (plusHalf) 30 else 0
                exact = now.plusMinutes(minutes)
            }
            unit.startsWith("dia") -> date = today.plusDays(n)
            unit.startsWith("semana") -> date = today.plusWeeks(n)
        }
    }

    private fun takeTime(m: Masked) {
        m.take(CLOCK)?.let { r ->
            setHour(r.groupValues[1].toInt(), r.groupValues[2].toInt())
            meridiemOf(r.groupValues[3])
            return
        }
        m.take(SPOKEN_TIME)?.let { r ->
            val h = SpanishNumbers.parse(r.groupValues[1]) ?: return
            val plus = r.groupValues[2]
            val minus = r.groupValues[3]
            when {
                plus.isNotEmpty() -> setHour(h, minutesWord(plus))
                minus.isNotEmpty() -> setHour((h + 23) % 24, 60 - minutesWord(minus))
                else -> setHour(h, 0)
            }
            meridiemOf(r.groupValues[4])
            return
        }
        m.take(BARE_HOURS)?.let { r -> setHour(r.groupValues[1].toInt(), 0); return }
        m.take(BARE_MERIDIEM)?.let { r ->
            setHour(r.groupValues[1].toInt(), 0)
            meridiemOf(r.groupValues[2])
        }
    }

    private fun takePeriods(m: Masked) {
        if (m.take(NOON) != null) {
            setHour(12, 0)
            period = "mediodia"
        }
        m.take(THIS_PERIOD)?.let { r ->
            date = today
            period = periodOf(r.groupValues[1])
        }
        m.take(PERIOD)?.let { r -> period = periodOf(r.groupValues[1]) }
    }

    private fun takeDates(m: Masked) {
        when {
            m.take(DAY_AFTER_TOMORROW) != null -> date = today.plusDays(2)
            m.take(TOMORROW) != null -> date = today.plusDays(1)
            m.take(TODAY) != null -> date = today
        }
        m.take(WEEKDAY)?.let { r ->
            val target = WEEKDAYS.getValue(r.groupValues[2])
            var ahead = (target.value - today.dayOfWeek.value + 7) % 7
            if (ahead == 0 && !r.groupValues[1].startsWith("este")) ahead = 7
            date = today.plusDays(ahead.toLong())
        }
        m.take(DAY_MONTH)?.let { r ->
            val day = SpanishNumbers.parse(r.groupValues[1]) ?: return@let
            val month = MONTHS.indexOf(r.groupValues[2]).let { if (it >= 12) 9 else it + 1 }
            val explicitYear = r.groupValues[3].toIntOrNull()
            var d = safeDate(explicitYear ?: today.year, month, day)
            if (explicitYear == null && d.isBefore(today)) d = safeDate(today.year + 1, month, day)
            date = d
        }
        if (date == null) {
            m.take(DAY_ONLY)?.let { r ->
                val day = SpanishNumbers.parse(r.groupValues[1])
                if (day != null && day in 1..31) {
                    var d = safeDate(today.year, today.monthValue, day)
                    if (d.isBefore(today)) {
                        val next = YearMonth.from(today).plusMonths(1)
                        d = safeDate(next.year, next.monthValue, day)
                    }
                    date = d
                }
            }
        }
        if (m.take(NEXT_WEEK) != null && date == null) date = today.plusWeeks(1)
        if (m.take(NEXT_MONTH) != null && date == null) date = today.plusMonths(1)
    }

    private fun resolve(): DateTimeResult {
        exact?.let {
            return DateTimeResult(it.toLocalDate(), it.toLocalTime().withSecond(0).withNano(0))
        }
        val time = hour?.let { LocalTime.of(adjustHour(it), minute) }
            ?: period?.let { DEFAULT_PERIOD_TIME[it] }
        val resolvedDate = date ?: time?.let { if (it.isAfter(now.toLocalTime())) today else today.plusDays(1) }
        return DateTimeResult(resolvedDate, time)
    }

    private fun adjustHour(h: Int): Int = when {
        period == "mediodia" -> h
        meridiem == "pm" && h < 12 -> h + 12
        meridiem == "am" && h == 12 -> 0
        (period == "tarde" || period == "noche") && h < 12 -> h + 12
        period == null && meridiem == null && h in 1..7 -> h + 12
        else -> h
    }

    private fun setHour(h: Int, min: Int) {
        if (h in 0..23 && min in 0..59) {
            hour = h
            minute = min
        }
    }

    private fun meridiemOf(s: String) {
        if (s.isBlank()) return
        meridiem = if (s.startsWith("p")) "pm" else "am"
    }

    private fun minutesWord(s: String): Int = when (s) {
        "media" -> 30
        "cuarto" -> 15
        else -> SpanishNumbers.parse(s) ?: 0
    }

    private fun periodOf(s: String): String = if (s.startsWith("ma")) "manana" else s

    private fun safeDate(year: Int, month: Int, day: Int): LocalDate {
        val ym = YearMonth.of(year, month)
        return ym.atDay(day.coerceIn(1, ym.lengthOfMonth()))
    }

    private companion object {
        val N = SpanishNumbers.PATTERN
        const val MER = "(a\\.? ?m\\.?|p\\.? ?m\\.?)(?![a-zñ])"
        const val MANANA = "ma[ñn]ana"

        val RELATIVE = Regex("\\b(?:en|dentro de) ($N|media) (minutos?|horas?|dias?|semanas?)( y media)?\\b")
        val CLOCK = Regex(
            "\\b(?:(?:a|para|desde|tipo|hasta) (?:las|la) |las )?(\\d{1,2})[:.](\\d{2})" +
                "(?: ?(?:hs|horas|h)\\b)?(?: ?$MER)?",
        )
        val SPOKEN_TIME = Regex(
            "\\b(?:a|para|desde|tipo|como a|hasta) (?:las|la) ($N)" +
                "(?: y (media|cuarto|$N)| menos (cuarto|$N))?" +
                "(?: ?(?:hs|horas|h)\\b)?(?: ?$MER| en punto\\b)?",
        )
        val BARE_HOURS = Regex("\\b(\\d{1,2}) ?(?:hs|horas)\\b")
        val BARE_MERIDIEM = Regex("\\b(\\d{1,2}) ?$MER")
        val NOON = Regex("\\b(?:al|a el|para el|el) mediodia\\b")
        val THIS_PERIOD = Regex("\\besta ($MANANA|tarde|noche)\\b")
        val PERIOD = Regex("\\b(?:de|a|por|en) la ($MANANA|tarde|noche)\\b")
        val DAY_AFTER_TOMORROW = Regex("\\bpasado $MANANA\\b")
        val TOMORROW = Regex("\\b$MANANA\\b")
        val TODAY = Regex("\\bhoy\\b")
        val WEEKDAY = Regex(
            "\\b((?:para )?el |este |el proximo |proximo )?" +
                "(lunes|martes|miercoles|jueves|viernes|sabado|domingo)( que viene| proximo)?\\b",
        )
        val MONTHS = listOf(
            "enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto",
            "septiembre", "octubre", "noviembre", "diciembre", "setiembre",
        )
        val DAY_MONTH = Regex(
            "\\b(?:(?:para )?el )?(?:dia )?($N) de (${MONTHS.joinToString("|")})(?: (?:de|del) (\\d{4}))?\\b",
        )
        val DAY_ONLY = Regex("\\b(?:para )?el (?:dia )?($N)(?! ?(?:de |:|hs|horas))")
        val NEXT_WEEK = Regex("\\b(?:la )?(?:semana que viene|proxima semana)\\b")
        val NEXT_MONTH = Regex("\\b(?:el )?(?:mes que viene|proximo mes)\\b")

        val WEEKDAYS = mapOf(
            "lunes" to DayOfWeek.MONDAY, "martes" to DayOfWeek.TUESDAY,
            "miercoles" to DayOfWeek.WEDNESDAY, "jueves" to DayOfWeek.THURSDAY,
            "viernes" to DayOfWeek.FRIDAY, "sabado" to DayOfWeek.SATURDAY,
            "domingo" to DayOfWeek.SUNDAY,
        )
        val DEFAULT_PERIOD_TIME = mapOf(
            "manana" to LocalTime.of(9, 0),
            "tarde" to LocalTime.of(15, 0),
            "noche" to LocalTime.of(20, 0),
            "mediodia" to LocalTime.of(12, 0),
        )
    }
}
