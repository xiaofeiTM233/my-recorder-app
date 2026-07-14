package com.voicerecorder.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.voicerecorder.RecordingUiState
import com.voicerecorder.recorder.RecorderState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    uiState: RecordingUiState,
    onStartRecording: () -> Unit,
    onTogglePause: () -> Unit,
    onStopRecording: () -> Unit
) {
    val context = LocalContext.current
    var hasPermission by remember { mutableStateOf(checkAudioPermission(context)) }
    val recorderState = uiState.recorderState
    val elapsedMs = uiState.elapsedMs
    val currentFile = uiState.currentFile
    val segmentIndex = uiState.segmentIndex

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasPermission = grants[Manifest.permission.RECORD_AUDIO] == true
    }

    val formattedTime = formatTime(elapsedMs)

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val recordingColor by animateColorAsState(
        targetValue = when (recorderState) {
            RecorderState.RECORDING -> MaterialTheme.colorScheme.error
            RecorderState.PAUSED -> MaterialTheme.colorScheme.tertiary
            RecorderState.IDLE -> MaterialTheme.colorScheme.primary
        },
        label = "buttonColor"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(48.dp))

        Text(
            text = when (recorderState) {
                RecorderState.IDLE -> "就绪"
                RecorderState.RECORDING -> "录音中"
                RecorderState.PAUSED -> "已暂停"
            },
            fontSize = 20.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .size(120.dp)
                .clip(CircleShape)
                .background(recordingColor.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = formattedTime,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = recordingColor
            )
        }

        if (currentFile.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = currentFile,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (segmentIndex > 0) {
                Text(
                    text = "第 ${segmentIndex + 1} 段",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        if (!hasPermission) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "需要录音权限才能使用",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.RECORD_AUDIO,
                                Manifest.permission.POST_NOTIFICATIONS
                            )
                        )
                    } else {
                        permissionLauncher.launch(
                            arrayOf(Manifest.permission.RECORD_AUDIO)
                        )
                    }
                }) {
                    Text("授予权限")
                }
            }
        } else {
            Button(
                onClick = {
                    when (recorderState) {
                        RecorderState.IDLE -> onStartRecording()
                        RecorderState.RECORDING -> onTogglePause()
                        RecorderState.PAUSED -> onTogglePause()
                    }
                },
                modifier = Modifier
                    .size(80.dp)
                    .then(
                        if (recorderState == RecorderState.RECORDING) {
                            Modifier.scale(pulseScale)
                        } else Modifier
                    ),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = recordingColor),
                contentPadding = PaddingValues(0.dp)
            ) {
                Icon(
                    imageVector = when (recorderState) {
                        RecorderState.IDLE -> Icons.Filled.FiberManualRecord
                        RecorderState.RECORDING -> Icons.Filled.Pause
                        RecorderState.PAUSED -> Icons.Filled.PlayArrow
                    },
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }

            if (recorderState != RecorderState.IDLE) {
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onStopRecording,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("停止录音")
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

private fun formatTime(millis: Long): String {
    val totalSeconds = millis / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

private fun checkAudioPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context, Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED
}
