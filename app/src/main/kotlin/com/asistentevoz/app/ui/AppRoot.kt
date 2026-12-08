package com.asistentevoz.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.asistentevoz.app.AssistantViewModel
import com.asistentevoz.app.Screen

@Composable
fun AppRoot(
    vm: AssistantViewModel,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    Scaffold(
        bottomBar = {
            NavigationBar {
                Screen.entries.forEach { s ->
                    NavigationBarItem(
                        selected = vm.screen == s,
                        onClick = { vm.navigate(s) },
                        icon = { Icon(iconFor(s), contentDescription = null) },
                        label = { Text(s.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (vm.screen) {
                Screen.ASSISTANT -> AssistantScreen(vm, onRequestPermissions)
                Screen.NOTES -> NotesScreen(vm)
                Screen.SETTINGS -> SettingsScreen(vm, onOpenAppSettings)
                Screen.HELP -> HelpScreen()
            }
        }
    }
}

private fun iconFor(screen: Screen): ImageVector = when (screen) {
    Screen.ASSISTANT -> Icons.Filled.Home
    Screen.NOTES -> Icons.AutoMirrored.Filled.List
    Screen.SETTINGS -> Icons.Filled.Settings
    Screen.HELP -> Icons.Filled.Info
}
