package com.voicerecorder.ui

import android.media.MediaMetadataRetriever
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.voicerecorder.model.RecordingFile
import com.voicerecorder.util.PreferencesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordingListScreen(
    refreshTrigger: Int = 0
) {
    val context = LocalContext.current
    val preferencesManager = remember { PreferencesManager(context) }
    var files by remember { mutableStateOf<List<RecordingFile>>(emptyList()) }
    var showDeleteDialog by remember { mutableStateOf<RecordingFile?>(null) }

    LaunchedEffect(refreshTrigger) {
        files = withContext(Dispatchers.IO) {
            val dir = File(preferencesManager.getSavePath())
            if (!dir.exists()) return@withContext emptyList()
            dir.listFiles()
                ?.filter { it.extension.equals("wav", ignoreCase = true) }
                ?.sortedByDescending { it.lastModified() }
                ?.map { file ->
                    val sampleRate = getWavSampleRate(file)
                    val duration = getWavDuration(file, sampleRate)
                    RecordingFile(
                        name = file.name,
                        path = file.absolutePath,
                        durationMs = duration,
                        sizeBytes = file.length(),
                        sampleRate = sampleRate,
                        createdAt = file.lastModified()
                    )
                } ?: emptyList()
        }
    }

    if (files.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "暂无录音文件",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(files, key = { it.path }) { file ->
                RecordingItem(
                    file = file,
                    onClick = { },
                    onDelete = { showDeleteDialog = file }
                )
            }
        }
    }

    showDeleteDialog?.let { file ->
        AlertDialog(
            onDismissRequest = { showDeleteDialog = null },
            title = { Text("删除录音") },
            text = { Text("确定要删除 ${file.name} 吗？此操作不可恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        File(file.path).delete()
                        showDeleteDialog = null
                        files = files.filter { it.path != file.path }
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = null }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
fun RecordingItem(
    file: RecordingFile,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.AudioFile,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row {
                    Text(
                        text = file.formattedDuration,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = " | ",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = file.formattedSize,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = " | ",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (file.sampleRate > 0) "${file.sampleRate / 1000}kHz" else "-",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "删除",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private fun getWavDuration(file: File, sampleRate: Int): Long {
    return try {
        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(file.absolutePath)
        val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
        retriever.release()
        durationStr?.toLongOrNull() ?: 0L
    } catch (_: Exception) {
        if (sampleRate > 0) file.length() / (sampleRate * 2L) * 1000L else 0L
    }
}

private fun getWavSampleRate(file: File): Int {
    return try {
        RandomAccessFile(file, "r").use { raf ->
            val header = ByteArray(28)
            if (raf.read(header) < 28) return 0
            val riff = String(header, 0, 4, Charsets.US_ASCII)
            val wave = String(header, 8, 4, Charsets.US_ASCII)
            if (riff != "RIFF" || wave != "WAVE") return 0
            (header[24].toInt() and 0xFF) or
                ((header[25].toInt() and 0xFF) shl 8) or
                ((header[26].toInt() and 0xFF) shl 16) or
                ((header[27].toInt() and 0xFF) shl 24)
        }
    } catch (_: Exception) {
        0
    }
}
