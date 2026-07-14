package com.voicerecorder.recorder

import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.text.SimpleDateFormat
import java.util.*

enum class RecorderState {
    IDLE,
    RECORDING,
    PAUSED
}

data class RecordingProgress(
    val state: RecorderState = RecorderState.IDLE,
    val elapsedMs: Long = 0,
    val currentFile: String = "",
    val segmentIndex: Int = 0
)

class AudioRecorder(
    private val config: RecordingConfig,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
) {
    private var audioRecord: AudioRecord? = null
    private var recordingJob: Job? = null

    private val _progress = MutableStateFlow(RecordingProgress())
    val progress: StateFlow<RecordingProgress> = _progress

    private var totalElapsedMs = 0L
    private var segmentStartTime = 0L
    private var segmentIndex = 0

    private val bufferSize: Int
        get() {
            val minBuffer = AudioRecord.getMinBufferSize(
                config.sampleRate.value,
                config.sampleRate.channelConfig,
                config.sampleRate.audioFormat
            )
            return maxOf(minBuffer, config.sampleRate.value * 2 / 10)
        }

    private var currentSegmentFile: File? = null

    fun start() {
        if (_progress.value.state != RecorderState.IDLE) return

        val minBuffer = AudioRecord.getMinBufferSize(
            config.sampleRate.value,
            config.sampleRate.channelConfig,
            config.sampleRate.audioFormat
        )
        if (minBuffer == AudioRecord.ERROR || minBuffer == AudioRecord.ERROR_BAD_VALUE) return

        audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            config.sampleRate.value,
            config.sampleRate.channelConfig,
            config.sampleRate.audioFormat,
            bufferSize
        )

        audioRecord?.startRecording() ?: return

        totalElapsedMs = 0
        segmentIndex = 0

        _progress.value = RecordingProgress(
            state = RecorderState.RECORDING,
            elapsedMs = 0,
            segmentIndex = segmentIndex
        )

        recordingJob = scope.launch {
            startNewSegment()
            val buffer = ByteArray(bufferSize)

            while (isActive && _progress.value.state != RecorderState.IDLE) {
                if (_progress.value.state == RecorderState.PAUSED) {
                    delay(100)
                    continue
                }

                val recorder = audioRecord ?: break
                val bytesRead = recorder.read(buffer, 0, buffer.size)
                if (bytesRead <= 0) continue

                val fos = currentSegmentFile?.let { FileOutputStream(it, true) }
                if (fos != null) {
                    fos.write(buffer, 0, bytesRead)
                    fos.close()

                    val elapsedMs = (bytesRead.toLong() * 1000) / (config.sampleRate.value * 2)
                    segmentStartTime += elapsedMs
                    totalElapsedMs += elapsedMs

                    _progress.value = _progress.value.copy(
                        elapsedMs = totalElapsedMs
                    )

                    if (config.maxDurationEnabled &&
                        segmentStartTime >= config.maxDurationSeconds * 1000L
                    ) {
                        finalizeCurrentSegment()
                        segmentIndex++
                        startNewSegment()
                    }
                }
            }

            stopInternal()
        }
    }

    private suspend fun startNewSegment() {
        closeCurrentSegment()

        val dateStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val fileName = "VR_${dateStr}_%03d.wav".format(segmentIndex + 1)
        val dir = File(config.savePath)
        if (!dir.exists()) dir.mkdirs()
        currentSegmentFile = File(dir, fileName)

        writeWavHeader(currentSegmentFile!!, 0)
        segmentStartTime = 0

        _progress.value = _progress.value.copy(
            currentFile = fileName,
            segmentIndex = segmentIndex
        )
    }

    fun pause() {
        if (_progress.value.state != RecorderState.RECORDING) return
        _progress.value = _progress.value.copy(state = RecorderState.PAUSED)
    }

    fun resume() {
        if (_progress.value.state != RecorderState.PAUSED) return
        _progress.value = _progress.value.copy(state = RecorderState.RECORDING)
    }

    fun stop() {
        if (_progress.value.state == RecorderState.IDLE) return
        _progress.value = _progress.value.copy(state = RecorderState.IDLE)
    }

    private fun stopInternal() {
        finalizeCurrentSegment()
        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (_: Exception) {}
        audioRecord = null
        recordingJob?.cancel()
        recordingJob = null
        _progress.value = RecordingProgress()
    }

    private fun finalizeCurrentSegment() {
        currentSegmentFile?.let { file ->
            updateWavHeader(file)
        }
    }

    private fun closeCurrentSegment() {
        finalizeCurrentSegment()
        currentSegmentFile = null
    }

    private fun writeWavHeader(file: File, dataSize: Int) {
        val totalDataLen = dataSize + 36
        val sampleRate = config.sampleRate.value
        val byteRate = sampleRate * 2
        val channels = 1
        val bitsPerSample = 16

        val header = ByteArray(44)
        header[0] = 'R'.code.toByte()
        header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte()
        header[3] = 'F'.code.toByte()
        writeInt32(header, 4, totalDataLen)
        header[8] = 'W'.code.toByte()
        header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte()
        header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte()
        header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte()
        header[15] = ' '.code.toByte()
        writeInt32(header, 16, 16)
        writeInt16(header, 20, 1)
        writeInt16(header, 22, channels)
        writeInt32(header, 24, sampleRate)
        writeInt32(header, 28, byteRate)
        writeInt16(header, 32, (channels * bitsPerSample / 8))
        writeInt16(header, 34, bitsPerSample)
        header[36] = 'd'.code.toByte()
        header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte()
        header[39] = 'a'.code.toByte()
        writeInt32(header, 40, dataSize)

        val fos = FileOutputStream(file)
        fos.write(header)
        fos.close()
    }

    private fun updateWavHeader(file: File) {
        if (!file.exists() || file.length() < 44) return
        try {
            val dataSize = (file.length() - 44).toInt()
            val raf = RandomAccessFile(file, "rw")
            raf.seek(4)
            writeInt32ToRaf(raf, dataSize + 36)
            raf.seek(40)
            writeInt32ToRaf(raf, dataSize)
            raf.close()
        } catch (_: Exception) {}
    }

    private fun writeInt32(array: ByteArray, offset: Int, value: Int) {
        array[offset] = (value and 0xFF).toByte()
        array[offset + 1] = ((value shr 8) and 0xFF).toByte()
        array[offset + 2] = ((value shr 16) and 0xFF).toByte()
        array[offset + 3] = ((value shr 24) and 0xFF).toByte()
    }

    private fun writeInt16(array: ByteArray, offset: Int, value: Int) {
        array[offset] = (value and 0xFF).toByte()
        array[offset + 1] = ((value shr 8) and 0xFF).toByte()
    }

    private fun writeInt32ToRaf(raf: RandomAccessFile, value: Int) {
        raf.write(value and 0xFF)
        raf.write((value shr 8) and 0xFF)
        raf.write((value shr 16) and 0xFF)
        raf.write((value shr 24) and 0xFF)
    }
}
