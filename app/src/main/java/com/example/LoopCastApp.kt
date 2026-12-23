package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.data.StudioPreferencesRepository
import com.example.media.LoopMediaEngine
import com.example.media.MicAudioEngine

class LoopCastApp : Application() {

  val preferencesRepository: StudioPreferencesRepository by lazy {
    StudioPreferencesRepository(applicationContext)
  }

  val micAudioEngine: MicAudioEngine by lazy { MicAudioEngine() }

  val loopMediaEngine: LoopMediaEngine by lazy { LoopMediaEngine(applicationContext) }

  override fun onCreate() {
    super.onCreate()
    createNotificationChannels()
  }

  private fun createNotificationChannels() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java) ?: return
      val playbackChannel =
        NotificationChannel(
          CHANNEL_PLAYBACK,
          getString(R.string.notification_channel_playback),
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          description = "Keeps video loop and background songs running across WhatsApp & TikTok"
          setShowBadge(false)
        }
      val streamChannel =
        NotificationChannel(
          CHANNEL_STREAM,
          getString(R.string.notification_channel_stream),
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          description = "Active TikTok RTMP broadcast status"
          setShowBadge(false)
        }
      manager.createNotificationChannel(playbackChannel)
      manager.createNotificationChannel(streamChannel)
    }
  }

  companion object {
    const val CHANNEL_PLAYBACK = "loopcast_playback"
    const val CHANNEL_STREAM = "loopcast_stream"
  }
}
