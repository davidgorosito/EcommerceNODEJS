package com.asistentevoz.app

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Reminders
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

data class CalendarInfo(
    val id: Long,
    val name: String,
    val account: String,
    val isGoogle: Boolean,
    val isPrimary: Boolean,
)

/**
 * Escribe en los calendarios del teléfono. Los calendarios de Google que están en el teléfono
 * se sincronizan solos con Google Calendar cuando hay conexión; la app no necesita Internet.
 */
class CalendarRepository(private val context: Context) {

    fun writableCalendars(): List<CalendarInfo> {
        val projection = arrayOf(
            Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME,
            Calendars.ACCOUNT_TYPE, Calendars.IS_PRIMARY, Calendars.OWNER_ACCOUNT,
        )
        val selection = "${Calendars.CALENDAR_ACCESS_LEVEL} >= ? AND ${Calendars.VISIBLE} = 1"
        val args = arrayOf(Calendars.CAL_ACCESS_CONTRIBUTOR.toString())
        val result = context.contentResolver.query(Calendars.CONTENT_URI, projection, selection, args, null)?.use { c ->
            buildList {
                while (c.moveToNext()) {
                    val account = c.getString(2).orEmpty()
                    val primaryFlag = !c.isNull(4) && c.getInt(4) == 1
                    add(
                        CalendarInfo(
                            id = c.getLong(0),
                            name = c.getString(1) ?: account,
                            account = account,
                            isGoogle = c.getString(3) == GOOGLE_ACCOUNT_TYPE,
                            isPrimary = primaryFlag || account == c.getString(5),
                        ),
                    )
                }
            }
        } ?: emptyList()
        return result.sortedWith(compareByDescending<CalendarInfo> { it.isGoogle }.thenByDescending { it.isPrimary })
    }

    /** El calendario elegido en Ajustes o, si no hay, el principal de Google. */
    fun chooseCalendar(preferredId: Long): CalendarInfo? {
        val all = writableCalendars()
        return all.firstOrNull { it.id == preferredId } ?: all.firstOrNull()
    }

    /** Crea el evento y devuelve su id. [time] nulo = todo el día. */
    fun insertEvent(
        calendarId: Long,
        title: String,
        description: String,
        date: LocalDate,
        time: LocalTime?,
        reminderMinutes: Int?,
    ): Long {
        val values = ContentValues().apply {
            put(Events.CALENDAR_ID, calendarId)
            put(Events.TITLE, title)
            put(Events.DESCRIPTION, description)
            if (time == null) {
                put(Events.ALL_DAY, 1)
                put(Events.EVENT_TIMEZONE, "UTC")
                put(Events.DTSTART, date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
                put(Events.DTEND, date.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
            } else {
                val zone = ZoneId.systemDefault()
                val start = LocalDateTime.of(date, time).atZone(zone)
                put(Events.EVENT_TIMEZONE, zone.id)
                put(Events.DTSTART, start.toInstant().toEpochMilli())
                put(Events.DTEND, start.plusMinutes(DEFAULT_DURATION_MINUTES).toInstant().toEpochMilli())
            }
        }
        val uri = context.contentResolver.insert(Events.CONTENT_URI, values)
            ?: error("El calendario rechazó el evento")
        val eventId = ContentUris.parseId(uri)
        if (reminderMinutes != null) {
            val reminder = ContentValues().apply {
                put(Reminders.EVENT_ID, eventId)
                put(Reminders.MINUTES, reminderMinutes)
                put(Reminders.METHOD, Reminders.METHOD_ALERT)
            }
            context.contentResolver.insert(Reminders.CONTENT_URI, reminder)
        }
        return eventId
    }

    private companion object {
        const val GOOGLE_ACCOUNT_TYPE = "com.google"
        const val DEFAULT_DURATION_MINUTES = 60L
    }
}
