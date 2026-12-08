package com.asistentevoz.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val EXAMPLES = listOf(
    "📅 Calendario" to listOf(
        "Recordame mañana a las 10 llamar a Juan",
        "Agendá reunión con Pedro el viernes a las 3 de la tarde",
        "Turno con el médico el 15 de diciembre a las 9:30",
        "Recordame en media hora sacar la ropa",
        "Tarea comprar pan",
    ),
    "📝 Notas" to listOf(
        "Nota: comprar regalo para mamá",
        "Idea: hacer una app de recetas",
        "Anotá que el código del portón es 4512",
    ),
    "💬 WhatsApp" to listOf(
        "Mandale un WhatsApp a Juan diciendo que llego tarde",
        "WhatsApp a mi mamá: ya salgo para allá",
        "Decile a Lucas que lo paso a buscar a las 8",
    ),
    "✉️ Email" to listOf(
        "Mandá un mail a Juan con asunto reunión diciendo que mañana no puedo",
        "Redactá un correo para Laura diciendo que el informe está listo",
    ),
)

@Composable
fun HelpScreen() {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Qué le podés decir", style = MaterialTheme.typography.headlineSmall)
        EXAMPLES.forEach { (title, phrases) ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    phrases.forEach { Text("“$it”") }
                }
            }
        }
        Text("Usar la voz sin Internet", style = MaterialTheme.typography.headlineSmall)
        Text(
            "La app no tiene permiso de Internet. Para que el teléfono entienda tu voz sin conexión, " +
                "descargá el español una sola vez:\n\n" +
                "1. Abrí Ajustes del teléfono → Sistema → Idiomas y entrada.\n" +
                "2. Entrá a Reconocimiento de voz en el dispositivo (o Teclado en pantalla → Gboard → Escritura por voz → Reconocimiento sin conexión).\n" +
                "3. Descargá Español (Argentina o Estados Unidos).\n\n" +
                "Los eventos se guardan en tu Google Calendar del teléfono y se sincronizan solos cuando haya señal. " +
                "WhatsApp y el correo se abren con el mensaje listo: solo tocás Enviar.",
        )
    }
}
