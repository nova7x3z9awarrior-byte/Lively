package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.StudioUiState
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioAmberSoft
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioTextMuted
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.TikTokCyan
import com.example.ui.theme.TikTokCyanSoft
import com.example.ui.theme.WhatsAppEmerald
import com.example.ui.theme.WhatsAppEmeraldSoft
import kotlin.math.roundToInt

@Composable
fun AudioMixScreen(
  state: StudioUiState,
  onVideoVolumeChange: (Float) -> Unit,
  onSongVolumeChange: (Float) -> Unit,
  onToggleMic: (Boolean) -> Unit,
  onMicGainChange: (Float) -> Unit,
  onToggleMicMonitor: () -> Unit,
  onToggleVideosPlayPause: () -> Unit,
  onToggleSongsPlayPause: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier.fillMaxSize()
        .background(StudioBackground)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Clean 3-column live channel summary strip
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = StudioSurface,
      border = BorderStroke(1.dp, StudioSurfaceBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        MixSummaryItem(
          label = "VIDEOS",
          value = "${(state.mixer.videoVolume * 100).roundToInt()}%",
          active = state.playback.isVideosPlaying && state.mixer.videoVolume > 0.01f,
          accent = TikTokCyan,
          modifier = Modifier.weight(1f),
        )
        Box(modifier = Modifier.width(1.dp).height(26.dp).background(StudioSurfaceBorder))
        MixSummaryItem(
          label = "SONGS",
          value = "${(state.mixer.songVolume * 100).roundToInt()}%",
          active = state.playback.isSongsPlaying && state.mixer.songVolume > 0.01f,
          accent = WhatsAppEmerald,
          modifier = Modifier.weight(1f),
        )
        Box(modifier = Modifier.width(1.dp).height(26.dp).background(StudioSurfaceBorder))
        MixSummaryItem(
          label = "MIC",
          value = if (state.mixer.isMicEnabled) "ON" else "OFF",
          active = state.mixer.isMicEnabled,
          accent = StudioAmber,
          modifier = Modifier.weight(1f),
        )
      }
    }

    // Channel 1: Video Original Audio
    MixerFaderCard(
      icon = Icons.Rounded.VideocamOff,
      title = stringResource(R.string.label_video_audio),
      subtitle = "Muted by default so songs stay clear",
      isPlaying = state.playback.isVideosPlaying,
      volume = state.mixer.videoVolume,
      accent = TikTokCyan,
      accentSoft = TikTokCyanSoft,
      onTogglePlay = onToggleVideosPlayPause,
      onVolumeChange = onVideoVolumeChange,
    )

    // Channel 2: Background Songs Mix
    MixerFaderCard(
      icon = Icons.Rounded.MusicNote,
      title = stringResource(R.string.label_songs_audio),
      subtitle = "Independent loop over your videos",
      isPlaying = state.playback.isSongsPlaying,
      volume = state.mixer.songVolume,
      accent = WhatsAppEmerald,
      accentSoft = WhatsAppEmeraldSoft,
      onTogglePlay = onToggleSongsPlayPause,
      onVolumeChange = onSongVolumeChange,
    )

    // Channel 3: External Microphone (OFF by default)
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = StudioSurface,
      border =
        BorderStroke(
          1.dp,
          if (state.mixer.isMicEnabled) StudioAmber.copy(alpha = 0.65f) else StudioSurfaceBorder,
        ),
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
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier.size(42.dp)
                  .background(
                    if (state.mixer.isMicEnabled) StudioAmberSoft else StudioSurfaceElevated,
                    RoundedCornerShape(12.dp),
                  ),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector =
                  if (state.mixer.isMicEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                contentDescription = null,
                tint = if (state.mixer.isMicEnabled) StudioAmber else StudioTextSecondary,
                modifier = Modifier.size(20.dp),
              )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.label_external_mic),
                style = MaterialTheme.typography.titleMedium,
                color = StudioTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(Modifier.height(2.dp))
              Text(
                text =
                  if (state.mixer.isMicEnabled) "Active in stream mix"
                  else "Off by default",
                style = MaterialTheme.typography.bodyMedium,
                color = if (state.mixer.isMicEnabled) StudioAmber else StudioTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          Spacer(Modifier.width(8.dp))

          Switch(
            checked = state.mixer.isMicEnabled,
            onCheckedChange = onToggleMic,
            colors =
              SwitchDefaults.colors(
                checkedThumbColor = StudioBackground,
                checkedTrackColor = StudioAmber,
                uncheckedThumbColor = StudioTextSecondary,
                uncheckedTrackColor = StudioSurfaceElevated,
                uncheckedBorderColor = StudioSurfaceBorder,
              ),
            modifier = Modifier.testTag("external_mic_switch"),
          )
        }

        if (state.mixer.isMicEnabled) {
          HorizontalDivider(thickness = 1.dp, color = StudioSurfaceBorder)

          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "INPUT LEVEL",
                style = MaterialTheme.typography.labelSmall,
                color = StudioTextMuted,
              )
              Text(
                text = "${(state.mixer.micLevel * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = StudioAmber,
              )
            }
            LinearProgressIndicator(
              progress = { state.mixer.micLevel },
              color = StudioAmber,
              trackColor = StudioSurfaceElevated,
              modifier = Modifier.fillMaxWidth().height(6.dp),
            )
          }

          Column {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Mic Gain",
                style = MaterialTheme.typography.bodyMedium,
                color = StudioTextPrimary,
              )
              Text(
                text = "${(state.mixer.micGain * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = StudioAmber,
              )
            }
            Slider(
              value = state.mixer.micGain,
              onValueChange = onMicGainChange,
              valueRange = 0f..1.5f,
              colors =
                SliderDefaults.colors(
                  thumbColor = StudioAmber,
                  activeTrackColor = StudioAmber,
                  inactiveTrackColor = StudioSurfaceElevated,
                ),
            )
          }

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = StudioSurfaceElevated,
            border = BorderStroke(1.dp, StudioSurfaceBorder),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Rounded.Headphones,
                  contentDescription = null,
                  tint = StudioTextSecondary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = stringResource(R.string.label_mic_monitor),
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "Headphones recommended",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioTextMuted,
                    maxLines = 1,
                  )
                }
              }
              Spacer(Modifier.width(8.dp))
              Switch(
                checked = state.mixer.micMonitorEnabled,
                onCheckedChange = { onToggleMicMonitor() },
                colors =
                  SwitchDefaults.colors(
                    checkedThumbColor = StudioBackground,
                    checkedTrackColor = StudioAmber,
                    uncheckedThumbColor = StudioTextSecondary,
                    uncheckedTrackColor = StudioSurface,
                    uncheckedBorderColor = StudioSurfaceBorder,
                  ),
              )
            }
          }
        }
      }
    }

    Spacer(Modifier.height(10.dp))
  }
}

