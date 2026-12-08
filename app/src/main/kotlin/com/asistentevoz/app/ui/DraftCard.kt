package com.asistentevoz.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.asistentevoz.app.AssistantViewModel
import com.asistentevoz.app.ContactMatch
import com.asistentevoz.app.Draft
import com.asistentevoz.app.Format
import com.asistentevoz.app.Screen
import com.asistentevoz.parser.EventKind

/** Tarjeta para revisar lo que se entendió antes de ejecutarlo. */
@Composable
fun DraftCard(draft: Draft, vm: AssistantViewModel) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (draft) {
                is Draft.Event -> EventDraft(draft, vm)
                is Draft.Note -> NoteDraft(draft, vm)
                is Draft.WhatsApp -> WhatsAppDraft(draft, vm)
                is Draft.Email -> EmailDraft(draft, vm)
                is Draft.NotUnderstood -> NotUnderstoodDraft(draft, vm)
            }
        }
    }
}

@Composable
private fun EventDraft(d: Draft.Event, vm: AssistantViewModel) {
    val header = when (d.kind) {
        EventKind.REMINDER -> "⏰ Recordatorio"
        EventKind.TASK -> "✅ Tarea"
        EventKind.EVENT -> "📅 Evento"
    }
    Header(header)
    OutlinedTextField(
        value = d.title,
        onValueChange = { vm.update(d.copy(title = it)) },
        label = { Text("Título") },
        modifier = Modifier.fillMaxWidth(),
    )
    Text(Format.dateTime(d.date, d.time), style = MaterialTheme.typography.bodyLarge)
    if (d.reminderMinutes != null) {
        Text(
            if (d.reminderMinutes == 0) "Aviso a la hora del evento" else "Aviso ${d.reminderMinutes} min antes",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Text(
        d.calendar?.let { "Calendario: ${it.name}" } ?: "⚠️ No encontré un calendario (revisá permisos)",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Actions(confirmLabel = "Agendar", vm = vm)
}

@Composable
private fun NoteDraft(d: Draft.Note, vm: AssistantViewModel) {
    Header("📝 Nota")
    OutlinedTextField(
        value = d.text,
        onValueChange = { vm.update(d.copy(text = it)) },
        label = { Text("Texto") },
        modifier = Modifier.fillMaxWidth(),
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = d.alsoCalendar, onCheckedChange = { vm.update(d.copy(alsoCalendar = it)) })
        Text("También en Google Calendar (hoy)")
    }
    Actions(confirmLabel = "Guardar", vm = vm)
}

@Composable
private fun WhatsAppDraft(d: Draft.WhatsApp, vm: AssistantViewModel) {
    Header("💬 WhatsApp")
    when {
        d.selected != null -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Para: ${d.selected.name} (${d.selected.detail})", Modifier.weight(1f))
            if (d.matches.size > 1) TextButton(onClick = { vm.update(d.copy(selected = null)) }) { Text("Cambiar") }
        }
        d.matches.isNotEmpty() -> ContactChoices("¿A quién? (“${d.query}”)", d.matches) { vm.update(d.copy(selected = it)) }
        d.query != null -> Hint("No encontré a “${d.query}” en tus contactos. WhatsApp te va a pedir que elijas el chat.")
        else -> Hint("No dijiste a quién. WhatsApp te va a pedir que elijas el chat.")
    }
    OutlinedTextField(
        value = d.message,
        onValueChange = { vm.update(d.copy(message = it)) },
        label = { Text("Mensaje") },
        modifier = Modifier.fillMaxWidth(),
    )
    Actions(confirmLabel = "Abrir WhatsApp", vm = vm)
}

@Composable
private fun EmailDraft(d: Draft.Email, vm: AssistantViewModel) {
    Header("✉️ Email")
    if (d.to.isBlank() && d.matches.isNotEmpty()) {
        ContactChoices("¿A quién? (“${d.query}”)", d.matches) { vm.update(d.copy(to = it.value)) }
    } else if (d.to.isBlank() && d.query != null) {
        Hint("No encontré el email de “${d.query}”. Escribilo o elegilo en Gmail.")
    }
    OutlinedTextField(
        value = d.to,
        onValueChange = { vm.update(d.copy(to = it)) },
        label = { Text("Para") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = d.subject,
        onValueChange = { vm.update(d.copy(subject = it)) },
        label = { Text("Asunto") },
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = d.body,
        onValueChange = { vm.update(d.copy(body = it)) },
        label = { Text("Mensaje") },
        minLines = 3,
        modifier = Modifier.fillMaxWidth(),
    )
    Actions(confirmLabel = "Abrir correo", vm = vm)
}

@Composable
private fun NotUnderstoodDraft(d: Draft.NotUnderstood, vm: AssistantViewModel) {
    Header("🤔 No entendí la orden")
    Text("“${d.text}”")
    Hint("Podés guardarlo como nota o mirar ejemplos de frases en Ayuda.")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = vm::confirm) { Text("Guardar como nota") }
        TextButton(onClick = { vm.navigate(Screen.HELP) }) { Text("Ejemplos") }
        TextButton(onClick = vm::cancel) { Text("Cancelar") }
    }
}

@Composable
private fun ContactChoices(title: String, matches: List<ContactMatch>, onPick: (ContactMatch) -> Unit) {
    Text(title, fontWeight = FontWeight.SemiBold)
    matches.forEachIndexed { i, m ->
        if (i > 0) HorizontalDivider()
        Column(
            Modifier
                .fillMaxWidth()
                .clickable { onPick(m) }
                .padding(vertical = 8.dp),
        ) {
            Text(m.name, style = MaterialTheme.typography.bodyLarge)
            Text(m.detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Header(text: String) = Text(text, style = MaterialTheme.typography.titleLarge)

@Composable
private fun Hint(text: String) = Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Actions(confirmLabel: String, vm: AssistantViewModel) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = vm::cancel) { Text("Cancelar") }
        Button(onClick = vm::confirm) { Text(confirmLabel) }
    }
}
