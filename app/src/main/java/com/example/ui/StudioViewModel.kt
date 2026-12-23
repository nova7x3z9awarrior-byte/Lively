package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.ExoPlayer
import com.example.LoopCastApp
import com.example.data.BroadcastState
import com.example.data.MediaTrack
import com.example.data.MixerState
import com.example.data.PlaybackSnapshot
import com.example.data.RtmpConfig
import com.example.data.StreamPreset
import com.example.data.StreamTarget
import com.example.data.VideoScaleMode
import com.example.rtmp.RtmpEndpoint
import com.example.service.RtmpBroadcastService
import com.example.service.StudioPlaybackService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class StudioUiState(
  val target: StreamTarget = StreamTarget.TIKTOK,
  val videos: List<MediaTrack> = emptyList(),
  val songs: List<MediaTrack> = emptyList(),
  val mixer: MixerState = MixerState(),
  val videoScaleMode: VideoScaleMode = VideoScaleMode.FILL_VERTICAL,
  val playback: PlaybackSnapshot = PlaybackSnapshot(),
  val rtmpConfig: RtmpConfig = RtmpConfig(),
  val broadcastState: BroadcastState = BroadcastState.Idle,
  val isFullscreen: Boolean = false,
  val isImportingMedia: Boolean = false,
  val statusNotice: String? = null,
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as LoopCastApp
  private val repo = app.preferencesRepository
  private val mediaEngine = app.loopMediaEngine
  private val micEngine = app.micAudioEngine

  private val isFullscreenFlow = MutableStateFlow(false)
  private val isImportingFlow = MutableStateFlow(false)
  private val noticeFlow = MutableStateFlow<String?>(null)
  private val micMonitorFlow = MutableStateFlow(false)

  val videoPlayer: ExoPlayer
    get() = mediaEngine.getVideoPlayer()

  private data class MicRuntime(
    val active: Boolean,
    val level: Float,
    val monitor: Boolean,
  )

  private data class UiFlags(
    val isFullscreen: Boolean,
    val isImporting: Boolean,
    val notice: String?,
  )

  private val micRuntimeFlow =
    combine(micEngine.isMicActive, micEngine.micLevel, micMonitorFlow) { active, level, monitor ->
      MicRuntime(active, level, monitor)
    }

  private val uiFlagsFlow =
    combine(isFullscreenFlow, isImportingFlow, noticeFlow) { fs, imp, note ->
      UiFlags(fs, imp, note)
    }

  val uiState: StateFlow<StudioUiState> =
    combine(
        repo.studioDataFlow,
        micRuntimeFlow,
        mediaEngine.snapshot,
        RtmpBroadcastService.broadcastState,
        uiFlagsFlow,
      ) { persisted, mic, playback, broadcast, flags ->
        StudioUiState(
          target = persisted.target,
          videos = persisted.videos,
          songs = persisted.songs,
          mixer =
            MixerState(
              videoVolume = persisted.videoVolume,
              songVolume = persisted.songVolume,
              isMicEnabled = mic.active,
              micGain = persisted.micGain,
              micMonitorEnabled = mic.monitor,
              micLevel = mic.level,
            ),
          videoScaleMode = persisted.videoScaleMode,
          playback = playback,
          rtmpConfig = persisted.rtmpConfig,
          broadcastState = broadcast,
          isFullscreen = flags.isFullscreen,
          isImportingMedia = flags.isImporting,
          statusNotice = flags.notice ?: playback.warningMessage,
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioUiState())

  init {
    viewModelScope.launch {
      repo.studioDataFlow.collect { data ->
        mediaEngine.setVideoPlaylist(data.videos)
        mediaEngine.setSongPlaylist(data.songs)
        mediaEngine.setVideoVolume(data.videoVolume)
        mediaEngine.setSongVolume(data.songVolume)
        mediaEngine.setVideoScaleMode(data.videoScaleMode)
        mediaEngine.setShuffleVideos(data.shuffleVideos)
        mediaEngine.setShuffleSongs(data.shuffleSongs)
        micEngine.micGain = data.micGain
      }
    }
  }

  fun selectTarget(target: StreamTarget) {
    viewModelScope.launch { repo.saveTarget(target) }
  }

  fun addVideos(uris: List<Uri>) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      isImportingFlow.value = true
      try {
        val newTracks = repo.resolveMediaTracks(uris, "Video")
        if (newTracks.isNotEmpty()) {
          repo.updateVideos { existing -> (existing + newTracks).distinctBy { it.uriString } }
          noticeFlow.value = "Added ${newTracks.size} video(s) to loop"
        } else {
          noticeFlow.value = "No readable videos selected."
        }
      } finally {
        isImportingFlow.value = false
      }
    }
  }

  fun addSongs(uris: List<Uri>) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      isImportingFlow.value = true
      try {
        val newTracks = repo.resolveMediaTracks(uris, "Song")
        if (newTracks.isNotEmpty()) {
          repo.updateSongs { existing -> (existing + newTracks).distinctBy { it.uriString } }
          noticeFlow.value = "Added ${newTracks.size} song(s) to music mix"
        } else {
          noticeFlow.value = "No readable audio tracks selected."
        }
      } finally {
        isImportingFlow.value = false
      }
    }
  }

  fun removeVideo(id: String) {
    viewModelScope.launch { repo.updateVideos { list -> list.filterNot { it.id == id } } }
  }

  fun removeSong(id: String) {
    viewModelScope.launch { repo.updateSongs { list -> list.filterNot { it.id == id } } }
  }

  fun moveVideo(index: Int, delta: Int) {
    viewModelScope.launch {
      repo.updateVideos { current ->
        val list = current.toMutableList()
        val targetIdx = index + delta
        if (index in list.indices && targetIdx in list.indices) {
          val item = list.removeAt(index)
          list.add(targetIdx, item)
        }
        list
      }
    }
  }

  fun moveSong(index: Int, delta: Int) {
    viewModelScope.launch {
      repo.updateSongs { current ->
        val list = current.toMutableList()
        val targetIdx = index + delta
        if (index in list.indices && targetIdx in list.indices) {
          val item = list.removeAt(index)
          list.add(targetIdx, item)
        }
        list
      }
    }
  }

  fun jumpToVideo(index: Int) {
    StudioPlaybackService.ensureStarted(app)
    mediaEngine.jumpToVideo(index)
  }

  fun jumpToSong(index: Int) {
    StudioPlaybackService.ensureStarted(app)
    mediaEngine.jumpToSong(index)
  }

  fun playAll() {
    if (uiState.value.videos.isEmpty() && uiState.value.songs.isEmpty()) {
      noticeFlow.value = "Add at least one video or song first."
      return
    }
    StudioPlaybackService.ensureStarted(app)
    mediaEngine.playAll()
  }

  fun pauseAll() {
    mediaEngine.pauseAll()
  }

  fun toggleVideosPlayPause() {
    if (uiState.value.videos.isEmpty()) {
      noticeFlow.value = "Add videos to start the video loop."
      return
    }
    StudioPlaybackService.ensureStarted(app)
    mediaEngine.toggleVideosPlayPause()
  }

  fun toggleSongsPlayPause() {
    if (uiState.value.songs.isEmpty()) {
      noticeFlow.value = "Add songs to play background music."
      return
    }
    StudioPlaybackService.ensureStarted(app)
    mediaEngine.toggleSongsPlayPause()
  }

  fun nextVideo() = mediaEngine.nextVideo()

  fun nextSong() = mediaEngine.nextSong()

  fun toggleVideoShuffle() {
    viewModelScope.launch { repo.saveShuffleVideos(!uiState.value.playback.shuffleVideos) }
  }

  fun toggleSongShuffle() {
    viewModelScope.launch { repo.saveShuffleSongs(!uiState.value.playback.shuffleSongs) }
  }

  fun toggleVideoScaleMode() {
    val next =
      if (uiState.value.videoScaleMode == VideoScaleMode.FILL_VERTICAL) {
        VideoScaleMode.FIT_CENTER
      } else {
        VideoScaleMode.FILL_VERTICAL
      }
    viewModelScope.launch { repo.saveScaleMode(next) }
  }

  fun setVideoVolume(volume: Float) {
    mediaEngine.setVideoVolume(volume)
    viewModelScope.launch { repo.saveVideoVolume(volume) }
  }

  fun setSongVolume(volume: Float) {
    mediaEngine.setSongVolume(volume)
    viewModelScope.launch { repo.saveSongVolume(volume) }
  }

  fun setMicEnabled(enable: Boolean, hasPermission: Boolean) {
    if (!enable) {
      micEngine.stop()
      return
    }
    if (!hasPermission) {
      noticeFlow.value = "Microphone permission is required to enable External Audio."
      return
    }
    val started = micEngine.start()
    if (!started) {
      noticeFlow.value = "Could not initialize microphone audio input."
    }
  }

  fun setMicGain(gain: Float) {
    micEngine.micGain = gain.coerceIn(0f, 1.5f)
    viewModelScope.launch { repo.saveMicGain(gain) }
  }

  fun toggleMicMonitor() {
    val next = !micMonitorFlow.value
    micMonitorFlow.value = next
    micEngine.monitorEnabled = next
  }

  fun updateRtmpServerUrl(url: String) {
    viewModelScope.launch { repo.updateRtmpUrl(url) }
  }

  fun updateRtmpStreamKey(key: String) {
    viewModelScope.launch { repo.updateRtmpStreamKey(key) }
  }

  fun selectStreamPreset(preset: StreamPreset) {
    viewModelScope.launch { repo.updateRtmpPreset(preset) }
  }

  fun validateRtmpBeforeCapture(): Boolean {
    val config = uiState.value.rtmpConfig
    val result = RtmpEndpoint.parse(config.serverUrl, config.streamKey)
    if (result.isFailure) {
      noticeFlow.value = result.exceptionOrNull()?.message ?: "Enter RTMP Server URL and Stream Key"
      return false
    }
    return true
  }

  fun startRtmpBroadcast(resultCode: Int, data: Intent) {
    val config = uiState.value.rtmpConfig
    StudioPlaybackService.ensureStarted(app)
    mediaEngine.playAll()
    RtmpBroadcastService.start(app, resultCode, data, config)
  }

  fun stopRtmpBroadcast() {
    RtmpBroadcastService.stop(app)
  }

  fun enterFullscreen() {
    if (uiState.value.videos.isNotEmpty()) {
      StudioPlaybackService.ensureStarted(app)
      mediaEngine.playAll()
    }
    isFullscreenFlow.value = true
  }

  fun exitFullscreen() {
    isFullscreenFlow.value = false
  }

  fun dismissNotice() {
    noticeFlow.value = null
    mediaEngine.clearWarning()
  }
}
