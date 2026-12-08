package com.asistentevoz.parser

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** "Ahora" fijo: miércoles 9 de diciembre de 2026, 10:30. */
private val NOW: LocalDateTime = LocalDateTime.of(2026, 12, 9, 10, 30)
private val TODAY: LocalDate = NOW.toLocalDate()

class CommandParserTest {

    private val parser = CommandParser { NOW }

    private fun event(text: String): Command.CreateEvent = assertIs(parser.parse(text))

    @Test
    fun `recordame mañana a las 10 crea un recordatorio para mañana a las 10`() {
        val cmd = event("Recordame mañana a las 10 llamar a Juan")

        assertEquals("Llamar a Juan", cmd.title)
        assertEquals(EventKind.REMINDER, cmd.kind)
        assertEquals(TODAY.plusDays(1), cmd.date)
        assertEquals(LocalTime.of(10, 0), cmd.time)
        assertEquals(0, cmd.reminderMinutes)
    }

    @Test
    fun `agendá con día de la semana y hora de la tarde`() {
        val cmd = event("Agendá reunión con Pedro el viernes a las 3 de la tarde")

        assertEquals("Reunión con Pedro", cmd.title)
        assertEquals(EventKind.EVENT, cmd.kind)
        assertEquals(LocalDate.of(2026, 12, 11), cmd.date)
        assertEquals(LocalTime.of(15, 0), cmd.time)
        assertEquals(10, cmd.reminderMinutes)
    }

    @Test
    fun `hora con dos puntos y fecha con mes`() {
        val cmd = event("Turno con el médico el 15 de diciembre a las 9:30")

        assertEquals("Turno con el médico", cmd.title)
        assertEquals(LocalDate.of(2026, 12, 15), cmd.date)
        assertEquals(LocalTime.of(9, 30), cmd.time)
    }

    @Test
    fun `fecha con mes ya pasado va al año siguiente`() {
        val cmd = event("Cumpleaños de Ana el 3 de marzo")

        assertEquals("Cumpleaños de Ana", cmd.title)
        assertEquals(LocalDate.of(2027, 3, 3), cmd.date)
        assertNull(cmd.time)
    }

    @Test
    fun `números dichos en palabras y media hora`() {
        val cmd = event("recordame pasado mañana a las diez y media pagar la luz")

        assertEquals("Pagar la luz", cmd.title)
        assertEquals(TODAY.plusDays(2), cmd.date)
        assertEquals(LocalTime.of(10, 30), cmd.time)
    }

    @Test
    fun `hora baja sin mañana o tarde se toma como de la tarde`() {
        val cmd = event("mañana a las 5 dentista")

        assertEquals("Dentista", cmd.title)
        assertEquals(LocalTime.of(17, 0), cmd.time)
    }

    @Test
    fun `de la mañana no se confunde con el día de mañana`() {
        val cmd = event("mañana a las 7 de la mañana gimnasio")

        assertEquals("Gimnasio", cmd.title)
        assertEquals(TODAY.plusDays(1), cmd.date)
        assertEquals(LocalTime.of(7, 0), cmd.time)
    }

    @Test
    fun `en dos horas calcula desde ahora`() {
        val cmd = event("Recordame en 2 horas sacar la ropa")

        assertEquals("Sacar la ropa", cmd.title)
        assertEquals(TODAY, cmd.date)
        assertEquals(LocalTime.of(12, 30), cmd.time)
    }

    @Test
    fun `hora ya pasada sin fecha se agenda para mañana`() {
        val cmd = event("Agendá llamar al banco a las 9")

        assertEquals(TODAY.plusDays(1), cmd.date)
        assertEquals(LocalTime.of(9, 0), cmd.time)
    }

    @Test
    fun `tarea sin fecha es de todo el día de hoy`() {
        val cmd = event("Tarea comprar pan")

        assertEquals("Comprar pan", cmd.title)
        assertEquals(EventKind.TASK, cmd.kind)
        assertEquals(TODAY, cmd.date)
        assertNull(cmd.time)
        assertNull(cmd.reminderMinutes)
    }

    @Test
    fun `anotá en el calendario crea un evento`() {
        val cmd = event("Anotá en el calendario el sábado asado en lo de Martín")

        assertEquals("Asado en lo de Martín", cmd.title)
        assertEquals(LocalDate.of(2026, 12, 12), cmd.date)
    }

