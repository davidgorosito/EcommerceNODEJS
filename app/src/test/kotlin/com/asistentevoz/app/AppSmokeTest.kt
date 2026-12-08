package com.asistentevoz.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Arranca la app real (Robolectric) y recorre los flujos principales escribiendo la orden. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AppSmokeTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun typeOrder(text: String) {
        compose.onNodeWithText("…o escribí la orden").performTextInput(text)
        compose.onNodeWithContentDescription("Enviar orden").performClick()
    }

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `una orden de recordatorio muestra la tarjeta para agendar`() {
        typeOrder("Recordame mañana a las 10 llamar a Juan")

        waitForText("⏰ Recordatorio")
        compose.onNodeWithText("Llamar a Juan").assertExists()
        compose.onNodeWithText("a las 10:00", substring = true).assertExists()
        compose.onNodeWithText("Agendar").assertExists()
    }

    @Test
    fun `una nota se guarda y aparece en la pestaña Notas`() {
        typeOrder("Nota: comprar pan")
        waitForText("📝 Nota")

        compose.onNodeWithText("Guardar").performScrollTo().performClick()
        waitForText("Nota guardada")
        compose.onNodeWithText("Notas").performClick()

        waitForText("Comprar pan")
    }

    @Test
    fun `un whatsapp sin la app instalada avisa en lugar de fallar`() {
        typeOrder("Mandale un WhatsApp a Juan diciendo que llego tarde")
        waitForText("💬 WhatsApp")
        compose.onNodeWithText("Llego tarde").assertExists()

        compose.onNodeWithText("Abrir WhatsApp").performScrollTo().performClick()

        waitForText("WhatsApp no está instalado")
    }

    @Test
    fun `una frase sin orden ofrece guardarla como nota`() {
        typeOrder("hola qué tal")

        waitForText("No entendí la orden")
        compose.onNodeWithText("Guardar como nota").assertExists()
    }
}
