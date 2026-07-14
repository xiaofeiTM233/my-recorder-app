package com.voicerecorder.util

import android.content.Context
import android.content.SharedPreferences
import android.os.Environment
import com.voicerecorder.recorder.SampleRate

class PreferencesManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("recorder_prefs", Context.MODE_PRIVATE)

    companion object {
        const val KEY_SAMPLE_RATE = "sample_rate"
        const val KEY_MAX_DURATION_SECONDS = "max_duration_seconds"
        const val KEY_SAVE_PATH = "save_path"
        const val KEY_MAX_DURATION_ENABLED = "max_duration_enabled"

        const val DEFAULT_SAMPLE_RATE = 16000
        const val DEFAULT_MAX_DURATION_SECONDS = 3600
        const val DEFAULT_MAX_DURATION_ENABLED = false
    }

    fun getSampleRate(): SampleRate {
        val value = prefs.getInt(KEY_SAMPLE_RATE, DEFAULT_SAMPLE_RATE)
        return SampleRate.fromValue(value)
    }

    fun setSampleRate(sampleRate: SampleRate) {
        prefs.edit().putInt(KEY_SAMPLE_RATE, sampleRate.value).apply()
    }

    fun isMaxDurationEnabled(): Boolean {
        return prefs.getBoolean(KEY_MAX_DURATION_ENABLED, DEFAULT_MAX_DURATION_ENABLED)
    }

    fun setMaxDurationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MAX_DURATION_ENABLED, enabled).apply()
    }

    fun getMaxDurationSeconds(): Int {
        return prefs.getInt(KEY_MAX_DURATION_SECONDS, DEFAULT_MAX_DURATION_SECONDS)
    }

    fun setMaxDurationSeconds(seconds: Int) {
        prefs.edit().putInt(KEY_MAX_DURATION_SECONDS, seconds).apply()
    }

    fun getSavePath(): String {
        val defaultPath = Environment.getExternalStoragePublicDirectory(
            Environment.DIRECTORY_MUSIC
        ).absolutePath + "/VoiceRecorder"
        return prefs.getString(KEY_SAVE_PATH, defaultPath) ?: defaultPath
    }

    fun setSavePath(path: String) {
        prefs.edit().putString(KEY_SAVE_PATH, path).apply()
    }
}
