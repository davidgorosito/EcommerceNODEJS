package com.asistentevoz.parser

/** Utilidades de texto en español. */
object TextNorm {

    /** Minúsculas y sin tildes, conservando la longitud (los índices coinciden con el original). */
    fun normalize(s: String): String = buildString(s.length) {
        s.forEach { append(fold(it)) }
    }

    private fun fold(c: Char): Char = when (val l = c.lowercaseChar()) {
        'á', 'à', 'ä', 'â' -> 'a'
        'é', 'è', 'ë', 'ê' -> 'e'
        'í', 'ì', 'ï', 'î' -> 'i'
        'ó', 'ò', 'ö', 'ô' -> 'o'
        'ú', 'ù', 'ü', 'û' -> 'u'
        else -> l
    }

    fun capitalize(s: String): String =
        s.trim().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }

    fun collapseSpaces(s: String): String = s.replace(Regex("\\s+"), " ").trim()
}

/**
 * Texto original con un "borrador" de partes ya consumidas.
 * Las búsquedas se hacen sobre la versión normalizada; lo consumido se ve como espacios.
 */
internal class Masked(private val original: String) {
    private val norm = TextNorm.normalize(original)
    private val removed = BooleanArray(original.length)

    fun view(): String = String(CharArray(norm.length) { if (removed[it]) ' ' else norm[it] })

    fun find(regex: Regex): MatchResult? = regex.find(view())

    fun remove(range: IntRange) {
        for (i in range) removed[i] = true
    }

    /** Busca y consume la primera coincidencia. */
    fun take(regex: Regex): MatchResult? = find(regex)?.also { remove(it.range) }

    /** Texto original de un grupo capturado, sin las partes ya consumidas. */
    fun original(range: IntRange): String = buildString {
        for (i in range) if (!removed[i]) append(original[i])
    }

    fun remaining(): String = TextNorm.collapseSpaces(
        buildString { original.forEachIndexed { i, c -> if (!removed[i]) append(c) } },
    )
}
