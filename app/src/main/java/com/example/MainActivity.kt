package com.example

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.core.signOut
import com.example.data.model.HudTab
import com.example.data.repository.JarvisRepository
import com.example.system.JarvisCommandHandler
import com.example.ui.components.HudBackgroundLayer
import com.example.ui.components.HudHeaderBanner
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.JarvisHudScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SystemTelemetryScreen
import com.example.ui.theme.HudAlertRed
import com.example.ui.theme.HudCyanBright
import com.example.ui.theme.HudDeepNavy
import com.example.ui.theme.HudPanelBg
import com.example.ui.theme.HudTextMuted
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudVoidBlack
import com.example.ui.theme.JarvisTheme
import com.example.ui.theme.ShareTechMonoFontFamily
import com.example.viewmodel.JarvisViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // App Check MUST run with launch intent before setContent, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            JarvisTheme {
                JarvisRoot()
            }
        }
    }
}

@Composable
private fun JarvisRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            JarvisAuthenticatedApp(uid = uid)
        }
    }
}

@Composable
private fun JarvisAuthenticatedApp(uid: String) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: JarvisViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                JarvisViewModel(
                    appContext = application,
                    repository = JarvisRepository(application)
                )
            }
        }
    )

    var activeTab by remember { mutableStateOf(HudTab.HUD) }
    var pendingWakeStart by remember { mutableStateOf(false) }

    val coreState by vm.coreState.collectAsStateWithLifecycle()
    val statusMessage by vm.statusMessage.collectAsStateWithLifecycle()
    val dialogTitle by vm.activeDialogTitle.collectAsStateWithLifecycle()
    val dialogText by vm.activeDialogText.collectAsStateWithLifecycle()
    val partialTranscript by vm.partialTranscript.collectAsStateWithLifecycle()
    val isListening by vm.isListening.collectAsStateWithLifecycle()
    val isSpeaking by vm.isSpeaking.collectAsStateWithLifecycle()
    val rmsLevel by vm.rmsLevel.collectAsStateWithLifecycle()
    val errorBanner by vm.errorBanner.collectAsStateWithLifecycle()
    val showVoicePopupFallback by vm.showVoicePopupFallback.collectAsStateWithLifecycle()
    val telemetry by vm.telemetry.collectAsStateWithLifecycle()
    val preferences by vm.preferences.collectAsStateWithLifecycle()
    val sessionsState by vm.sessionsState.collectAsStateWithLifecycle()
    val activeSessionId by vm.activeSessionId.collectAsStateWithLifecycle()
    val messagesState by vm.messagesState.collectAsStateWithLifecycle()
    val memoriesState by vm.memoriesState.collectAsStateWithLifecycle()
    val pendingConfirmation by vm.pendingConfirmation.collectAsStateWithLifecycle()
    val activeTtsEngine by vm.activeTtsEngine.collectAsStateWithLifecycle()
    val ttsLastError by vm.ttsLastError.collectAsStateWithLifecycle()

    val hasMicPermission = {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        vm.onPermissionResult(granted)
        if (granted) {
            vm.onMicButtonPressed(hasPermission = true, wakeMode = pendingWakeStart)
        }
        pendingWakeStart = false
    }

    val voicePopupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotEmpty()) {
                vm.submitPrompt(spoken)
            }
        }
    }

    val launchVoicePopup: () -> Unit = {
        runCatching {
            voicePopupLauncher.launch(vm.buildVoiceDialogIntent())
        }.onFailure {
            vm.onPermissionResult(hasMicPermission())
        }
    }

    val triggerMic = { wakeMode: Boolean ->
        if (hasMicPermission()) {
            vm.onMicButtonPressed(hasPermission = true, wakeMode = wakeMode)
        } else {
            pendingWakeStart = wakeMode
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    if (activeTab != HudTab.HUD) {
        BackHandler { activeTab = HudTab.HUD }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HudBackgroundLayer()

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                NavigationBar(
                    containerColor = HudDeepNavy.copy(alpha = 0.94f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    HudTab.entries.forEach { tab ->
                        val icon = when (tab) {
                            HudTab.HUD -> Icons.Filled.Dashboard
                            HudTab.SYSTEM -> Icons.Filled.Memory
                            HudTab.MEMORY -> Icons.Filled.History
                            HudTab.SETTINGS -> Icons.Filled.Settings
                        }
                        NavigationBarItem(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            icon = { Icon(icon, contentDescription = tab.label) },
                            label = {
                                Text(
                                    text = tab.label.uppercase(),
                                    fontFamily = ShareTechMonoFontFamily,
                                    fontSize = 10.sp
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = HudCyanBright,
                                selectedTextColor = HudCyanBright,
                                unselectedIconColor = HudTextMuted,
                                unselectedTextColor = HudTextMuted,
                                indicatorColor = HudCyanBright.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
            ) {
                if (activeTab != HudTab.HUD) {
                    HudHeaderBanner(
                        subtitle = when (activeTab) {
                            HudTab.SYSTEM -> "LIVE SYSTEM TELEMETRY"
                            HudTab.MEMORY -> "ENCRYPTED MEMORY ARCHIVE"
                            HudTab.SETTINGS -> "VOICE & CORE CONFIGURATION"
                            HudTab.HUD -> "AI ASSISTANT ONLINE"
                        },
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }

                when (activeTab) {
                    HudTab.HUD -> JarvisHudScreen(
                        coreState = coreState,
                        statusMessage = statusMessage,
                        dialogTitle = dialogTitle,
                        dialogText = dialogText,
                        partialTranscript = partialTranscript,
                        isListening = isListening,
                        isSpeaking = isSpeaking,
                        rmsLevel = rmsLevel,
                        errorBanner = errorBanner,
                        showVoicePopupFallback = showVoicePopupFallback,
                        telemetry = telemetry,
                        preferences = preferences,
                        onMicClick = { triggerMic(false) },
                        onVoicePopupClick = launchVoicePopup,
                        onWakeModeClick = { triggerMic(true) },
                        onSendText = { vm.submitPrompt(it) },
                        onStopAudio = { vm.stopSpeaking() },
                        onReplayAudio = { vm.replayLastResponse() },
                        onDismissError = { vm.dismissError() },
                        onOpenMemory = { activeTab = HudTab.MEMORY },
                        onOpenSettings = { activeTab = HudTab.SETTINGS },
                        onOpenBrowser = { JarvisCommandHandler.openUrl(context, "https://www.google.com") },
                        onOpenMedia = { JarvisCommandHandler.openUrl(context, "https://www.youtube.com") },
                        onOpenMail = { JarvisCommandHandler.openEmail(context) },
                        onRequestShutdown = { vm.requestShutdown() }
                    )

                    HudTab.SYSTEM -> SystemTelemetryScreen(
                        telemetry = telemetry,
                        preferences = preferences,
                        onOpenMemory = { activeTab = HudTab.MEMORY },
                        onOpenSettings = { activeTab = HudTab.SETTINGS },
                        onOpenBrowser = { JarvisCommandHandler.openUrl(context, "https://www.google.com") },
                        onOpenMedia = { JarvisCommandHandler.openUrl(context, "https://www.youtube.com") },
                        onOpenMail = { JarvisCommandHandler.openEmail(context) },
                        onRequestShutdown = { vm.requestShutdown() }
                    )

                    HudTab.MEMORY -> MemoryScreen(
                        sessionsState = sessionsState,
                        activeSessionId = activeSessionId,
                        messagesState = messagesState,
                        memoriesState = memoriesState,
                        onSelectSession = { vm.selectSession(it) },
                        onNewSession = { vm.startNewSession() },
                        onDeleteSession = { vm.deleteSession(it) },
                        onClearAllHistory = { vm.requestClearAllHistory() },
                        onAddMemory = { fact, cat -> vm.addManualMemory(fact, cat) },
                        onDeleteMemory = { vm.removeMemory(it) }
                    )

                    HudTab.SETTINGS -> SettingsScreen(
                        preferences = preferences,
                        isElevenLabsConfigured = vm.isElevenLabsConfigured,
                        activeTtsEngine = activeTtsEngine,
                        ttsLastError = ttsLastError,
                        onSavePreferences = { vm.savePreferences(it) },
                        onReplayTestVoice = { vm.replayLastResponse() },
                        onSignOut = {
                            vm.stopSpeaking()
                            signOut(credentialManager, scope)
                        }
                    )
                }
            }
        }

        // Permission confirmation dialog for sensitive/destructive actions
        val confirmation = pendingConfirmation
        if (confirmation != null) {
            AlertDialog(
                onDismissRequest = { vm.dismissConfirmation() },
                containerColor = HudPanelBg,
                titleContentColor = HudTextPrimary,
                textContentColor = HudTextPrimary,
                title = {
                    Text(confirmation.title, fontFamily = ShareTechMonoFontFamily, color = HudCyanBright)
                },
                text = { Text(confirmation.description) },
                confirmButton = {
                    Button(
                        onClick = {
                            confirmation.onConfirm()
                            vm.dismissConfirmation()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HudAlertRed,
                            contentColor = HudTextPrimary
                        ),
                        modifier = Modifier.testTag("confirm_dialog_button")
                    ) {
                        Text(confirmation.actionLabel.uppercase(), fontFamily = ShareTechMonoFontFamily)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { vm.dismissConfirmation() },
                        modifier = Modifier.testTag("cancel_dialog_button")
                    ) {
                        Text("CANCEL", fontFamily = ShareTechMonoFontFamily, color = HudCyanBright)
                    }
                }
            )
        }
    }
}
