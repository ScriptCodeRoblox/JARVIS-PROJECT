package com.jarvis.assistant.ui

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.jarvis.assistant.JarvisController
import com.jarvis.assistant.data.ChatMessage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    controller: JarvisController,
    onOpenSettings: () -> Unit,
    onOpenMemory: () -> Unit,
    onRequestMic: () -> Unit
) {
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> controller.onScreenPaused()
                Lifecycle.Event.ON_RESUME -> controller.onScreenResumed()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(controller.messages.size, controller.busy, controller.liveText.length) {
        val items = controller.messages.size + if (controller.busy) 1 else 0
        if (items > 0) listState.animateScrollToItem(items - 1)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF03070F), Color(0xFF061524), Color(0xFF03070F))
                )
            )
            .systemBarsPadding()
            .imePadding()
    ) {
        Header(
            controller = controller,
            onOpenSettings = onOpenSettings,
            onOpenMemory = onOpenMemory
        )

        Box(Modifier.weight(1f)) {
            if (controller.messages.isEmpty() && !controller.busy) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ArcReactor(150.dp, active = controller.listening)
                    Spacer(Modifier.height(22.dp))
                    Text(
                        "SISTEMAS EN LINEA",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp,
                        letterSpacing = 4.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (controller.handsFree)
                            "Manos libres activo. Di \"Jarvis\" y tu orden.\nTambien puedes escribir abajo."
                        else
                            "Toca el microfono y habla, o escribe abajo.\nPuedo abrir apps, llamar, leer el calendario, buscar en internet y recordar cosas por ti.",
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(controller.messages) { message ->
                    MessageBubble(message) {
                        clipboard.setText(AnnotatedString(message.text))
                        Toast.makeText(context, "Copiado", Toast.LENGTH_SHORT).show()
                    }
                }
                if (controller.busy) {
                    item {
                        if (controller.liveText.isNotBlank()) {
                            LiveBubble(controller.liveText)
                        } else {
                            ThinkingBubble(controller.status)
                        }
                    }
                }
            }
        }

        controller.error?.let { message ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                color = Color(0xFF3A1210),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFF7A2A24))
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        message,
                        modifier = Modifier.weight(1f),
                        color = Color(0xFFFFB4AB),
                        fontSize = 12.sp
                    )
                    if (controller.canRetry) {
                        TextButton(onClick = { controller.retry() }) {
                            Text("Reintentar", color = Color(0xFFFFB4AB))
                        }
                    }
                    TextButton(onClick = { controller.clearError() }) {
                        Text("Cerrar", color = Color(0xFFFFB4AB))
                    }
                }
            }
        }

        if (controller.listening) {
            Text(
                if (controller.handsFree && controller.status.contains("Jarvis")) "Di \"Jarvis\"" else "Escuchando...",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.primary,
                fontSize = 12.sp
            )
        }

        InputBar(
            value = input,
            onValueChange = { input = it },
            onSend = {
                val text = input
                input = ""
                controller.send(text)
            },
            onMic = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    onRequestMic()
                } else if (controller.listening) {
                    controller.stopListening()
                } else {
                    controller.startCommandListening()
                }
            },
            listening = controller.listening
        )
    }
}

@Composable
private fun Header(
    controller: JarvisController,
    onOpenSettings: () -> Unit,
    onOpenMemory: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val title = when {
        controller.busy -> controller.status.ifBlank { "Pensando..." }
        controller.listening -> "Escuchando"
        controller.handsFree -> "Manos libres"
        else -> "En linea"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArcReactor(42.dp, active = controller.busy || controller.listening)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "J.A.R.V.I.S.",
                color = Color(0xFFBFF6FF),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 3.sp
            )
            Text(
                title,
                color = MaterialTheme.colorScheme.primary,
                fontSize = 11.sp,
                letterSpacing = 1.sp
            )
        }
        IconButton(onClick = { controller.updateHandsFree(!controller.handsFree) }) {
            Icon(
                Icons.Filled.RecordVoiceOver,
                contentDescription = "Manos libres",
                tint = if (controller.handsFree) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = "Menu",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Memoria") },
                    onClick = { menuOpen = false; onOpenMemory() }
                )
                DropdownMenuItem(
                    text = { Text("Ajustes y voz") },
                    onClick = { menuOpen = false; onOpenSettings() }
                )
                DropdownMenuItem(
                    text = {
                        Text(if (controller.handsFree) "Desactivar manos libres" else "Activar manos libres")
                    },
                    onClick = {
                        menuOpen = false
                        controller.updateHandsFree(!controller.handsFree)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Borrar chat") },
                    onClick = { menuOpen = false; controller.clearChat() }
                )
            }
        }
    }
}

@Composable
private fun InputBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    onMic: () -> Unit,
    listening: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text("Escribe o habla...", fontSize = 14.sp) },
            shape = RoundedCornerShape(24.dp),
            maxLines = 4,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() })
        )
        Spacer(Modifier.width(8.dp))
        IconButton(
            onClick = onMic,
            modifier = Modifier
                .size(48.dp)
                .background(
                    if (listening) Color(0xFF35E0F2) else Color(0xFF10233A),
                    CircleShape
                )
        ) {
            Icon(
                Icons.Filled.Mic,
                contentDescription = "Hablar",
                tint = if (listening) Color(0xFF03121A) else Color(0xFF9FE8F5)
            )
        }
        Spacer(Modifier.width(4.dp))
        IconButton(
            onClick = onSend,
            enabled = value.isNotBlank(),
            modifier = Modifier
                .size(48.dp)
                .background(Color(0xFF35E0F2), CircleShape)
        ) {
            Icon(
                Icons.AutoMirrored.Filled.Send,
                contentDescription = "Enviar",
                tint = Color(0xFF03121A)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(message: ChatMessage, onCopy: () -> Unit) {
    val time = remember(message.time) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.time))
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            horizontalAlignment = if (message.fromUser) Alignment.End else Alignment.Start
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .combinedClickable(onClick = {}, onLongClick = onCopy),
                color = if (message.fromUser) Color(0xFF103A52) else Color(0xFF0A1A2B),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.dp,
                    if (message.fromUser) Color(0xFF1E6C8C) else Color(0xFF14324A)
                )
            ) {
                Text(
                    message.text,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    color = Color(0xFFE4F3FF),
                    fontSize = 15.sp,
                    lineHeight = 21.sp
                )
            }
            Text(
                time,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun LiveBubble(text: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(
            modifier = Modifier.widthIn(max = 320.dp),
            color = Color(0xFF0A1A2B),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Color(0xFF1E6C8C))
        ) {
            Text(
                text,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                color = Color(0xFFE4F3FF),
                fontSize = 15.sp,
                lineHeight = 21.sp
            )
        }
    }
}

@Composable
private fun ThinkingBubble(status: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(
            color = Color(0xFF0A1A2B),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Color(0xFF14324A))
        ) {
            Text(
                if (status.isBlank()) "Pensando..." else status,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 13.sp
            )
        }
    }
}
