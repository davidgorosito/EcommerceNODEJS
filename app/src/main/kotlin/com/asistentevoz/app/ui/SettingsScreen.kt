package com.asistentevoz.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.asistentevoz.app.AssistantViewModel

@Composable
fun SettingsScreen(vm: AssistantViewModel, onOpenAppSettings: () -> Unit) {
    val settings = vm.settings
    var country by remember { mutableStateOf(settings.countryCode) }
    var notesToCalendar by remember { mutableStateOf(settings.notesToCalendar) }
    var listenOnStart by remember { mutableStateOf(settings.listenOnStart) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Ajustes", style = MaterialTheme.typography.headlineSmall)

        SwitchRow("Escuchar apenas abro la app", listenOnStart) {
            listenOnStart = it
            settings.listenOnStart = it
        }
        SwitchRow("Guardar las notas también en Google Calendar", notesToCalendar) {
            notesToCalendar = it
            settings.notesToCalendar = it
        }
        OutlinedTextField(
            value = country,
            onValueChange = {
                country = it.filter(Char::isDigit).take(4)
                settings.countryCode = country
            },
            label = { Text("Código de país para WhatsApp (Argentina = 54)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )

        HorizontalDivider()
        Text("Calendario donde agendar", style = MaterialTheme.typography.titleMedium)
        if (vm.calendars.isEmpty()) {
            Text(
                "No veo calendarios. Revisá que la app tenga permiso de calendario y que tu cuenta de Google esté en el teléfono.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val effectiveId = vm.calendars.firstOrNull { it.id == vm.selectedCalendarId }?.id ?: vm.calendars.firstOrNull()?.id
        vm.calendars.forEach { cal ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(selected = cal.id == effectiveId, onClick = { vm.chooseCalendar(cal.id) }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = cal.id == effectiveId, onClick = { vm.chooseCalendar(cal.id) })
                Column {
                    Text(cal.name)
                    Text(cal.account, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        HorizontalDivider()
        OutlinedButton(onClick = onOpenAppSettings) { Text("Permisos de la app") }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
