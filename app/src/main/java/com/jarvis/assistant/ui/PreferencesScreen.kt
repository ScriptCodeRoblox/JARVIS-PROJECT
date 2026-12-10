package com.jarvis.assistant.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jarvis.assistant.JarvisController
import com.jarvis.assistant.data.Settings

@Composable
fun PreferencesScreen(
    controller: JarvisController,
    onBack: () -> Unit,
    onChangeKey: () -> Unit,
    onOpenMemory: () -> Unit,
    onRequestPermission: (String) -> Unit
) {
    val context = LocalContext.current
    var settings by remember { mutableStateOf(Settings.read(context)) }
    var rate by remember { mutableStateOf(settings.speechRate) }
    var showVoices by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary

    fun reload() {
        settings = Settings.read(context)
    }

    fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    var tick by remember { mutableStateOf(0) }
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) tick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micGranted = remember(tick) { granted(Manifest.permission.RECORD_AUDIO) }
    val contactsGranted = remember(tick) { granted(Manifest.permission.READ_CONTACTS) }
    val calendarGranted = remember(tick) { granted(Manifest.permission.READ_CALENDAR) }
    val notificationsOn = remember(tick) {
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF03070F), Color(0xFF061524))))
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver",
                    tint = primary
                )
            }
            Column {
                Text(
                    "Ajustes y voz",
                    color = Color(0xFFBFF6FF),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Proveedor: ${if (settings.provider == "gemini") "Gemini" else "OpenRouter"} - ${settings.model}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
        }

        Section("Voz de JARVIS") {
            SwitchRow(
                title = "Hablar las respuestas",
                checked = settings.speakReplies
            ) { value ->
                Settings.update(context) { it.copy(speakReplies = value) }
                reload()
                controller.refreshSettings()
            }

            Spacer(Modifier.height(10.dp))
            Text(
                "Velocidad: ${"%.1f".format(rate)}x",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
            Slider(
                value = rate,
                onValueChange = { rate = it },
                onValueChangeFinished = { controller.setSpeechRate(rate) },
                valueRange = 0.6f..1.4f
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    controller.speak("Hola senor. Todos los sistemas funcionan correctamente.")
                }) {
                    Text("Probar voz")
                }
                OutlinedButton(onClick = { showVoices = true }) {
                    Text("Elegir voz")
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (settings.voiceName.isBlank()) "Voz: predeterminada del sistema"
                else "Voz: ${controller.voices.firstOrNull { it.name == settings.voiceName }?.label ?: settings.voiceName}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )
        }

        Section("Manos libres") {
            SwitchRow(
                title = "Escuchar \"Jarvis\"",
                checked = settings.handsFree
            ) { value ->
                controller.updateHandsFree(value)
                reload()
            }
            Text(
                "JARVIS escucha mientras la app esta abierta. Di \"Jarvis\" y luego tu orden. Gasta mas bateria.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )
        }

        Section("Permisos del telefono") {
            PermissionRow("Microfono", micGranted) {
                onRequestPermission(Manifest.permission.RECORD_AUDIO)
            }
            PermissionRow("Contactos", contactsGranted) {
                onRequestPermission(Manifest.permission.READ_CONTACTS)
            }
            PermissionRow("Calendario", calendarGranted) {
                onRequestPermission(Manifest.permission.READ_CALENDAR)
            }
            PermissionRow("Notificaciones", notificationsOn) {
                context.startActivity(
                    Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                )
            }
            Text(
                "Las notificaciones se activan desde la lista de Android. Busca JARVIS y activalo.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )
        }

        Section("Datos") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenMemory) { Text("Memoria") }
                OutlinedButton(onClick = onChangeKey) { Text("Clave y modelo") }
            }
        }

        Spacer(Modifier.height(32.dp))
    }

    if (showVoices) {
        AlertDialog(
            onDismissRequest = { showVoices = false },
            confirmButton = {
                TextButton(onClick = { showVoices = false }) { Text("Cerrar") }
            },
            title = { Text("Voz de JARVIS") },
            text = {
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    item {
                        VoiceRow(
                            label = "Predeterminada del sistema",
                            selected = settings.voiceName.isBlank()
                        ) {
                            controller.setVoice("")
                            reload()
                            showVoices = false
                        }
                    }
                    items(controller.voices) { voice ->
                        VoiceRow(
                            label = voice.label,
                            selected = settings.voiceName == voice.name
                        ) {
                            controller.setVoice(voice.name)
                            reload()
                            showVoices = false
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(
            title.uppercase(),
            color = MaterialTheme.colorScheme.primary,
            fontSize = 11.sp,
            letterSpacing = 2.sp
        )
        Spacer(Modifier.height(8.dp))
        Surface(
            color = Color(0xFF0A1A2B),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
        ) {
            Column(Modifier.padding(14.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f),
            color = Color(0xFFDCEBFA),
            fontSize = 14.sp
        )
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun PermissionRow(title: String, granted: Boolean, onRequest: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color(0xFFDCEBFA), fontSize = 14.sp)
            Text(
                if (granted) "Concedido" else "Sin permiso",
                color = if (granted) Color(0xFF7FE3A0) else Color(0xFFFFB4AB),
                fontSize = 11.sp
            )
        }
        if (!granted) {
            TextButton(onClick = onRequest) {
                Text("Dar permiso", color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun VoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 13.sp, color = Color(0xFFDCEBFA))
    }
}
