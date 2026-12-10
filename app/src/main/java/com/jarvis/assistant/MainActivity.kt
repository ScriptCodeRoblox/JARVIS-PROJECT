package com.jarvis.assistant

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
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
import com.jarvis.assistant.ui.MemoryScreen
import com.jarvis.assistant.ui.PreferencesScreen
import com.jarvis.assistant.ui.SetupScreen

class MainActivity : ComponentActivity() {

    private enum class Screen { SETUP, CHAT, PREFS, MEMORY }

    private val micLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    private val contactsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    private val calendarLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            JarvisTheme {
                val context = applicationContext
                val controller = remember { JarvisController(context) }
                var screen by remember {
                    mutableStateOf(if (Settings.isConfigured(context)) Screen.CHAT else Screen.SETUP)
                }

                DisposableEffect(Unit) {
                    onDispose { controller.destroy() }
                }

                LaunchedEffect(Unit) {
                    if (ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.RECORD_AUDIO
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }

                BackHandler(enabled = screen != Screen.CHAT) {
                    screen = Screen.CHAT
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    when (screen) {
                        Screen.SETUP -> SetupScreen(
                            onDone = {
                                controller.refreshSettings()
                                screen = Screen.CHAT
                            }
                        )

                        Screen.CHAT -> ChatScreen(
                            controller = controller,
                            onOpenSettings = { screen = Screen.PREFS },
                            onOpenMemory = { screen = Screen.MEMORY },
                            onRequestMic = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                        )

                        Screen.PREFS -> PreferencesScreen(
                            controller = controller,
                            onBack = { screen = Screen.CHAT },
                            onChangeKey = { screen = Screen.SETUP },
                            onOpenMemory = { screen = Screen.MEMORY },
                            onRequestPermission = { permission ->
                                when (permission) {
                                    Manifest.permission.RECORD_AUDIO ->
                                        micLauncher.launch(permission)
                                    Manifest.permission.READ_CONTACTS ->
                                        contactsLauncher.launch(permission)
                                    Manifest.permission.READ_CALENDAR ->
                                        calendarLauncher.launch(permission)
                                }
                            }
                        )

                        Screen.MEMORY -> MemoryScreen(onBack = { screen = Screen.CHAT })
                    }
                }
            }
        }
    }
}
