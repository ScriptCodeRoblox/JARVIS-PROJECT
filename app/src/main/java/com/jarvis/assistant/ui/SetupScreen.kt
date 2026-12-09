package com.jarvis.assistant.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.data.AppSettings
import com.jarvis.assistant.data.Settings

@Composable
fun SetupScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val current = remember { Settings.read(context) }

    var provider by remember { mutableStateOf(if (current.provider == "openrouter") "openrouter" else "gemini") }
    var apiKey by remember { mutableStateOf(current.apiKey) }
    var model by remember { mutableStateOf(current.model.ifBlank { Settings.defaultModel(current.provider) }) }
    var userName by remember { mutableStateOf(current.userName) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF03070F), Color(0xFF071A29), Color(0xFF03070F))))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ArcReactor(120.dp)
        Spacer(Modifier.height(18.dp))
        Text(
            "J.A.R.V.I.S.",
            color = Color(0xFFBFF6FF),
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 8.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Tu asistente personal. Sin cuentas y sin suscripciones: solo tu clave de IA.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(28.dp))

        Text(
            "1. Elige tu proveedor",
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primary,
            fontSize = 12.sp,
            letterSpacing = 1.sp
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ProviderCard(
                title = "Google Gemini",
                subtitle = "Recomendado",
                selected = provider == "gemini",
                modifier = Modifier.weight(1f)
            ) {
                provider = "gemini"
                model = Settings.defaultModel("gemini")
            }
            ProviderCard(
                title = "OpenRouter",
                subtitle = "Muchos modelos",
                selected = provider == "openrouter",
                modifier = Modifier.weight(1f)
            ) {
                provider = "openrouter"
                model = Settings.defaultModel("openrouter")
            }
        }

        Spacer(Modifier.height(22.dp))
        Text(
            "2. Pega tu clave API",
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primary,
            fontSize = 12.sp,
            letterSpacing = 1.sp
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Clave API") },
            placeholder = { Text(if (provider == "gemini") "AIza..." else "sk-or-v1-...") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            shape = RoundedCornerShape(14.dp)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (provider == "gemini")
                "Consiguela gratis en aistudio.google.com, boton \"Get API key\"."
            else
                "Consiguela en openrouter.ai, seccion Keys. Los modelos con :free son gratis.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(18.dp))
        Text(
            "3. Ajustes opcionales",
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primary,
            fontSize = 12.sp,
            letterSpacing = 1.sp
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = model,
            onValueChange = { model = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Modelo") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp)
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = userName,
            onValueChange = { userName = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Como te llamas (opcional)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp)
        )

        Spacer(Modifier.height(26.dp))
        Button(
            onClick = {
                Settings.save(
                    context,
                    AppSettings(
                        provider = provider,
                        apiKey = apiKey,
                        model = model,
                        userName = userName
                    )
                )
                onDone()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            enabled = apiKey.isNotBlank(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text("Activar JARVIS", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }

        if (Settings.isConfigured(context)) {
            TextButton(onClick = onDone) {
                Text("Volver sin cambios", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            "Tu clave se guarda solo en este telefono. JARVIS no envia tus datos a ningun otro servidor.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ProviderCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) Color(0xFF0E3A4A) else Color(0xFF0A1626),
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else Color(0xFF1E4560)
        )
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                title,
                color = if (selected) Color(0xFFBFF6FF) else Color(0xFFDCEBFA),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        }
    }
}
