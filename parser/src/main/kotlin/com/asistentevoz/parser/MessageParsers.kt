package com.asistentevoz.parser

/** Reconoce órdenes de WhatsApp y de email ("mandale un WhatsApp a Juan diciendo que llego tarde"). */
internal object MessageParsers {

    private const val FILLER = "(?:(?:por favor|porfa|che|oye|hey|ok|bueno|dale)[\\s,]+)?"
    private const val WA = "(?:whatsapp|whats app|whatsap|wasap|wassap|guasap|watsap|wsp|wpp)"
    private const val MAIL = "(?:e-?mail|e mail|imeil|mail|gmail|correo(?: electronico)?)"
    private const val SEND = "(?:mandale|mandales|mandarle|mandar|manda|enviale|enviarle|enviar|envia|" +
        "escribile|escribirle|escribir|escribi|escribe|redactame|redactar|redacta|redacte|mandame)"
    private const val MSG = "(?:mensaje|mensajito|msj|texto)"

    private val WA_START = Regex("^\\s*$FILLER(?:$SEND\\s+)?(?:(?:un|una)\\s+)?(?:$MSG\\s+(?:de\\s+|por\\s+)?)?$WA\\b")
    private val WA_GENERIC = Regex("^\\s*$FILLER$SEND\\s+(?:(?:un|una)\\s+)?$MSG\\b")
    private val WA_LATER = Regex("^\\s*$FILLER$SEND\\s+(?:a|al|para)\\s+.+?\\s+por\\s+$WA\\b")
    private val WA_TELL = Regex("^\\s*${FILLER}(?:decile|decirle|dile|avisale|preguntale)\\s+(?:a|al)\\s+")
    private val MAIL_START = Regex("^\\s*$FILLER(?:$SEND\\s+)?(?:(?:un|una|el|nuevo)\\s+)?$MAIL\\b")
    private val MAIL_ANYWHERE = Regex("\\b$MAIL\\b")

    private val LEADING = listOf(
        Regex("^\\s*(?:por favor|porfa|che|oye|hey|ok|bueno|dale)\\b[\\s,]*"),
        Regex("^\\s*$SEND\\b"),
        Regex("^\\s*(?:un|una|el|nuevo)\\b"),
        Regex("^\\s*$MSG\\b(?:\\s+(?:de|por))?"),
        Regex("^\\s*(?:por\\s+)?$WA\\b"),
        Regex("^\\s*(?:por\\s+)?$MAIL\\b"),
    )
    private val BY_WHATSAPP = Regex("\\s+por\\s+(?:$WA|$MSG)\\b")
    private val BY_MAIL = Regex("\\s+por\\s+$MAIL\\b")

    private const val SEP = "(?:[:,]|\\bdiciendo(?:le)?(?: que)?\\b|\\bque dice\\b|\\bque diga\\b|" +
        "\\bcon el (?:mensaje|texto)\\b|\\by (?:decile|dile)(?: que)?\\b|\\bdecile(?: que)?\\b|\\bque\\b)"
    private val RECIPIENT_AND_TEXT = Regex("^\\s*(?:(?:a|al|para)\\s+)?(.+?)\\s*$SEP\\s*(.*)$")
    private val RECIPIENT_ONLY = Regex("^\\s*(?:a|al|para)\\s+(.+?)\\s*$")
    private val TELL = Regex("^\\s*$FILLER(?:decile|decirle|dile|avisale|preguntale)\\s+(?:a|al)\\s+(.+?)\\s+(?:que|si)\\s+(.+)$")

    private const val SUBJECT_MARK = "(?:con\\s+)?(?:el\\s+)?(?:asunto|tema)\\s*:?"
    private const val BODY_MARK = "(?:[,.]\\s*)?(?:y\\s+)?(?:diciendo|que diga|que dice|el mensaje|mensaje|cuerpo|texto)(?:\\s+que)?\\s*:?"
    private val MAIL_WITH_SUBJECT = Regex("^\\s*(?:(?:a|al|para)\\s+)?(.+?)\\s+$SUBJECT_MARK\\s*(.+?)(?:\\s*$BODY_MARK\\s*(.+))?$")

