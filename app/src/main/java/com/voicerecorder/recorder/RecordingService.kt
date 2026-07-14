package com.voicerecorder.recorder

import android.app.*
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.voicerecorder.R
import com.voicerecorder.util.PreferencesManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.StateFlow

class RecordingService : Service() {

    private val binder = LocalBinder()
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var audioRecorder: AudioRecorder? = null
    private lateinit var preferencesManager: PreferencesManager
    private var notificationManager: NotificationManager? = null

    inner class LocalBinder : Binder() {
        fun getService(): RecordingService = this@RecordingService
    }

    override fun onCreate() {
        super.onCreate()
        preferencesManager = PreferencesManager(this)
        notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startRecording()
        return START_STICKY
    }

    fun startRecording() {
        val config = RecordingConfig(
            sampleRate = preferencesManager.getSampleRate(),
            maxDurationSeconds = preferencesManager.getMaxDurationSeconds(),
            maxDurationEnabled = preferencesManager.isMaxDurationEnabled(),
            savePath = preferencesManager.getSavePath()
        )
        audioRecorder = AudioRecorder(config, serviceScope)
        audioRecorder?.start()
        startForeground(NOTIFICATION_ID, createNotification())
    }

    fun getProgress(): StateFlow<RecordingProgress>? = audioRecorder?.progress

    fun pauseRecording() {
        audioRecorder?.pause()
    }

    fun resumeRecording() {
        audioRecorder?.resume()
    }

    fun stopRecording() {
        audioRecorder?.stop()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.channel_recording),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_recording)
            setShowBadge(false)
        }
        notificationManager?.createNotificationChannel(channel)
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.recording))
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        audioRecorder?.stop()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "recording_channel"
        const val NOTIFICATION_ID = 1001
    }
}
