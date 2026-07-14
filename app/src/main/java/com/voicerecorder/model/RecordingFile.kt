package com.voicerecorder.model

data class RecordingFile(
    val name: String,
    val path: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val sampleRate: Int,
    val createdAt: Long
) {
    val formattedDuration: String
        get() {
            val totalSeconds = durationMs / 1000
            val hours = totalSeconds / 3600
            val minutes = (totalSeconds % 3600) / 60
            val seconds = totalSeconds % 60
            return if (hours > 0) {
                "%d:%02d:%02d".format(hours, minutes, seconds)
            } else {
                "%02d:%02d".format(minutes, seconds)
            }
        }

    val formattedSize: String
        get() {
            val kb = sizeBytes / 1024.0
            return if (kb >= 1024) {
                "%.1f MB".format(kb / 1024)
            } else {
                "%.1f KB".format(kb)
            }
        }
}
