package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.StreamTarget
import com.example.ui.StudioUiState
import com.example.ui.components.VideoLoopPreview
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceBorderStrong
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.TikTokCyan
import com.example.ui.theme.WhatsAppEmerald
import kotlinx.coroutines.delay

@Composable
fun FullscreenStreamScreen(
  state: StudioUiState,
  videoPlayer: ExoPlayer,
  onPlayPauseAll: () -> Unit,
  onNextVideo: () -> Unit,
  onNextSong: () -> Unit,
  onToggleMic: (Boolean) -> Unit,
  onExitFullscreen: () -> Unit,
) {
  BackHandler { onExitFullscreen() }

  val view = LocalView.current
  var showControls by remember { mutableStateOf(true) }
  val accent = if (state.target == StreamTarget.TIKTOK) TikTokCyan else WhatsAppEmerald

  DisposableEffect(view) {
    view.keepScreenOn = true
    val window = (view.context as? Activity)?.window
    val controller = window?.let { WindowCompat.getInsetsController(it, view) }
    controller?.apply {
      systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      hide(WindowInsetsCompat.Type.systemBars())
    }
    onDispose {
      view.keepScreenOn = false
      controller?.show(WindowInsetsCompat.Type.systemBars())
    }
  }

  LaunchedEffect(showControls) {
    if (showControls) {
      delay(3_500L)
      showControls = false
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Color(0xFF050608))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
        ) {
          showControls = !showControls
        },
  ) {
    VideoLoopPreview(
      exoPlayer = videoPlayer,
      hasVideos = state.videos.isNotEmpty(),
      scaleMode = state.videoScaleMode,
      accent = accent,
      modifier = Modifier.fillMaxSize(),
    )

    // Minimal top bar: clip status on left + single Exit button on right (no duplicate controls)
    AnimatedVisibility(
      visible = showControls,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().fillMaxWidth().padding(16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = StudioSurface,
          border = BorderStroke(1.dp, StudioSurfaceBorderStrong),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(modifier = Modifier.size(7.dp).background(accent, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(
              text =
                if (state.videos.isEmpty()) "No videos"
                else "Clip ${state.playback.currentVideoIndex + 1}/${state.videos.size}",
              style = MaterialTheme.typography.labelMedium,
              color = StudioTextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = StudioSurface,
          border = BorderStroke(1.dp, StudioSurfaceBorderStrong),
        ) {
          IconButton(
            onClick = onExitFullscreen,
            modifier = Modifier.testTag("exit_fullscreen_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.CloseFullscreen,
              contentDescription = "Exit Fullscreen",
              tint = StudioTextPrimary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }

    // Focused solid bottom dock
    AnimatedVisibility(
      visible = showControls,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier =
        Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioSurfaceBorderStrong),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val isAnyPlaying = state.playback.isVideosPlaying || state.playback.isSongsPlaying
          IconButton(onClick = onPlayPauseAll) {
            Icon(
              imageVector = if (isAnyPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = "Play or Pause",
              tint = accent,
              modifier = Modifier.size(24.dp),
            )
          }
          IconButton(onClick = onNextVideo) {
            Icon(
              imageVector = Icons.Rounded.SkipNext,
              contentDescription = "Next Video",
              tint = StudioTextPrimary,
              modifier = Modifier.size(22.dp),
            )
          }
          IconButton(onClick = onNextSong) {
            Icon(
              imageVector = Icons.Rounded.MusicNote,
              contentDescription = "Next Song",
              tint = WhatsAppEmerald,
              modifier = Modifier.size(22.dp),
            )
          }
          IconButton(onClick = { onToggleMic(!state.mixer.isMicEnabled) }) {
            Icon(
              imageVector =
                if (state.mixer.isMicEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
              contentDescription = "Toggle Mic",
              tint = if (state.mixer.isMicEnabled) StudioAmber else StudioTextSecondary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }
  }
}