    fun parseWhatsApp(text: String): Command.SendWhatsApp? {
        val norm = TextNorm.normalize(text)
        val tell = WA_TELL.containsMatchIn(norm)
        val isWa = WA_START.containsMatchIn(norm) || WA_LATER.containsMatchIn(norm) || tell ||
            (WA_GENERIC.containsMatchIn(norm) && !MAIL_ANYWHERE.containsMatchIn(norm))
        if (!isWa) return null

        val m = Masked(text)
        m.find(BY_WHATSAPP)?.let { m.remove(it.range) }
        if (tell) {
            m.find(TELL)?.let { r ->
                return Command.SendWhatsApp(clean(m, r.groups[1]!!.range), cleanMessage(m, r.groups[2]!!.range))
            }
        }
        stripLeading(m)
        return m.find(RECIPIENT_AND_TEXT)?.let { r ->
            Command.SendWhatsApp(clean(m, r.groups[1]!!.range), r.groups[2]?.let { cleanMessage(m, it.range) } ?: "")
        } ?: m.find(RECIPIENT_ONLY)?.let { r ->
            Command.SendWhatsApp(clean(m, r.groups[1]!!.range), "")
        } ?: Command.SendWhatsApp(null, TextNorm.capitalize(m.remaining()))
    }

    fun parseEmail(text: String): Command.SendEmail? {
        val norm = TextNorm.normalize(text)
        if (!MAIL_START.containsMatchIn(norm)) return null

        val m = Masked(text)
        m.find(BY_MAIL)?.let { m.remove(it.range) }
        stripLeading(m)

        m.find(MAIL_WITH_SUBJECT)?.let { r ->
            val subject = TextNorm.capitalize(m.original(r.groups[2]!!.range))
            val body = r.groups[3]?.let { cleanMessage(m, it.range) } ?: ""
            return Command.SendEmail(EmailAddress.fromSpeech(clean(m, r.groups[1]!!.range)), subject, body)
        }
        m.find(RECIPIENT_AND_TEXT)?.let { r ->
            val body = r.groups[2]?.let { cleanMessage(m, it.range) } ?: ""
            return Command.SendEmail(EmailAddress.fromSpeech(clean(m, r.groups[1]!!.range)), subjectFrom(body), body)
        }
        m.find(RECIPIENT_ONLY)?.let { r ->
            return Command.SendEmail(EmailAddress.fromSpeech(clean(m, r.groups[1]!!.range)), "", "")
        }
        val body = TextNorm.capitalize(m.remaining())
        return Command.SendEmail(null, subjectFrom(body), body)
    }

    private fun stripLeading(m: Masked) {
        var changed = true
        while (changed) {
            changed = false
            for (regex in LEADING) {
                val r = m.find(regex) ?: continue
                if (r.value.isNotBlank()) {
                    m.remove(r.range)
                    changed = true
                }
            }
        }
    }

    private fun clean(m: Masked, range: IntRange): String =
        TextNorm.collapseSpaces(m.original(range)).trim(' ', ',', ':', '.')

    private fun cleanMessage(m: Masked, range: IntRange): String =
        TextNorm.capitalize(TextNorm.collapseSpaces(m.original(range)).trim(' ', ',', ':'))

    /** Asunto automático: las primeras palabras del cuerpo. */
    fun subjectFrom(body: String): String {
        val words = body.split(' ').filter { it.isNotBlank() }
        val short = words.take(6).joinToString(" ").trimEnd(',', '.', ';')
        return if (words.size > 6) "$short…" else short
    }
}

/** Convierte "juan arroba gmail punto com" en "juan@gmail.com". Si no es una dirección, la deja igual. */
object EmailAddress {
    fun fromSpeech(spoken: String): String {
        val norm = TextNorm.normalize(spoken)
        if (!norm.contains("arroba") && !norm.contains("@")) return spoken
        return norm
            .replace(Regex("\\s*arroba\\s*"), "@")
            .replace(Regex("\\s*punto\\s*"), ".")
            .replace(Regex("\\s*guion bajo\\s*"), "_")
            .replace(Regex("\\s*guion\\s*"), "-")
            .replace(" ", "")
    }

    fun looksLikeAddress(s: String): Boolean = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(s)
}
