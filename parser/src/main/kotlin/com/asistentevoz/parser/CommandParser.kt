package com.asistentevoz.parser

import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Interpreta una frase dictada en español y la convierte en un [Command].
 * Funciona sin conexión: son reglas locales, no hay IA en la nube.
 */
class CommandParser(private val clock: () -> LocalDateTime = { LocalDateTime.now() }) {

    fun parse(input: String): Command {
        val text = TextNorm.collapseSpaces(input)
        if (text.isEmpty()) return Command.Unknown(text)
        return parseExplicitNote(text)
            ?: MessageParsers.parseWhatsApp(text)
            ?: MessageParsers.parseEmail(text)
            ?: parseEvent(text)
            ?: Command.Unknown(text)
    }

    private fun parseExplicitNote(text: String): Command.SaveNote? {
        val m = Masked(text)
        val r = m.find(NOTE_START) ?: return null
        m.remove(r.range)
        val body = TextNorm.capitalize(m.remaining().trimStart(':', ',', '.', '-', ' '))
        return if (body.isEmpty()) null else Command.SaveNote(body)
    }

    private fun parseEvent(text: String): Command? {
        val now = clock()
        val m = Masked(text)
        val dt = DateTimeExtractor(now).extract(m)
        val calendarMentioned = m.take(IN_CALENDAR) != null

        var kind = EventKind.EVENT
        var trigger = calendarMentioned
        var noteVerb = false
        var changed = true
        while (changed) {
            changed = false
            for ((regex, effect) in LEADING) {
                val r = m.find(regex) ?: continue
                if (r.value.isBlank()) continue
                m.remove(r.range)
                changed = true
                when (effect) {
                    Effect.REMINDER -> { kind = EventKind.REMINDER; trigger = true }
                    Effect.TASK -> { kind = EventKind.TASK; trigger = true }
                    Effect.EVENT, Effect.VERB -> trigger = true
                    Effect.NOTE_VERB -> noteVerb = true
                    Effect.NONE -> Unit
                }
            }
        }

        val title = cleanTitle(m.remaining())
        if (noteVerb && !trigger && dt.isEmpty) {
            return if (title.isEmpty()) null else Command.SaveNote(title)
        }
        if (!trigger && dt.isEmpty && !noteVerb) return null

        val date = dt.date ?: now.toLocalDate()
        val time = dt.time ?: if (kind == EventKind.REMINDER && dt.date != null) LocalTime.of(9, 0) else null
        val reminder = when {
            time == null -> null
            kind == EventKind.REMINDER -> 0
            else -> 10
        }
        val finalTitle = title.ifEmpty { if (kind == EventKind.TASK) "Tarea" else "Recordatorio" }
        return Command.CreateEvent(finalTitle, kind, date, time, reminder)
    }

    private fun cleanTitle(raw: String): String {
        var t = raw
        var previous: String
        do {
            previous = t
            t = t.replace(TRAILING_JUNK, "").replace(LEADING_JUNK, "").trim()
        } while (t != previous)
        return TextNorm.capitalize(t)
    }

    private enum class Effect { NONE, REMINDER, TASK, EVENT, VERB, NOTE_VERB }

    private companion object {
        val NOTE_START = Regex(
            "^\\s*(?:(?:por favor|che|bueno|dale)[\\s,]+)?(?:(?:tengo|se me ocurrio)\\s+)?" +
                "(?:(?:anotame|anotar|anota|apuntame|apuntar|apunta|guardame|guardar|guarda|" +
                "toma|tomar|creame|crear|crea|agregame|agregar|agrega)\\s+)?" +
                "(?:(?:una|un|esta|la)\\s+)?(?:nueva\\s+)?(?:nota|idea)s?\\b\\s*[:,.-]?\\s*" +
                "(?:(?:que|de|sobre|para)\\b)?",
        )
        val IN_CALENDAR = Regex("\\b(?:en|a) (?:el|mi|la|mi) (?:calendario|agenda)\\b")

        val LEADING: List<Pair<Regex, Effect>> = listOf(
            Regex("^\\s*(?:por favor|porfa|che|oye|hey|ok|okay|bueno|dale)\\b[\\s,]*") to Effect.NONE,
            Regex(
                "^\\s*(?:recordame|recuerdame|recordarme|recorda|acordame|avisame)\\b" +
                    "(?:\\s+(?:que|de|para)\\b)?",
            ) to Effect.REMINDER,
            Regex(
                "^\\s*(?:agendame|agendalo|agendar|agenda|programame|programar|programa|poneme|ponme|" +
                    "poner|pone|pon|agregame|agregar|agrega|creame|crear|crea|haceme|hace|guardame|guardar|guarda)\\b",
            ) to Effect.VERB,
            Regex("^\\s*(?:anotame|anotar|anota|apuntame|apuntar|apunta)\\b(?:\\s+que\\b)?") to Effect.NOTE_VERB,
            Regex("^\\s*(?:un|una|nuevo|nueva)\\b") to Effect.NONE,
            Regex("^\\s*(?:recordatorio|alarma|aviso)\\b(?:\\s+(?:de|para|que)\\b)?") to Effect.REMINDER,
            Regex("^\\s*(?:tarea|pendiente)\\b(?:\\s+(?:de|para|que)\\b)?") to Effect.TASK,
            Regex("^\\s*evento\\b(?:\\s+(?:de|para)\\b)?") to Effect.EVENT,
            Regex("^\\s*[:,.;-]+") to Effect.NONE,
        )

        val TRAILING_JUNK = Regex(
            "(?:[\\s,.;:]+(?:el|la|los|las|a|de|del|para|y|que|en|por|al|para el)?)+$",
            RegexOption.IGNORE_CASE,
        )
        val LEADING_JUNK = Regex("^(?:(?:que|de|para|y)\\s+|[,.;:-]\\s*)", RegexOption.IGNORE_CASE)
    }
}
