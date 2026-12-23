package com.example.media

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.MediaTrack
import com.example.data.PlaybackSnapshot
import com.example.data.StudioPreferencesRepository
import com.example.data.VideoScaleMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Owns two independent ExoPlayer instances with local WakeMode for reliable background looping:
 * 1) Video Loop Player (no camera, infinite REPEAT_MODE_ALL)
 * 2) Songs Playlist Player (independent REPEAT_MODE_ALL playing simultaneously)
 */
@OptIn(UnstableApi::class)
class LoopMediaEngine(private val context: Context) {

  private val mainHandler = Handler(Looper.getMainLooper())
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private val _snapshot = MutableStateFlow(PlaybackSnapshot())
  val snapshot: StateFlow<PlaybackSnapshot> = _snapshot.asStateFlow()

  private var videoTracks: List<MediaTrack> = emptyList()
  private var songTracks: List<MediaTrack> = emptyList()

  private var videoPlayerInstance: ExoPlayer? = null
  private var songPlayerInstance: ExoPlayer? = null

  private var consecutiveVideoErrors = 0
  private var consecutiveSongErrors = 0
  private var tickerJob: Job? = null

  fun getVideoPlayer(): ExoPlayer {
    videoPlayerInstance?.let { return it }
    val loadControl =
      DefaultLoadControl.Builder()
        .setBufferDurationsMs(2_500, 10_000, 1_000, 2_000)
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    val player =
      ExoPlayer.Builder(context)
        .setLoadControl(loadControl)
        .build()
        .apply {
          val attrs =
            AudioAttributes.Builder()
              .setUsage(C.USAGE_MEDIA)
              .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
              .build()
          // handleAudioFocus = false keeps Video Loop & Songs playing simultaneously
          setAudioAttributes(attrs, false)
          setWakeMode(C.WAKE_MODE_LOCAL)
          repeatMode = Player.REPEAT_MODE_ALL
          videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
          volume = 0f
          addListener(videoListener)
        }
    videoPlayerInstance = player
    return player
  }

  fun getSongPlayer(): ExoPlayer {
    songPlayerInstance?.let { return it }
    val loadControl =
      DefaultLoadControl.Builder()
        .setBufferDurationsMs(2_000, 8_000, 750, 1_500)
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    val player =
      ExoPlayer.Builder(context)
        .setLoadControl(loadControl)
        .build()
        .apply {
          val attrs =
            AudioAttributes.Builder()
              .setUsage(C.USAGE_MEDIA)
              .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
              .build()
          setAudioAttributes(attrs, false)
          setWakeMode(C.WAKE_MODE_LOCAL)
          repeatMode = Player.REPEAT_MODE_ALL
          volume = 0.85f
          addListener(songListener)
        }
    songPlayerInstance = player
    return player
  }

  fun setVideoPlaylist(tracks: List<MediaTrack>) {
    runOnMain {
      val safeTracks = tracks.filter { StudioPreferencesRepository.isAllowedMediaUri(it.uriString) }
      if (safeTracks == videoTracks) return@runOnMain
      consecutiveVideoErrors = 0
      val player = getVideoPlayer()
      val previousId = player.currentMediaItem?.mediaId
      val previousPos = player.currentPosition.coerceAtLeast(0L)
      val wasPlaying = player.isPlaying

      videoTracks = safeTracks
      val items = safeTracks.map { it.toMediaItem() }
      if (items.isEmpty()) {
        player.stop()
        player.clearMediaItems()
      } else {
        val matchingIndex = items.indexOfFirst { it.mediaId == previousId }
        if (matchingIndex >= 0) {
          player.setMediaItems(items, matchingIndex, previousPos)
        } else {
          player.setMediaItems(items, 0, 0L)
        }
        player.prepare()
        if (wasPlaying) player.play()
      }
      refreshSnapshot()
    }
  }

  fun setSongPlaylist(tracks: List<MediaTrack>) {
    runOnMain {
      val safeTracks = tracks.filter { StudioPreferencesRepository.isAllowedMediaUri(it.uriString) }
      if (safeTracks == songTracks) return@runOnMain
      consecutiveSongErrors = 0
      val player = getSongPlayer()
      val previousId = player.currentMediaItem?.mediaId
      val previousPos = player.currentPosition.coerceAtLeast(0L)
      val wasPlaying = player.isPlaying

      songTracks = safeTracks
      val items = safeTracks.map { it.toMediaItem() }
      if (items.isEmpty()) {
        player.stop()
        player.clearMediaItems()
      } else {
        val matchingIndex = items.indexOfFirst { it.mediaId == previousId }
        if (matchingIndex >= 0) {
          player.setMediaItems(items, matchingIndex, previousPos)
        } else {
          player.setMediaItems(items, 0, 0L)
        }
        player.prepare()
        if (wasPlaying) player.play()
      }
      refreshSnapshot()
    }
  }

