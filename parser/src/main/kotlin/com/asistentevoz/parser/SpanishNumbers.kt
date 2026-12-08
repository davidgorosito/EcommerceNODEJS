package com.asistentevoz.parser

/** Números que el reconocedor de voz puede devolver en palabras ("a las diez"). */
internal object SpanishNumbers {
    private val words = mapOf(
        "un" to 1, "una" to 1, "uno" to 1, "dos" to 2, "tres" to 3, "cuatro" to 4,
        "cinco" to 5, "seis" to 6, "siete" to 7, "ocho" to 8, "nueve" to 9, "diez" to 10,
        "once" to 11, "doce" to 12, "trece" to 13, "catorce" to 14, "quince" to 15,
        "dieciseis" to 16, "diecisiete" to 17, "dieciocho" to 18, "diecinueve" to 19,
        "veinte" to 20, "veintiun" to 21, "veintiuno" to 21, "veintidos" to 22,
        "veintitres" to 23, "veinticuatro" to 24, "veinticinco" to 25, "veintiseis" to 26,
        "veintisiete" to 27, "veintiocho" to 28, "veintinueve" to 29, "treinta y uno" to 31,
        "treinta y un" to 31, "treinta" to 30, "cuarenta y cinco" to 45, "cuarenta" to 40,
        "cincuenta" to 50,
    )

    /** Grupo regex (sin captura) que reconoce un número en dígitos o en palabras. */
    val PATTERN: String = "(?:\\d{1,2}|" +
        words.keys.sortedByDescending { it.length }.joinToString("|") +
        ")(?![a-zñ\\d])"

    fun parse(s: String): Int? = s.trim().toIntOrNull() ?: words[s.trim()]
}
