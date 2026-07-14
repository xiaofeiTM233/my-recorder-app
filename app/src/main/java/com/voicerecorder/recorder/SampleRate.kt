package com.voicerecorder.recorder

import android.media.AudioFormat

enum class SampleRate(val value: Int, val label: String) {
    RATE_8000(8000, "8 kHz"),
    RATE_16000(16000, "16 kHz"),
    RATE_48000(48000, "48 kHz");

    val channelConfig: Int = AudioFormat.CHANNEL_IN_MONO
    val audioFormat: Int = AudioFormat.ENCODING_PCM_16BIT

    companion object {
        fun fromValue(value: Int): SampleRate {
            return entries.find { it.value == value } ?: RATE_16000
        }
    }
}