  fun setVideoVolume(volume: Float) {
    runOnMain { getVideoPlayer().volume = volume.coerceIn(0f, 1f) }
  }

  fun setSongVolume(volume: Float) {
    runOnMain { getSongPlayer().volume = volume.coerceIn(0f, 1f) }
  }

  fun setVideoScaleMode(mode: VideoScaleMode) {
    runOnMain {
      getVideoPlayer().videoScalingMode =
        when (mode) {
          VideoScaleMode.FILL_VERTICAL -> C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
          VideoScaleMode.FIT_CENTER -> C.VIDEO_SCALING_MODE_SCALE_TO_FIT
        }
    }
  }

  fun setShuffleVideos(enabled: Boolean) {
    runOnMain {
      getVideoPlayer().shuffleModeEnabled = enabled
      refreshSnapshot()
    }
  }

  fun setShuffleSongs(enabled: Boolean) {
    runOnMain {
      getSongPlayer().shuffleModeEnabled = enabled
      refreshSnapshot()
    }
  }

  fun playAll() {
    runOnMain {
      consecutiveVideoErrors = 0
      consecutiveSongErrors = 0
      if (videoTracks.isNotEmpty()) {
        val vp = getVideoPlayer()
        if (vp.playbackState == Player.STATE_IDLE) vp.prepare()
        vp.play()
      }
      if (songTracks.isNotEmpty()) {
        val sp = getSongPlayer()
        if (sp.playbackState == Player.STATE_IDLE) sp.prepare()
        sp.play()
      }
      ensureTicker()
      refreshSnapshot()
    }
  }

  fun pauseAll() {
    runOnMain {
      videoPlayerInstance?.pause()
      songPlayerInstance?.pause()
      refreshSnapshot()
    }
  }

  fun toggleVideosPlayPause() {
    runOnMain {
      val vp = getVideoPlayer()
      if (vp.isPlaying) {
        vp.pause()
      } else if (videoTracks.isNotEmpty()) {
        consecutiveVideoErrors = 0
        if (vp.playbackState == Player.STATE_IDLE) vp.prepare()
        vp.play()
        ensureTicker()
      }
      refreshSnapshot()
    }
  }

  fun toggleSongsPlayPause() {
    runOnMain {
      val sp = getSongPlayer()
      if (sp.isPlaying) {
        sp.pause()
      } else if (songTracks.isNotEmpty()) {
        consecutiveSongErrors = 0
        if (sp.playbackState == Player.STATE_IDLE) sp.prepare()
        sp.play()
        ensureTicker()
      }
      refreshSnapshot()
    }
  }

  fun jumpToVideo(index: Int) {
    runOnMain {
      val vp = getVideoPlayer()
      if (index in 0 until vp.mediaItemCount) {
        consecutiveVideoErrors = 0
        vp.seekTo(index, 0L)
        if (!vp.isPlaying) {
          if (vp.playbackState == Player.STATE_IDLE) vp.prepare()
          vp.play()
        }
        ensureTicker()
        refreshSnapshot()
      }
    }
  }

  fun jumpToSong(index: Int) {
    runOnMain {
      val sp = getSongPlayer()
      if (index in 0 until sp.mediaItemCount) {
        consecutiveSongErrors = 0
        sp.seekTo(index, 0L)
        if (!sp.isPlaying) {
          if (sp.playbackState == Player.STATE_IDLE) sp.prepare()
          sp.play()
        }
        ensureTicker()
        refreshSnapshot()
      }
    }
  }

  fun nextVideo() {
    runOnMain {
      val vp = getVideoPlayer()
      if (vp.mediaItemCount > 0) {
        consecutiveVideoErrors = 0
        vp.seekToNextMediaItem()
        refreshSnapshot()
      }
    }
  }

  fun nextSong() {
    runOnMain {
      val sp = getSongPlayer()
      if (sp.mediaItemCount > 0) {
        consecutiveSongErrors = 0
        sp.seekToNextMediaItem()
        refreshSnapshot()
      }
    }
  }

  fun clearWarning() {
    _snapshot.update { it.copy(warningMessage = null) }
  }

  fun release() {
    runOnMain {
      tickerJob?.cancel()
      tickerJob = null
      videoPlayerInstance?.removeListener(videoListener)
      videoPlayerInstance?.release()
      videoPlayerInstance = null
      songPlayerInstance?.removeListener(songListener)
      songPlayerInstance?.release()
      songPlayerInstance = null
    }
  }

