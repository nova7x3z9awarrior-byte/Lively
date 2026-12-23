package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.ExoPlayer
import com.example.R
import com.example.data.BroadcastState
import com.example.data.StreamPreset
import com.example.data.StreamTarget
import com.example.data.VideoScaleMode
import com.example.ui.StudioUiState
import com.example.ui.components.VideoLoopPreview
import com.example.ui.theme.LiveCrimsonSoft
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioErrorSurface
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceActive
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioSurfaceBorderStrong
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioTextMuted
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.TikTokCoral
import com.example.ui.theme.TikTokCyan
import com.example.ui.theme.TikTokCyanSoft
import com.example.ui.theme.WhatsAppEmerald
import com.example.ui.theme.WhatsAppEmeraldSoft
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun StudioDeckScreen(
  state: StudioUiState,
  videoPlayer: ExoPlayer,
  onSelectTarget: (StreamTarget) -> Unit,
  onPlayPauseAll: () -> Unit,
  onNextVideo: () -> Unit,
  onNextSong: () -> Unit,
  onToggleScaleMode: () -> Unit,
  onEnterFullscreen: () -> Unit,
  onEnterPip: () -> Unit,
  onUpdateRtmpUrl: (String) -> Unit,
  onUpdateRtmpKey: (String) -> Unit,
  onSelectPreset: (StreamPreset) -> Unit,
  onStartRtmp: () -> Unit,
  onStopRtmp: () -> Unit,
  onOpenPlaylists: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(modifier = modifier.fillMaxSize().background(StudioBackground)) {
    val isWide = maxWidth >= 760.dp

    Column(
      modifier =
        Modifier.fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      TargetModeSwitcher(
        selected = state.target,
        onSelect = onSelectTarget,
      )

      if (isWide) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(16.dp),
          verticalAlignment = Alignment.Top,
        ) {
          PreviewStageCard(
            state = state,
            videoPlayer = videoPlayer,
            onPlayPauseAll = onPlayPauseAll,
            onNextVideo = onNextVideo,
            onNextSong = onNextSong,
            onToggleScaleMode = onToggleScaleMode,
            onEnterFullscreen = onEnterFullscreen,
            onEnterPip = onEnterPip,
            onOpenPlaylists = onOpenPlaylists,
            modifier = Modifier.weight(0.95f),
          )
          TargetActionColumn(
            state = state,
            onEnterFullscreen = onEnterFullscreen,
            onEnterPip = onEnterPip,
            onUpdateRtmpUrl = onUpdateRtmpUrl,
            onUpdateRtmpKey = onUpdateRtmpKey,
            onSelectPreset = onSelectPreset,
            onStartRtmp = onStartRtmp,
            onStopRtmp = onStopRtmp,
            modifier = Modifier.weight(1.05f),
          )
        }
      } else {
        PreviewStageCard(
          state = state,
          videoPlayer = videoPlayer,
          onPlayPauseAll = onPlayPauseAll,
          onNextVideo = onNextVideo,
          onNextSong = onNextSong,
          onToggleScaleMode = onToggleScaleMode,
          onEnterFullscreen = onEnterFullscreen,
          onEnterPip = onEnterPip,
          onOpenPlaylists = onOpenPlaylists,
          modifier = Modifier.fillMaxWidth(),
        )
        TargetActionColumn(
          state = state,
          onEnterFullscreen = onEnterFullscreen,
          onEnterPip = onEnterPip,
          onUpdateRtmpUrl = onUpdateRtmpUrl,
          onUpdateRtmpKey = onUpdateRtmpKey,
          onSelectPreset = onSelectPreset,
          onStartRtmp = onStartRtmp,
          onStopRtmp = onStopRtmp,
          modifier = Modifier.fillMaxWidth(),
        )
      }

      Spacer(Modifier.height(10.dp))
    }
  }
}

