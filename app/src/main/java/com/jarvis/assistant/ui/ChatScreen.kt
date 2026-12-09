package com.jarvis.assistant.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.JarvisController
import com.jarvis.assistant.data.ChatMessage

@Composable
fun ChatScreen(controller: JarvisController, onOpenSettings: () -> Unit) {
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }

    LaunchedEffect(controller.messages.size, controller.busy) {
        if (controller.messages.isNotEmpty()) {
            listState.animateScrollToItem(controller.messages.size - 1)
        }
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
        Header(controller, onOpenSettings)

        Box(Modifier.weight(1f)) {
            if (controller.messages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ArcReactor(150.dp, active = controller.busy || controller.listening)
                    Spacer(Modifier.height(22.dp))
                    Text(
                        "SISTEMAS EN LINEA",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp,
                        letterSpacing = 4.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Toca el microfono y habla, o escribe abajo.\nPuedo abrir apps, decir el clima, buscar en internet, poner alarmas y recordar cosas por ti.",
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
                    MessageBubble(message)
                }
                if (controller.busy) {
                    item { ThinkingBubble(controller.status) }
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
                Text(
                    message,
                    modifier = Modifier.padding(12.dp),
                    color = Color(0xFFFFB4AB),
                    fontSize = 12.sp
                )
            }
        }

        if (controller.listening) {
            Text(
                "Escuchando...",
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
            onMic = { controller.startListening() },
            listening = controller.listening
        )
    }
}

@Composable
private fun Header(controller: JarvisController, onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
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
                controller.status.ifBlank { "En linea" },
                color = MaterialTheme.colorScheme.primary,
                fontSize = 11.sp,
                letterSpacing = 1.sp
            )
        }
        IconButton(onClick = { controller.clearChat() }) {
            Icon(
                Icons.Filled.DeleteOutline,
                contentDescription = "Borrar chat",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onOpenSettings) {
            Icon(
                Icons.Filled.Settings,
                contentDescription = "Ajustes",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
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

@Composable
private fun MessageBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 320.dp),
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
