package com.example.data

import androidx.compose.runtime.Immutable

enum class StreamTarget(val label: String) {
  TIKTOK("TikTok Live"),
  WHATSAPP("WhatsApp Call"),
}

enum class VideoScaleMode(val label: String) {
  FILL_VERTICAL("Fill 9:16"),
  FIT_CENTER("Fit Full Video"),
}

enum class StreamPreset(
  val label: String,
  val width: Int,
  val height: Int,
  val fps: Int,
  val videoBitrateKbps: Int,
) {
  ECO_540P("540p • 30fps (Ultra Light)", 540, 960, 30, 1600),
  HD_720P("720p • 30fps (Balanced)", 720, 1280, 30, 2500),
  FHD_1080P("1080p • 30fps (Sharp)", 1080, 1920, 30, 4200),
}

@Immutable
data class MediaTrack(
  val id: String,
  val uriString: String,
  val displayName: String,
  val durationMs: Long = 0L,
  val sizeBytes: Long = 0L,
)

@Immutable
data class MixerState(
  val videoVolume: Float = 0f,
  val songVolume: Float = 0.85f,
  val isMicEnabled: Boolean = false,
  val micGain: Float = 1.0f,
  val micMonitorEnabled: Boolean = false,
  val micLevel: Float = 0f,
)

@Immutable
data class RtmpConfig(
  val serverUrl: String = "",
  val streamKey: String = "",
  val preset: StreamPreset = StreamPreset.HD_720P,
)

@Immutable
data class PlaybackSnapshot(
  val isVideosPlaying: Boolean = false,
  val isSongsPlaying: Boolean = false,
  val currentVideoIndex: Int = 0,
  val currentVideoTitle: String = "",
  val videoPositionMs: Long = 0L,
  val videoDurationMs: Long = 0L,
  val currentSongIndex: Int = 0,
  val currentSongTitle: String = "",
  val songPositionMs: Long = 0L,
  val songDurationMs: Long = 0L,
  val shuffleVideos: Boolean = false,
  val shuffleSongs: Boolean = false,
  val warningMessage: String? = null,
)

sealed interface BroadcastState {
  data object Idle : BroadcastState

  data object Connecting : BroadcastState

  @Immutable
  data class Live(
    val startedAtMs: Long,
    val bitrateKbps: Int,
    val fps: Int,
    val bytesSent: Long,
  ) : BroadcastState

  @Immutable data class Error(val message: String) : BroadcastState
}