@Composable
private fun TargetModeSwitcher(
  selected: StreamTarget,
  onSelect: (StreamTarget) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = StudioSurface,
    border = BorderStroke(1.dp, StudioSurfaceBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(4.dp).fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      StreamTarget.entries.forEach { target ->
        val isSelected = selected == target
        val isTikTok = target == StreamTarget.TIKTOK
        val accent = if (isTikTok) TikTokCyan else WhatsAppEmerald
        val accentSoft = if (isTikTok) TikTokCyanSoft else WhatsAppEmeraldSoft

        Surface(
          onClick = { onSelect(target) },
          shape = RoundedCornerShape(10.dp),
          color = if (isSelected) accentSoft else Color.Transparent,
          border = if (isSelected) BorderStroke(1.dp, accent.copy(alpha = 0.5f)) else null,
          modifier =
            Modifier.weight(1f)
              .height(48.dp)
              .testTag(if (isTikTok) "target_tiktok_tab" else "target_whatsapp_tab"),
        ) {
          Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              painter =
                painterResource(
                  if (isTikTok) R.drawable.ic_platform_tiktok
                  else R.drawable.ic_platform_whatsapp
                ),
              contentDescription = null,
              tint = if (isSelected) accent else StudioTextMuted,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = target.label,
              style = MaterialTheme.typography.titleMedium,
              color = if (isSelected) StudioTextPrimary else StudioTextSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PreviewStageCard(
  state: StudioUiState,
  videoPlayer: ExoPlayer,
  onPlayPauseAll: () -> Unit,
  onNextVideo: () -> Unit,
  onNextSong: () -> Unit,
  onToggleScaleMode: () -> Unit,
  onEnterFullscreen: () -> Unit,
  onEnterPip: () -> Unit,
  onOpenPlaylists: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isTikTok = state.target == StreamTarget.TIKTOK
  val accent = if (isTikTok) TikTokCyan else WhatsAppEmerald
  val accentSoft = if (isTikTok) TikTokCyanSoft else WhatsAppEmeraldSoft
  val isAnyPlaying = state.playback.isVideosPlaying || state.playback.isSongsPlaying

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(20.dp),
    color = StudioSurface,
    border = BorderStroke(1.dp, StudioSurfaceBorder),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Compact non-overlapping stage header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "9:16 MONITOR",
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1,
          )
          Spacer(Modifier.height(2.dp))
          Text(
            text =
              if (state.videos.isEmpty()) "Camera disabled"
              else "Clip ${state.playback.currentVideoIndex + 1} of ${state.videos.size}",
            style = MaterialTheme.typography.titleMedium,
            color = StudioTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Spacer(Modifier.width(10.dp))

        Surface(
          shape = RoundedCornerShape(8.dp),
          color = if (isAnyPlaying) accentSoft else StudioSurfaceElevated,
          border =
            BorderStroke(1.dp, if (isAnyPlaying) accent else StudioSurfaceBorder),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier.size(6.dp)
                  .background(if (isAnyPlaying) accent else StudioTextMuted, CircleShape),
            )
            Spacer(Modifier.width(5.dp))
            Text(
              text = if (isAnyPlaying) "LOOPING" else "READY",
              style = MaterialTheme.typography.labelSmall,
              color = if (isAnyPlaying) accent else StudioTextSecondary,
              maxLines = 1,
            )
          }
        }
      }

      // Centered clean 9:16 monitor frame with solid footer bar below (no overlays)
      Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = Color(0xFF050608),
          border = BorderStroke(1.dp, StudioSurfaceBorderStrong),
          modifier = Modifier.widthIn(max = 220.dp).fillMaxWidth(0.64f),
        ) {
          Column {
            Box(
              modifier = Modifier.fillMaxWidth().aspectRatio(9f / 16f),
            ) {
              VideoLoopPreview(
                exoPlayer = videoPlayer,
                hasVideos = state.videos.isNotEmpty(),
                scaleMode = state.videoScaleMode,
                accent = accent,
                modifier = Modifier.fillMaxSize(),
              )
            }

            HorizontalDivider(thickness = 1.dp, color = StudioSurfaceBorder)

            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .background(StudioSurfaceElevated)
                  .padding(horizontal = 10.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Rounded.MusicNote,
                  contentDescription = null,
                  tint = WhatsAppEmerald,
                  modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                  text =
                    if (state.songs.isEmpty()) "No song"
                    else state.playback.currentSongTitle.ifBlank { "${state.songs.size} tracks" },
                  style = MaterialTheme.typography.labelSmall,
                  color = StudioTextPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Spacer(Modifier.width(8.dp))
              Text(
                text = state.videoScaleMode.label,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
              )
            }
          }
        }
      }

      // Row 1: Spacious primary play/pause/add button
      Button(
        onClick =
          if (state.videos.isEmpty() && state.songs.isEmpty()) onOpenPlaylists else onPlayPauseAll,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = if (isAnyPlaying) TikTokCoral else accent,
            contentColor = if (isAnyPlaying) StudioTextPrimary else StudioBackground,
          ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("play_pause_loop_button"),
      ) {
        Icon(
          imageVector =
            when {
              state.videos.isEmpty() && state.songs.isEmpty() -> Icons.Rounded.Add
              isAnyPlaying -> Icons.Rounded.Pause
              else -> Icons.Rounded.PlayArrow
            },
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text =
            when {
              state.videos.isEmpty() && state.songs.isEmpty() -> "Add Videos & Songs"
              isAnyPlaying -> stringResource(R.string.action_pause_all)
              else -> stringResource(R.string.action_play_all)
            },
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      // Row 2: 3 equal-width sleek quick control tiles (zero squeezing)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        QuickTileButton(
          icon = Icons.Rounded.SkipNext,
          label = "Clip",
          iconTint = StudioTextPrimary,
          onClick = onNextVideo,
          modifier = Modifier.weight(1f).testTag("next_video_button"),
        )
        QuickTileButton(
          icon = Icons.Rounded.MusicNote,
          label = "Song",
          iconTint = WhatsAppEmerald,
          onClick = onNextSong,
          modifier = Modifier.weight(1f).testTag("next_song_button"),
        )
        QuickTileButton(
          icon =
            if (state.videoScaleMode == VideoScaleMode.FILL_VERTICAL) Icons.Rounded.CropFree
            else Icons.Rounded.FitScreen,
          label = if (state.videoScaleMode == VideoScaleMode.FILL_VERTICAL) "Fill" else "Fit",
          iconTint = accent,
          onClick = onToggleScaleMode,
          modifier = Modifier.weight(1f).testTag("toggle_scale_button"),
        )
      }

      // Row 3: Equal-width Fullscreen & Mini PiP launch buttons
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onEnterFullscreen,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, StudioSurfaceBorderStrong),
          modifier = Modifier.weight(1f).height(48.dp).testTag("fullscreen_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.OpenInFull,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(7.dp))
          Text(
            text = "Fullscreen",
            style = MaterialTheme.typography.labelLarge,
            color = StudioTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        OutlinedButton(
          onClick = onEnterPip,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, StudioSurfaceBorderStrong),
          modifier = Modifier.weight(1f).height(48.dp).testTag("pip_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.PictureInPictureAlt,
            contentDescription = null,
            tint = StudioTextSecondary,
            modifier = Modifier.size(17.dp),
          )
          Spacer(Modifier.width(7.dp))
          Text(
            text = "Mini PiP",
            style = MaterialTheme.typography.labelLarge,
            color = StudioTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun QuickTileButton(
  icon: ImageVector,
  label: String,
  iconTint: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = StudioSurfaceElevated,
    border = BorderStroke(1.dp, StudioSurfaceBorder),
    modifier = modifier.height(56.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = iconTint,
        modifier = Modifier.size(20.dp),
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = StudioTextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun TargetActionColumn(
  state: StudioUiState,
  onEnterFullscreen: () -> Unit,
  onEnterPip: () -> Unit,
  onUpdateRtmpUrl: (String) -> Unit,
  onUpdateRtmpKey: (String) -> Unit,
  onSelectPreset: (StreamPreset) -> Unit,
  onStartRtmp: () -> Unit,
  onStopRtmp: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
    if (state.target == StreamTarget.TIKTOK) {
      TikTokDirectRtmpCard(
        state = state,
        onUpdateRtmpUrl = onUpdateRtmpUrl,
        onUpdateRtmpKey = onUpdateRtmpKey,
        onSelectPreset = onSelectPreset,
        onStartRtmp = onStartRtmp,
        onStopRtmp = onStopRtmp,
      )
      TikTokScreenShareCard(onEnterFullscreen = onEnterFullscreen)
    } else {
      WhatsAppCallGuideCard(
        onEnterFullscreen = onEnterFullscreen,
        onEnterPip = onEnterPip,
      )
    }
  }
}

@Composable
private fun TikTokDirectRtmpCard(
  state: StudioUiState,
  onUpdateRtmpUrl: (String) -> Unit,
  onUpdateRtmpKey: (String) -> Unit,
  onSelectPreset: (StreamPreset) -> Unit,
  onStartRtmp: () -> Unit,
  onStopRtmp: () -> Unit,
) {
  var showKey by remember { mutableStateOf(false) }
  val isLive = state.broadcastState is BroadcastState.Live
  val isConnecting = state.broadcastState is BroadcastState.Connecting

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = StudioSurface,
    border = BorderStroke(1.dp, if (isLive) TikTokCoral else StudioSurfaceBorder),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.tiktok_rtmp_title),
            style = MaterialTheme.typography.titleMedium,
            color = StudioTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(Modifier.height(2.dp))
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.Lock,
              contentDescription = null,
              tint = TikTokCyan,
              modifier = Modifier.size(12.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
              text = "Encrypted key • H.264 + AAC",
              style = MaterialTheme.typography.bodyMedium,
              color = StudioTextSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        if (isLive) {
          Spacer(Modifier.width(8.dp))
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = LiveCrimsonSoft,
            border = BorderStroke(1.dp, TikTokCoral),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(modifier = Modifier.size(6.dp).background(TikTokCoral, CircleShape))
              Spacer(Modifier.width(5.dp))
              Text(
                text = "ON AIR",
                style = MaterialTheme.typography.labelSmall,
                color = TikTokCoral,
              )
            }
          }
        }
      }

      AnimatedVisibility(visible = state.broadcastState is BroadcastState.Live) {
        val live = state.broadcastState as? BroadcastState.Live
        if (live != null) {
          LiveStatsStrip(live = live)
        }
      }

      if (state.broadcastState is BroadcastState.Error) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = StudioErrorSurface,
          border = BorderStroke(1.dp, StudioError),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = state.broadcastState.message,
            style = MaterialTheme.typography.bodyMedium,
            color = StudioTextPrimary,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      val fieldColors =
        OutlinedTextFieldDefaults.colors(
          focusedBorderColor = TikTokCyan,
          unfocusedBorderColor = StudioSurfaceBorder,
          focusedContainerColor = StudioSurfaceElevated,
          unfocusedContainerColor = StudioSurfaceElevated,
          focusedTextColor = StudioTextPrimary,
          unfocusedTextColor = StudioTextPrimary,
          focusedLabelColor = TikTokCyan,
          unfocusedLabelColor = StudioTextSecondary,
          cursorColor = TikTokCyan,
        )

      OutlinedTextField(
        value = state.rtmpConfig.serverUrl,
        onValueChange = onUpdateRtmpUrl,
        enabled = !isLive && !isConnecting,
        label = { Text("Server URL", maxLines = 1) },
        placeholder = { Text("rtmps://push.tiktokv.com/live", color = StudioTextMuted) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = fieldColors,
        modifier = Modifier.fillMaxWidth().testTag("rtmp_url_input"),
      )

      OutlinedTextField(
        value = state.rtmpConfig.streamKey,
        onValueChange = onUpdateRtmpKey,
        enabled = !isLive && !isConnecting,
        label = { Text("Stream Key", maxLines = 1) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = fieldColors,
        visualTransformation =
          if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
          IconButton(onClick = { showKey = !showKey }) {
            Icon(
              imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
              contentDescription = if (showKey) "Hide Stream Key" else "Show Stream Key",
              tint = StudioTextSecondary,
            )
          }
        },
        modifier = Modifier.fillMaxWidth().testTag("rtmp_key_input"),
      )

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "OUTPUT QUALITY",
          style = MaterialTheme.typography.labelSmall,
          color = StudioTextMuted,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          StreamPreset.entries.forEach { preset ->
            val selected = state.rtmpConfig.preset == preset
            Surface(
              onClick = { if (!isLive && !isConnecting) onSelectPreset(preset) },
              shape = RoundedCornerShape(10.dp),
              color = if (selected) TikTokCyanSoft else StudioSurfaceElevated,
              border =
                BorderStroke(
                  1.dp,
                  if (selected) TikTokCyan else StudioSurfaceBorder,
                ),
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                  text =
                    when (preset) {
                      StreamPreset.ECO_540P -> "540p"
                      StreamPreset.HD_720P -> "720p HD"
                      StreamPreset.FHD_1080P -> "1080p"
                    },
                  style = MaterialTheme.typography.labelMedium,
                  color = if (selected) TikTokCyan else StudioTextSecondary,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }

      Button(
        onClick = if (isLive || isConnecting) onStopRtmp else onStartRtmp,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = if (isLive || isConnecting) TikTokCoral else TikTokCyan,
            contentColor = if (isLive || isConnecting) StudioTextPrimary else StudioBackground,
          ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("go_live_rtmp_button"),
      ) {
        Icon(
          imageVector =
            if (isLive || isConnecting) Icons.Rounded.Stop else Icons.Rounded.RadioButtonChecked,
          contentDescription = null,
          modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text =
            when {
              isConnecting -> "Connecting… Tap to cancel"
              isLive -> stringResource(R.string.action_stop_live)
              else -> stringResource(R.string.action_go_live)
            },
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun TikTokScreenShareCard(onEnterFullscreen: () -> Unit) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = StudioSurface,
    border = BorderStroke(1.dp, StudioSurfaceBorder),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier =
            Modifier.size(40.dp).background(TikTokCyanSoft, RoundedCornerShape(12.dp)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ScreenShare,
            contentDescription = null,
            tint = TikTokCyan,
            modifier = Modifier.size(20.dp),
          )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.tiktok_screen_title),
            style = MaterialTheme.typography.titleMedium,
            color = StudioTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "Works without a Stream Key",
            style = MaterialTheme.typography.bodyMedium,
            color = StudioTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Text(
        text =
          "In TikTok LIVE, select Mobile Gaming (Screen Share), then switch back here and launch Clean Fullscreen.",
        style = MaterialTheme.typography.bodyMedium,
        color = StudioTextSecondary,
      )

      OutlinedButton(
        onClick = onEnterFullscreen,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, StudioSurfaceBorderStrong),
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.OpenInFull,
          contentDescription = null,
          tint = TikTokCyan,
          modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = "Launch Clean Fullscreen",
          style = MaterialTheme.typography.labelLarge,
          color = StudioTextPrimary,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun WhatsAppCallGuideCard(
  onEnterFullscreen: () -> Unit,
  onEnterPip: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = StudioSurface,
    border = BorderStroke(1.dp, StudioSurfaceBorder),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier =
            Modifier.size(42.dp).background(WhatsAppEmeraldSoft, RoundedCornerShape(12.dp)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_platform_whatsapp),
            contentDescription = null,
            tint = WhatsAppEmerald,
            modifier = Modifier.size(22.dp),
          )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.whatsapp_guide_title),
            style = MaterialTheme.typography.titleMedium,
            color = StudioTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "Background-safe Screen Share",
            style = MaterialTheme.typography.bodyMedium,
            color = WhatsAppEmerald,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Text(
        text = stringResource(R.string.whatsapp_guide_body),
        style = MaterialTheme.typography.bodyMedium,
        color = StudioTextSecondary,
      )

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = StudioSurfaceElevated,
        border = BorderStroke(1.dp, StudioSurfaceBorder),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          StepRow("01", "Load 4–8+ videos & songs in Playlists (Mic stays OFF).")
          HorizontalDivider(thickness = 1.dp, color = StudioSurfaceBorder)
          StepRow("02", "Start your WhatsApp Video Call and tap Share Screen.")
          HorizontalDivider(thickness = 1.dp, color = StudioSurfaceBorder)
          StepRow("03", "Return to LoopCast and launch Clean Fullscreen.")
        }
      }

      Button(
        onClick = onEnterFullscreen,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = WhatsAppEmerald,
            contentColor = StudioBackground,
          ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("whatsapp_fullscreen_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.OpenInFull,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = "Start Fullscreen Loop",
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
        )
      }

      OutlinedButton(
        onClick = onEnterPip,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, StudioSurfaceBorderStrong),
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.PictureInPictureAlt,
          contentDescription = null,
          tint = StudioTextSecondary,
          modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = "Floating Mini Preview (PiP)",
          style = MaterialTheme.typography.labelLarge,
          color = StudioTextPrimary,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun StepRow(number: String, text: String) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(
      modifier =
        Modifier.size(28.dp).background(WhatsAppEmeraldSoft, RoundedCornerShape(8.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = number,
        style = MaterialTheme.typography.labelSmall,
        color = WhatsAppEmerald,
      )
    }
    Spacer(Modifier.width(12.dp))
    Text(
      text = text,
      style = MaterialTheme.typography.bodyMedium,
      color = StudioTextPrimary,
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun LiveStatsStrip(live: BroadcastState.Live) {
  var elapsedSec by remember(live.startedAtMs) {
    mutableLongStateOf(((System.currentTimeMillis() - live.startedAtMs) / 1000L).coerceAtLeast(0L))
  }
  LaunchedEffect(live.startedAtMs) {
    while (true) {
      elapsedSec = ((System.currentTimeMillis() - live.startedAtMs) / 1000L).coerceAtLeast(0L)
      delay(1000L)
    }
  }

  val mins = elapsedSec / 60
  val secs = elapsedSec % 60
  val sentMb = live.bytesSent / (1024f * 1024f)

  Surface(
    shape = RoundedCornerShape(12.dp),
    color = StudioSurfaceElevated,
    border = BorderStroke(1.dp, StudioSurfaceBorderStrong),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      StatColumn(
        label = "TIME",
        value = String.format(Locale.US, "%02d:%02d", mins, secs),
        valueColor = TikTokCoral,
        modifier = Modifier.weight(1f),
      )
      Box(modifier = Modifier.width(1.dp).height(28.dp).background(StudioSurfaceBorder))
      StatColumn(
        label = "BITRATE",
        value = "${live.bitrateKbps}k · ${live.fps}f",
        valueColor = StudioTextPrimary,
        modifier = Modifier.weight(1f),
      )
      Box(modifier = Modifier.width(1.dp).height(28.dp).background(StudioSurfaceBorder))
      StatColumn(
        label = "SENT",
        value = String.format(Locale.US, "%.1f MB", sentMb),
        valueColor = TikTokCyan,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun StatColumn(
  label: String,
  value: String,
  valueColor: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.padding(horizontal = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = StudioTextMuted,
      maxLines = 1,
    )
    Spacer(Modifier.height(2.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium,
      color = valueColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