  private fun ensureTicker() {
    if (tickerJob?.isActive == true) return
    tickerJob =
      scope.launch {
        while (isActive) {
          refreshSnapshot()
          val anyPlaying =
            videoPlayerInstance?.isPlaying == true || songPlayerInstance?.isPlaying == true
          if (!anyPlaying) break
          delay(1000L)
        }
      }
  }

  private fun refreshSnapshot() {
    val vp = videoPlayerInstance
    val sp = songPlayerInstance
    val vIndex = vp?.currentMediaItemIndex ?: 0
    val sIndex = sp?.currentMediaItemIndex ?: 0

    _snapshot.update { prev ->
      prev.copy(
        isVideosPlaying = vp?.isPlaying == true,
        isSongsPlaying = sp?.isPlaying == true,
        currentVideoIndex = vIndex,
        currentVideoTitle =
          vp?.currentMediaItem?.mediaMetadata?.title?.toString()
            ?: videoTracks.getOrNull(vIndex)?.displayName.orEmpty(),
        videoPositionMs = vp?.currentPosition?.coerceAtLeast(0L) ?: 0L,
        videoDurationMs = vp?.duration?.takeIf { it != C.TIME_UNSET } ?: 0L,
        currentSongIndex = sIndex,
        currentSongTitle =
          sp?.currentMediaItem?.mediaMetadata?.title?.toString()
            ?: songTracks.getOrNull(sIndex)?.displayName.orEmpty(),
        songPositionMs = sp?.currentPosition?.coerceAtLeast(0L) ?: 0L,
        songDurationMs = sp?.duration?.takeIf { it != C.TIME_UNSET } ?: 0L,
        shuffleVideos = vp?.shuffleModeEnabled == true,
        shuffleSongs = sp?.shuffleModeEnabled == true,
      )
    }
  }

  private val videoListener =
    object : Player.Listener {
      override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_READY) {
          consecutiveVideoErrors = 0
        }
      }

      override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) {
          consecutiveVideoErrors = 0
          ensureTicker()
        }
        refreshSnapshot()
      }

      override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        refreshSnapshot()
      }

      override fun onPlayerError(error: PlaybackException) {
        val vp = videoPlayerInstance ?: return
        consecutiveVideoErrors++
        val failedTitle =
          vp.currentMediaItem?.mediaMetadata?.title?.toString() ?: "a video item"

        if (vp.mediaItemCount <= 1 || consecutiveVideoErrors >= vp.mediaItemCount) {
          vp.stop()
          consecutiveVideoErrors = 0
          _snapshot.update {
            it.copy(warningMessage = "Stopped video loop: unable to open selected files.")
          }
        } else {
          _snapshot.update {
            it.copy(warningMessage = "Skipped unavailable video: $failedTitle")
          }
          vp.seekToNextMediaItem()
          vp.prepare()
          vp.play()
        }
        refreshSnapshot()
      }
    }

  private val songListener =
    object : Player.Listener {
      override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_READY) {
          consecutiveSongErrors = 0
        }
      }

      override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) {
          consecutiveSongErrors = 0
          ensureTicker()
        }
        refreshSnapshot()
      }

      override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        refreshSnapshot()
      }

      override fun onPlayerError(error: PlaybackException) {
        val sp = songPlayerInstance ?: return
        consecutiveSongErrors++
        val failedTitle =
          sp.currentMediaItem?.mediaMetadata?.title?.toString() ?: "an audio track"

        if (sp.mediaItemCount <= 1 || consecutiveSongErrors >= sp.mediaItemCount) {
          sp.stop()
          consecutiveSongErrors = 0
          _snapshot.update {
            it.copy(warningMessage = "Stopped songs mix: unable to open selected audio files.")
          }
        } else {
          _snapshot.update {
            it.copy(warningMessage = "Skipped unavailable song: $failedTitle")
          }
          sp.seekToNextMediaItem()
          sp.prepare()
          sp.play()
        }
        refreshSnapshot()
      }
    }

  private fun MediaTrack.toMediaItem(): MediaItem =
    MediaItem.Builder()
      .setMediaId(id)
      .setUri(Uri.parse(uriString))
      .setMediaMetadata(MediaMetadata.Builder().setTitle(displayName).build())
      .build()

  private inline fun runOnMain(crossinline block: () -> Unit) {
    if (Looper.myLooper() == Looper.getMainLooper()) {
      block()
    } else {
      mainHandler.post { block() }
    }
  }
}
