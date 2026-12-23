package com.example.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.LoopCastApp
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps the dual video-loop + background songs engine running continuously in the background
 * across WhatsApp calls, TikTok Live, and screen-dim states.
 */
class StudioPlaybackService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var stateJob: Job? = null
  private var wakeLock: PowerManager.WakeLock? = null

  private data class NotificationKey(
    val videoTitle: String,
    val songTitle: String,
    val isPlaying: Boolean,
  )

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    startAsForeground()
    val app = application as LoopCastApp
    stateJob =
      serviceScope.launch {
        app.loopMediaEngine.snapshot
          .map { snap ->
            NotificationKey(
              videoTitle = snap.currentVideoTitle,
              songTitle = snap.currentSongTitle,
              isPlaying = snap.isVideosPlaying || snap.isSongsPlaying,
            )
          }
          .distinctUntilChanged()
          .collect { key ->
            syncWakeLock(key.isPlaying)
            updateNotification(key.videoTitle, key.songTitle, key.isPlaying)
          }
      }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val app = application as LoopCastApp
    when (intent?.action) {
      ACTION_PAUSE -> {
        app.loopMediaEngine.pauseAll()
        syncWakeLock(false)
      }
      ACTION_PLAY -> {
        app.loopMediaEngine.playAll()
        syncWakeLock(true)
      }
      ACTION_STOP -> {
        app.loopMediaEngine.pauseAll()
        syncWakeLock(false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
      }
      else -> startAsForeground()
    }
    return START_NOT_STICKY
  }

  override fun onDestroy() {
    stateJob?.cancel()
    serviceScope.cancel()
    releaseWakeLock()
    super.onDestroy()
  }

  private fun syncWakeLock(active: Boolean) {
    if (active) {
      if (wakeLock == null) {
        val pm = getSystemService(PowerManager::class.java)
        wakeLock =
          pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LoopCast::PlaybackWakeLock")?.apply {
            setReferenceCounted(false)
          }
      }
      if (wakeLock?.isHeld == false) {
        // Bounded 6-hour safety timeout prevents indefinite wake-lock leaks.
        wakeLock?.acquire(6 * 60 * 60 * 1000L)
      }
    } else {
      releaseWakeLock()
    }
  }

  private fun releaseWakeLock() {
    runCatching {
      if (wakeLock?.isHeld == true) wakeLock?.release()
    }
    wakeLock = null
  }

  private fun startAsForeground() {
    val notification = buildNotification("", "", isPlaying = false)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      ServiceCompat.startForeground(
        this,
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
  }

  private fun updateNotification(videoTitle: String, songTitle: String, isPlaying: Boolean) {
    val manager = getSystemService(NotificationManager::class.java) ?: return
    manager.notify(NOTIFICATION_ID, buildNotification(videoTitle, songTitle, isPlaying))
  }

  private fun buildNotification(
    videoTitle: String,
    songTitle: String,
    isPlaying: Boolean,
  ): Notification {
    val openIntent =
      PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )

    val toggleAction =
      if (isPlaying) {
        NotificationCompat.Action(
          android.R.drawable.ic_media_pause,
          "Pause",
          PendingIntent.getService(
            this,
            1,
            Intent(this, StudioPlaybackService::class.java).setAction(ACTION_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
          ),
        )
      } else {
        NotificationCompat.Action(
          android.R.drawable.ic_media_play,
          "Play",
          PendingIntent.getService(
            this,
            2,
            Intent(this, StudioPlaybackService::class.java).setAction(ACTION_PLAY),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
          ),
        )
      }

    val stopAction =
      NotificationCompat.Action(
        android.R.drawable.ic_menu_close_clear_cancel,
        "Stop",
        PendingIntent.getService(
          this,
          3,
          Intent(this, StudioPlaybackService::class.java).setAction(ACTION_STOP),
          PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ),
      )

    val contentText =
      buildString {
        append(if (videoTitle.isNotBlank()) "Video: $videoTitle" else "Video Loop Idle")
        if (songTitle.isNotBlank()) append(" • Song: $songTitle")
      }

    return NotificationCompat.Builder(this, LoopCastApp.CHANNEL_PLAYBACK)
      .setSmallIcon(R.drawable.ic_stat_loopcast)
      .setContentTitle(if (isPlaying) "LoopCast Running" else "LoopCast Ready")
      .setContentText(contentText)
      .setOngoing(isPlaying)
      .setOnlyAlertOnce(true)
      .setSilent(true)
      .setContentIntent(openIntent)
      .addAction(toggleAction)
      .addAction(stopAction)
      .build()
  }

  companion object {
    const val NOTIFICATION_ID = 1001
    const val ACTION_PLAY = "com.example.action.PLAY"
    const val ACTION_PAUSE = "com.example.action.PAUSE"
    const val ACTION_STOP = "com.example.action.STOP"

    fun ensureStarted(context: Context) {
      val intent = Intent(context, StudioPlaybackService::class.java)
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          context.startForegroundService(intent)
        } else {
          context.startService(intent)
        }
      }
    }
  }
}
