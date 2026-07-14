package com.voicerecorder

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.voicerecorder.recorder.RecorderState
import com.voicerecorder.recorder.RecordingService
import com.voicerecorder.ui.MainScreen
import com.voicerecorder.ui.RecordingListScreen
import com.voicerecorder.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VoiceRecorderApp()
            val context = LocalContext.current
            var hasPermission by remember { mutableStateOf(checkAudioPermission(context)) }

            LaunchedEffect(Unit) {
                hasPermission = checkAudioPermission(context)
            }
        }
    }
}

data class BottomNavItem(
    val label: String,
    val icon: ImageVector
)

data class RecordingUiState(
    val recorderState: RecorderState = RecorderState.IDLE,
    val elapsedMs: Long = 0,
    val currentFile: String = "",
    val segmentIndex: Int = 0
)

@Composable
fun VoiceRecorderApp() {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }

    var recordingService: RecordingService? by remember { mutableStateOf(null) }
    var uiState by remember { mutableStateOf(RecordingUiState()) }
    var bound by remember { mutableStateOf(false) }

    val connection = remember {
        object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                recordingService = (service as RecordingService.LocalBinder).getService()
                bound = true
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                recordingService = null
                bound = false
            }
        }
    }

    LaunchedEffect(bound, recordingService) {
        recordingService?.getProgress()?.collect { progress ->
            uiState = RecordingUiState(
                recorderState = progress.state,
                elapsedMs = progress.elapsedMs,
                currentFile = progress.currentFile,
                segmentIndex = progress.segmentIndex
            )
            if (progress.state == RecorderState.IDLE) {
                try {
                    context.unbindService(connection)
                } catch (_: Exception) {}
                bound = false
                recordingService = null
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                context.unbindService(connection)
            } catch (_: Exception) {}
        }
    }

    val startRecording: () -> Unit = {
        val intent = Intent(context, RecordingService::class.java)
        context.startForegroundService(intent)
        context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
    }

    val togglePause: () -> Unit = {
        when (uiState.recorderState) {
            RecorderState.RECORDING -> recordingService?.pauseRecording()
            RecorderState.PAUSED -> recordingService?.resumeRecording()
            else -> {}
        }
    }

    val stopRecording: () -> Unit = {
        recordingService?.stopRecording()
    }

    val tabs = listOf(
        BottomNavItem("录音", Icons.Filled.Mic),
        BottomNavItem("文件", Icons.Filled.LibraryMusic),
        BottomNavItem("设置", Icons.Filled.Settings)
    )

    MaterialTheme(colorScheme = lightColorScheme()) {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    tabs.forEachIndexed { index, item ->
                        NavigationBarItem(
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) },
                            selected = selectedTab == index,
                            onClick = { selectedTab = index }
                        )
                    }
                }
            }
        ) { paddingValues ->
            Box(modifier = Modifier.padding(paddingValues)) {
                when (selectedTab) {
                    0 -> MainScreen(
                        uiState = uiState,
                        onStartRecording = startRecording,
                        onTogglePause = togglePause,
                        onStopRecording = stopRecording
                    )
                    1 -> RecordingListScreen()
                    2 -> SettingsScreen()
                }
            }
        }
    }
}

private fun checkAudioPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context, Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED
}
