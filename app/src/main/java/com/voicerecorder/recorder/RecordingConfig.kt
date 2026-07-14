package com.voicerecorder.recorder

data class RecordingConfig(
    val sampleRate: SampleRate = SampleRate.RATE_16000,
    val maxDurationSeconds: Int = 3600,
    val maxDurationEnabled: Boolean = false,
    val savePath: String = ""
)
