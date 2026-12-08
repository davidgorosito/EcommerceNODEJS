package com.asistentevoz.parser

/** Puntúa qué tan bien un nombre de contacto coincide con lo que se dijo ("mi mamá" ↔ "Mamá"). */
object ContactMatcher {

    private val PREFIX = Regex("^(?:(?:a|al|para|mi|mis|la|el|los|las)\\s+)+")
    private val SPLIT = Regex("[\\s.,_-]+")

    fun cleanQuery(query: String): String =
        TextNorm.collapseSpaces(TextNorm.normalize(query).replace(PREFIX, ""))

    /** 0 = no coincide; 100 = idéntico. */
    fun score(query: String, displayName: String): Int {
        val q = cleanQuery(query)
        val name = TextNorm.collapseSpaces(TextNorm.normalize(displayName).filter { it.isLetterOrDigit() || it.isWhitespace() })
        if (q.isEmpty() || name.isEmpty()) return 0
        if (name == q) return 100
        val qTokens = q.split(SPLIT).filter { it.isNotEmpty() }
        val nameTokens = name.split(SPLIT).filter { it.isNotEmpty() }
        return when {
            qTokens.size == 1 && nameTokens.first() == qTokens.first() -> 85
            qTokens.all { t -> nameTokens.any { it == t } } -> 75
            qTokens.all { t -> nameTokens.any { it.startsWith(t) } } -> 60
            name.contains(q) -> 40
            else -> 0
        }
    }

    fun <T> rank(query: String, candidates: List<T>, name: (T) -> String, minScore: Int = 40): List<Pair<T, Int>> =
        candidates
            .map { it to score(query, name(it)) }
            .filter { it.second >= minScore }
            .sortedByDescending { it.second }

    /** true si la mejor coincidencia es claramente mejor que la segunda. */
    fun isClearWinner(scores: List<Int>): Boolean = when {
        scores.isEmpty() -> false
        scores.size == 1 -> true
        else -> scores[0] >= 75 && scores[0] > scores[1]
    }
}

/** Arma el número internacional que necesita WhatsApp a partir de un número de la agenda. */
object PhoneNumbers {

    fun forWhatsApp(raw: String, countryCode: String): String? {
        val trimmed = raw.trim()
        val digits = trimmed.filter(Char::isDigit)
        if (digits.length < 6) return null
        val cc = countryCode.filter(Char::isDigit).ifEmpty { "54" }
        val international = when {
            trimmed.startsWith("+") -> digits
            digits.startsWith("00") -> digits.drop(2)
            digits.startsWith("0") -> cc + digits.drop(1)
            digits.startsWith(cc) && digits.length > 10 -> digits
            else -> cc + digits
        }
        return if (cc == "54") argentinaMobile(international) else international
    }

    /** En Argentina WhatsApp usa 54 9 + característica + número, sin el 15. */
    private fun argentinaMobile(number: String): String {
        if (!number.startsWith("54") || number.startsWith("549")) return number
        var national = number.drop(2)
        if (national.length == 12) {
            val at = (2..4).firstOrNull { national.substring(it, it + 2) == "15" }
            if (at != null) national = national.substring(0, at) + national.substring(at + 2)
        }
        return "549$national"
    }
}
