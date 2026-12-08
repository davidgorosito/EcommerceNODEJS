package com.asistentevoz.parser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContactMatcherTest {

    @Test
    fun `mi mamá coincide con el contacto Mamá`() {
        assertEquals(100, ContactMatcher.score("mi mamá", "Mamá"))
    }

    @Test
    fun `nombre de pila coincide con nombre completo`() {
        assertEquals(85, ContactMatcher.score("Juan", "Juan Pérez"))
    }

    @Test
    fun `nombre y apellido sin tildes coinciden`() {
        assertEquals(75, ContactMatcher.score("pedro gomez", "Pedro Gómez (trabajo)"))
    }

    @Test
    fun `contacto distinto no coincide`() {
        assertEquals(0, ContactMatcher.score("Juan", "María López"))
    }

    @Test
    fun `ranking ordena de mejor a peor y descarta los que no coinciden`() {
        val ranked = ContactMatcher.rank("juan", listOf("Juana Díaz", "Juan Pérez", "Pedro"), { it })

        assertEquals(listOf("Juan Pérez", "Juana Díaz"), ranked.map { it.first })
    }

    @Test
    fun `ganador claro solo si supera al segundo`() {
        assertTrue(ContactMatcher.isClearWinner(listOf(85, 60)))
        assertFalse(ContactMatcher.isClearWinner(listOf(85, 85)))
    }

    @Test
    fun `celular argentino con 0 y 15 se convierte al formato de WhatsApp`() {
        assertEquals("5491123456789", PhoneNumbers.forWhatsApp("011 15-2345-6789", "54"))
    }

    @Test
    fun `número con más se respeta`() {
        assertEquals("5491123456789", PhoneNumbers.forWhatsApp("+54 9 11 2345-6789", "54"))
    }

    @Test
    fun `número de otro país usa su código`() {
        assertEquals("34612345678", PhoneNumbers.forWhatsApp("612 345 678", "34"))
    }
}
