package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.api.GeminiTutorManager
import com.example.data.AppRepository
import com.example.data.UserConfig
import com.example.service.LockService
import com.example.ui.screens.MainScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.screens.TutorChatScreen
import com.example.ui.screens.UninstallScreen
import com.example.ui.theme.MyApplicationTheme

enum class Screen {
    Setup,
    Dashboard,
    ChatTutor,
    DeactivateUninstall
}

class MainActivity : ComponentActivity() {

    private lateinit var repository: AppRepository
    private lateinit var tutorManager: GeminiTutorManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        repository = AppRepository.getInstance(this)
        tutorManager = GeminiTutorManager(this)

        // Pre-initialize Text-to-Speech early so it is ready for welcome messages and lessons
        com.example.util.SpeechManager.getInstance(this)

        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                val userConfigState by repository.userConfigFlow.collectAsStateWithLifecycle(initialValue = null)

                // Ensure default config is seeded if database is empty
                LaunchedEffect(Unit) {
                    repository.getUserConfig()
                }

                var currentScreen by remember { mutableStateOf(Screen.Dashboard) }

                // Manage startup screen based on registration state
                LaunchedEffect(userConfigState) {
                    val config = userConfigState
                    if (config != null) {
                        if (!config.isRegistered) {
                            currentScreen = Screen.Setup
                        } else {
                            // If they are registered and lock mode is >= 2, make sure background service is active
                            if (config.lockMode >= 2 && !LockService.isServiceRunning) {
                                LockService.startService(this@MainActivity)
                            }
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color(0xFF0F172A)
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (userConfigState == null) {
                            // Initial Loading State
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = Color(0xFF3B82F6))
                            }
                        } else {
                            when (currentScreen) {
                                Screen.Setup -> {
                                    SetupScreen(
                                        repository = repository,
                                        onRegistrationSuccess = {
                                            currentScreen = Screen.Dashboard
                                        }
                                    )
                                }
                                Screen.Dashboard -> {
                                    MainScreen(
                                        repository = repository,
                                        onNavigateToChat = { currentScreen = Screen.ChatTutor },
                                        onNavigateToUninstall = { currentScreen = Screen.DeactivateUninstall }
                                    )
                                }
                                Screen.ChatTutor -> {
                                    TutorChatScreen(
                                        repository = repository,
                                        tutorManager = tutorManager,
                                        onBack = { currentScreen = Screen.Dashboard }
                                    )
                                }
                                Screen.DeactivateUninstall -> {
                                    UninstallScreen(
                                        repository = repository,
                                        onBack = { currentScreen = Screen.Dashboard }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
