package com.voicerecorder.ui

import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.voicerecorder.recorder.SampleRate
import com.voicerecorder.util.PreferencesManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val preferencesManager = remember { PreferencesManager(context) }

    var sampleRate by remember { mutableStateOf(preferencesManager.getSampleRate()) }
    var maxDurationEnabled by remember { mutableStateOf(preferencesManager.isMaxDurationEnabled()) }
    var maxDurationSeconds by remember { mutableStateOf(preferencesManager.getMaxDurationSeconds()) }
    var savePath by remember { mutableStateOf(preferencesManager.getSavePath()) }
    var showSampleRateDialog by remember { mutableStateOf(false) }
    var showDurationPicker by remember { mutableStateOf(false) }
    var showPathDialog by remember { mutableStateOf(false) }
    var durationHours by remember { mutableStateOf("1") }
    var durationMinutes by remember { mutableStateOf("0") }
    var durationSeconds by remember { mutableStateOf("0") }

    val dirPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            val docId = uri.toString()
            val path = docId.replace("content://com.android.externalstorage.documents/tree/primary%3A", "")
                .replace("%2F", "/")
            val fullPath = "${Environment.getExternalStorageDirectory().absolutePath}/$path"
            preferencesManager.setSavePath(fullPath)
            savePath = fullPath
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "录音设置",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        SettingsCard(
            title = "采样率",
            subtitle = sampleRate.label,
            icon = Icons.Filled.GraphicEq,
            onClick = { showSampleRateDialog = true }
        )

        Spacer(modifier = Modifier.height(12.dp))

        SettingsCard(
            title = "录音分段",
            subtitle = if (maxDurationEnabled) "每段 ${formatDurationHMS(maxDurationSeconds)}" else "关闭",
            icon = Icons.Filled.Timer,
            onClick = { showDurationPicker = true }
        ) {
            Switch(
                checked = maxDurationEnabled,
                onCheckedChange = {
                    maxDurationEnabled = it
                    preferencesManager.setMaxDurationEnabled(it)
                }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        SettingsCard(
            title = "保存路径",
            subtitle = savePath,
            icon = Icons.Filled.Folder,
            onClick = { showPathDialog = true }
        )
    }

    if (showSampleRateDialog) {
        AlertDialog(
            onDismissRequest = { showSampleRateDialog = false },
            title = { Text("选择采样率") },
            text = {
                Column {
                    SampleRate.entries.forEach { rate ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    sampleRate = rate
                                    preferencesManager.setSampleRate(rate)
                                    showSampleRateDialog = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = sampleRate == rate,
                                onClick = {
                                    sampleRate = rate
                                    preferencesManager.setSampleRate(rate)
                                    showSampleRateDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = rate.label,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSampleRateDialog = false }) {
                    Text("关闭")
                }
            }
        )
    }

    if (showDurationPicker) {
        val initSeconds = maxDurationSeconds.coerceAtLeast(1)
        val initH = initSeconds / 3600
        val initM = (initSeconds % 3600) / 60
        val initS = initSeconds % 60

        LaunchedEffect(showDurationPicker) {
            durationHours = initH.toString()
            durationMinutes = initM.toString()
            durationSeconds = initS.toString()
        }

        AlertDialog(
            onDismissRequest = { showDurationPicker = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("分段时长")
                    Spacer(modifier = Modifier.weight(1f))
                    Switch(
                        checked = maxDurationEnabled,
                        onCheckedChange = {
                            maxDurationEnabled = it
                            preferencesManager.setMaxDurationEnabled(it)
                        }
                    )
                }
            },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DurationInput(
                        value = durationHours,
                        onValueChange = { durationHours = it },
                        label = "时",
                        maxLength = 2
                    )
                    Text(" : ", style = MaterialTheme.typography.headlineSmall)
                    DurationInput(
                        value = durationMinutes,
                        onValueChange = { durationMinutes = it },
                        label = "分",
                        maxLength = 2
                    )
                    Text(" : ", style = MaterialTheme.typography.headlineSmall)
                    DurationInput(
                        value = durationSeconds,
                        onValueChange = { durationSeconds = it },
                        label = "秒",
                        maxLength = 2
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val h = durationHours.toIntOrNull()?.coerceIn(0, 99) ?: 0
                    val m = durationMinutes.toIntOrNull()?.coerceIn(0, 59) ?: 0
                    val s = durationSeconds.toIntOrNull()?.coerceIn(0, 59) ?: 0
                    val total = (h * 3600 + m * 60 + s).coerceAtLeast(1)
                    maxDurationSeconds = total
                    preferencesManager.setMaxDurationSeconds(total)
                    showDurationPicker = false
                }) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDurationPicker = false }) {
                    Text("取消")
                }
            }
        )
    }

    if (showPathDialog) {
        AlertDialog(
            onDismissRequest = { showPathDialog = false },
            title = { Text("当前保存路径") },
            text = { Text(savePath) },
            confirmButton = {
                TextButton(onClick = {
                    showPathDialog = false
                    dirPickerLauncher.launch(null)
                }) {
                    Text("选择文件夹")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPathDialog = false }) {
                    Text("关闭")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    trailing: @Composable (() -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (trailing != null) {
                trailing()
            }
        }
    }
}

private fun formatDurationHMS(totalSeconds: Int): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

@Composable
private fun DurationInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    maxLength: Int
) {
    OutlinedTextField(
        value = value,
        onValueChange = { v ->
            val filtered = v.filter { it.isDigit() }
            if (filtered.length <= maxLength) {
                onValueChange(filtered)
            }
        },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.width(72.dp)
    )
}
