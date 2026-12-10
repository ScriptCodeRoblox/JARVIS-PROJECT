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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.jarvis.assistant.ai.LlmClient
import com.jarvis.assistant.data.AppSettings
import com.jarvis.assistant.data.Settings
import kotlinx.coroutines.launch

@Composable
fun SetupScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val current = remember { Settings.read(context) }

    var provider by remember { mutableStateOf(if (current.provider in listOf("openrouter", "groq")) current.provider else "gemini") }
    var apiKey by remember { mutableStateOf(current.apiKey) }
    var model by remember { mutableStateOf(current.model.ifBlank { Settings.defaultModel(current.provider) }) }
    var userName by remember { mutableStateOf(current.userName) }

    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var testOk by remember { mutableStateOf(false) }

    fun draftSettings() = AppSettings(
        provider = provider,
        apiKey = apiKey,
        model = model,
        userName = userName,
        handsFree = current.handsFree,
        speakReplies = current.speakReplies,
        speechRate = current.speechRate,
        voiceName = current.voiceName,
        useTools = current.useTools
    )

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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProviderCard(
                title = "Gemini",
                subtitle = "Recomendado",
                selected = provider == "gemini",
                modifier = Modifier.weight(1f)
            ) {
                provider = "gemini"
                model = Settings.defaultModel("gemini")
                testResult = null
            }
            ProviderCard(
                title = "OpenRouter",
                subtitle = "Muchos modelos",
                selected = provider == "openrouter",
                modifier = Modifier.weight(1f)
            ) {
                provider = "openrouter"
                model = Settings.defaultModel("openrouter")
                testResult = null
            }
            ProviderCard(
                title = "Groq",
                subtitle = "Rapido y gratis",
                selected = provider == "groq",
                modifier = Modifier.weight(1f)
            ) {
                provider = "groq"
                model = Settings.defaultModel("groq")
                testResult = null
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
            onValueChange = { value ->
                apiKey = value
                testResult = null
                val detected = Settings.detectProvider(value)
                if (detected != null && detected != provider) {
                    provider = detected
                    model = Settings.defaultModel(detected)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Clave API") },
            placeholder = {
                Text(
                    when (provider) {
                        "openrouter" -> "sk-or-v1-..."
                        "groq" -> "gsk_..."
                        else -> "AIza..."
                    }
                )
            },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            shape = RoundedCornerShape(14.dp)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            when (provider) {
                "openrouter" ->
                    "Consiguela en openrouter.ai, seccion Keys. Los modelos con :free son gratis."
                "groq" ->
                    "Consiguela gratis en console.groq.com, seccion API Keys. Es rapida y da 1.000 peticiones al dia."
                else ->
                    "Consiguela gratis en aistudio.google.com, boton \"Create API key\"."
            },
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
            onValueChange = { model = it; testResult = null },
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
                Settings.save(context, draftSettings())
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

        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = {
                testing = true
                testResult = null
                scope.launch {
                    val outcome = runCatching { LlmClient().test(draftSettings()) }
                    testing = false
                    testOk = outcome.isSuccess
                    testResult = outcome.fold(
                        onSuccess = { "Conexion correcta. El modelo responde." },
                        onFailure = { it.message ?: "No pude conectar. Revisa la clave y tu internet." }
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = apiKey.isNotBlank() && !testing,
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(if (testing) "Probando..." else "Probar conexion")
        }

        testResult?.let { result ->
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = if (testOk) Color(0xFF0D2A1B) else Color(0xFF3A1210),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (testOk) Color(0xFF2E7D4F) else Color(0xFF7A2A24))
            ) {
                Text(
                    result,
                    modifier = Modifier.padding(12.dp),
                    color = if (testOk) Color(0xFFA9F0C0) else Color(0xFFFFB4AB),
                    fontSize = 12.sp
                )
            }
        }

        if (Settings.isConfigured(context)) {
            TextButton(onClick = onDone) {
                Text("Volver sin cambios", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            "Tu clave se guarda cifrada en este telefono. JARVIS no envia tus datos a ningun otro servidor.",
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
