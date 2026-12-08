package com.asistentevoz.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.asistentevoz.app.AssistantViewModel
import com.asistentevoz.app.R
import com.asistentevoz.app.Status

@Composable
fun AssistantScreen(vm: AssistantViewModel, onRequestPermissions: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        MicButton(listening = vm.listening, level = vm.level, onClick = vm::toggleListening)
        Text(
            text = when {
                vm.listening && vm.liveText.isNotBlank() -> vm.liveText
                vm.listening -> "Te escucho…"
                else -> "Tocá el micrófono y decime qué hago"
            },
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        if (!vm.listening && vm.heard.isNotBlank()) {
            Text(
                "Escuché: “${vm.heard}”",
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        vm.status?.let { StatusCard(it, onOpenEvent = vm::openEvent, onDismiss = vm::clearStatus) }
        vm.draft?.let { DraftCard(it, vm) }
        if (vm.missingPermissions.isNotEmpty()) {
            OutlinedButton(onClick = onRequestPermissions) { Text("Dar permisos") }
        }
        TypeCommand(onSubmit = vm::submitText)
    }
}

@Composable
private fun MicButton(listening: Boolean, level: Float, onClick: () -> Unit) {
    val scale by animateFloatAsState(
        targetValue = if (listening) 1f + level.coerceIn(0f, 10f) / 40f else 1f,
        label = "mic",
    )
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (listening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        shadowElevation = 6.dp,
        modifier = Modifier
            .size(150.dp)
            .scale(scale),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_mic),
            contentDescription = if (listening) "Dejar de escuchar" else "Hablar",
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.padding(40.dp),
        )
    }
}

@Composable
private fun StatusCard(status: Status, onOpenEvent: (Long) -> Unit, onDismiss: () -> Unit) {
    val colors = if (status.isError) {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    } else {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    }
    Card(colors = colors, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text((if (status.isError) "⚠️ " else "✅ ") + status.message)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                status.eventId?.let { id -> TextButton(onClick = { onOpenEvent(id) }) { Text("Ver en Calendar") } }
                TextButton(onClick = onDismiss) { Text("OK") }
            }
        }
    }
}

@Composable
private fun TypeCommand(onSubmit: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val send = {
        onSubmit(text)
        text = ""
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text("…o escribí la orden") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
        keyboardActions = KeyboardActions(onSend = { send() }),
        trailingIcon = {
            IconButton(onClick = send, enabled = text.isNotBlank()) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar orden")
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}