@Composable
private fun MixSummaryItem(
  label: String,
  value: String,
  active: Boolean,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.padding(horizontal = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(
        modifier =
          Modifier.size(6.dp)
            .background(if (active) accent else StudioTextMuted, CircleShape),
      )
      Spacer(Modifier.width(5.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = StudioTextMuted,
        maxLines = 1,
      )
    }
    Spacer(Modifier.height(3.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium,
      color = if (active) StudioTextPrimary else StudioTextSecondary,
      maxLines = 1,
    )
  }
}

@Composable
private fun MixerFaderCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  isPlaying: Boolean,
  volume: Float,
  accent: Color,
  accentSoft: Color,
  onTogglePlay: () -> Unit,
  onVolumeChange: (Float) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = StudioSurface,
    border = BorderStroke(1.dp, StudioSurfaceBorder),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier = Modifier.size(42.dp).background(accentSoft, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint = accent,
              modifier = Modifier.size(20.dp),
            )
          }
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = title,
              style = MaterialTheme.typography.titleMedium,
              color = StudioTextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
              text = subtitle,
              style = MaterialTheme.typography.bodyMedium,
              color = StudioTextSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Spacer(Modifier.width(8.dp))

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (isPlaying) accentSoft else StudioSurfaceElevated,
          border =
            BorderStroke(1.dp, if (isPlaying) accent else StudioSurfaceBorder),
        ) {
          IconButton(onClick = onTogglePlay) {
            Icon(
              imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (isPlaying) "Pause $title" else "Play $title",
              tint = accent,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = { onVolumeChange(if (volume > 0.01f) 0f else 0.85f) }) {
          Icon(
            imageVector =
              if (volume > 0.01f) Icons.AutoMirrored.Rounded.VolumeUp
              else Icons.AutoMirrored.Rounded.VolumeOff,
            contentDescription = "Mute or Unmute $title",
            tint = if (volume > 0.01f) accent else StudioTextMuted,
            modifier = Modifier.size(20.dp),
          )
        }
        Slider(
          value = volume,
          onValueChange = onVolumeChange,
          valueRange = 0f..1f,
          colors =
            SliderDefaults.colors(
              thumbColor = accent,
              activeTrackColor = accent,
              inactiveTrackColor = StudioSurfaceElevated,
            ),
          modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = StudioSurfaceElevated,
          border = BorderStroke(1.dp, StudioSurfaceBorder),
        ) {
          Text(
            text = "${(volume * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = if (volume > 0.01f) StudioTextPrimary else StudioTextMuted,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
          )
        }
      }
    }
  }
}
