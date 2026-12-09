package com.jarvis.assistant

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.jarvis.assistant.data.Settings
import com.jarvis.assistant.ui.ChatScreen
import com.jarvis.assistant.ui.JarvisTheme
import com.jarvis.assistant.ui.SetupScreen

class MainActivity : ComponentActivity() {

    private val micPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            JarvisTheme {
                val context = applicationContext
                var showSetup by remember { mutableStateOf(!Settings.isConfigured(context)) }

                LaunchedEffect(Unit) {
                    if (ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.RECORD_AUDIO
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        micPermission.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (showSetup) {
                        SetupScreen(onDone = { showSetup = false })
                    } else {
                        val controller = remember { JarvisController(context) }
                        DisposableEffect(Unit) {
                            onDispose { controller.destroy() }
                        }
                        ChatScreen(
                            controller = controller,
                            onOpenSettings = { showSetup = true }
                        )
                    }
                }
            }
        }
    }
}