    @Test
    fun `al mediodía son las 12`() {
        val cmd = event("almuerzo con Laura el jueves al mediodía")

        assertEquals("Almuerzo con Laura", cmd.title)
        assertEquals(LocalDate.of(2026, 12, 10), cmd.date)
        assertEquals(LocalTime.of(12, 0), cmd.time)
    }

    @Test
    fun `nota explícita`() {
        val cmd = assertIs<Command.SaveNote>(parser.parse("Nota: comprar regalo para mamá"))

        assertEquals("Comprar regalo para mamá", cmd.text)
    }

    @Test
    fun `idea con dos puntos aunque mencione mañana`() {
        val cmd = assertIs<Command.SaveNote>(parser.parse("Idea: hacer una app de recetas mañana"))

        assertEquals("Hacer una app de recetas mañana", cmd.text)
    }

    @Test
    fun `anotá sin fecha es una nota`() {
        val cmd = assertIs<Command.SaveNote>(parser.parse("Anotá que el código del portón es 4512"))

        assertEquals("El código del portón es 4512", cmd.text)
    }

    @Test
    fun `whatsapp con diciendo que`() {
        val cmd = assertIs<Command.SendWhatsApp>(parser.parse("Mandale un WhatsApp a Juan diciendo que llego tarde"))

        assertEquals("Juan", cmd.recipient)
        assertEquals("Llego tarde", cmd.message)
    }

    @Test
    fun `whatsapp con dos puntos`() {
        val cmd = assertIs<Command.SendWhatsApp>(parser.parse("WhatsApp a mi mamá: ya salgo para allá"))

        assertEquals("mi mamá", cmd.recipient)
        assertEquals("Ya salgo para allá", cmd.message)
    }

    @Test
    fun `mensaje sin decir whatsapp`() {
        val cmd = assertIs<Command.SendWhatsApp>(parser.parse("mandale un mensaje a Pedro Gómez que traiga hielo"))

        assertEquals("Pedro Gómez", cmd.recipient)
        assertEquals("Traiga hielo", cmd.message)
    }

    @Test
    fun `por whatsapp después del nombre`() {
        val cmd = assertIs<Command.SendWhatsApp>(parser.parse("Escribile a Caro por WhatsApp que mañana no voy"))

        assertEquals("Caro", cmd.recipient)
        assertEquals("Mañana no voy", cmd.message)
    }

    @Test
    fun `decile a alguien que`() {
        val cmd = assertIs<Command.SendWhatsApp>(parser.parse("Decile a Lucas que lo paso a buscar a las 8"))

        assertEquals("Lucas", cmd.recipient)
        assertEquals("Lo paso a buscar a las 8", cmd.message)
    }

    @Test
    fun `email con asunto y cuerpo`() {
        val cmd = assertIs<Command.SendEmail>(
            parser.parse("Mandá un mail a Juan con asunto reunión diciendo que mañana no puedo ir"),
        )

        assertEquals("Juan", cmd.recipient)
        assertEquals("Reunión", cmd.subject)
        assertEquals("Mañana no puedo ir", cmd.body)
    }

    @Test
    fun `email sin asunto arma uno con el principio del texto`() {
        val cmd = assertIs<Command.SendEmail>(
            parser.parse("Redactá un correo para Laura diciendo que el informe está listo y lo revisamos el lunes"),
        )

        assertEquals("Laura", cmd.recipient)
        assertEquals("El informe está listo y lo…", cmd.subject)
        assertEquals("El informe está listo y lo revisamos el lunes", cmd.body)
    }

    @Test
    fun `email a una dirección dictada`() {
        val cmd = assertIs<Command.SendEmail>(
            parser.parse("email a juan punto perez arroba gmail punto com que ya mandé el pago"),
        )

        assertEquals("juan.perez@gmail.com", cmd.recipient)
        assertEquals("Ya mandé el pago", cmd.body)
    }

    @Test
    fun `recordame revisar el mail no es un email`() {
        val cmd = event("Recordame mañana revisar el mail")

        assertEquals("Revisar el mail", cmd.title)
        assertEquals(LocalTime.of(9, 0), cmd.time)
    }

    @Test
    fun `frase sin orden reconocible`() {
        assertIs<Command.Unknown>(parser.parse("hola qué tal"))
    }
}
