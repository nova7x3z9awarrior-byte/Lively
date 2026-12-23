package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MediaTrack
import com.example.ui.StudioUiState
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceActive
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioSurfaceBorderStrong
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioTextMuted
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.TikTokCyan
import com.example.ui.theme.TikTokCyanSoft
import com.example.ui.theme.WhatsAppEmerald
import com.example.ui.theme.WhatsAppEmeraldSoft
import java.util.Locale

@Composable
fun PlaylistsScreen(
  state: StudioUiState,
  onAddVideosClick: () -> Unit,
  onAddSongsClick: () -> Unit,
  onJumpToVideo: (Int) -> Unit,
  onJumpToSong: (Int) -> Unit,
  onMoveVideo: (Int, Int) -> Unit,
  onMoveSong: (Int, Int) -> Unit,
  onRemoveVideo: (String) -> Unit,
  onRemoveSong: (String) -> Unit,
  onToggleVideoShuffle: () -> Unit,
  onToggleSongShuffle: () -> Unit,
  onToggleVideosPlayPause: () -> Unit,
  onToggleSongsPlayPause: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedTab by rememberSaveable { mutableIntStateOf(0) }
  val activeAccent = if (selectedTab == 0) TikTokCyan else WhatsAppEmerald
  val activeSoft = if (selectedTab == 0) TikTokCyanSoft else WhatsAppEmeraldSoft

  Column(
    modifier =
      modifier.fillMaxSize()
        .background(StudioBackground)
        .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Clean muted segmented tabs
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = StudioSurface,
      border = BorderStroke(1.dp, StudioSurfaceBorder),
    ) {
      Row(
        modifier = Modifier.padding(4.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        PlaylistTabButton(
          title = "Videos",
          count = state.videos.size,
          selected = selectedTab == 0,
          accent = TikTokCyan,
          accentSoft = TikTokCyanSoft,
          onClick = { selectedTab = 0 },
          modifier = Modifier.weight(1f).testTag("playlist_videos_tab"),
        )
        PlaylistTabButton(
          title = "Songs",
          count = state.songs.size,
          selected = selectedTab == 1,
          accent = WhatsAppEmerald,
          accentSoft = WhatsAppEmeraldSoft,
          onClick = { selectedTab = 1 },
          modifier = Modifier.weight(1f).testTag("playlist_songs_tab"),
        )
      }
    }

    if (state.isImportingMedia) {
      LinearProgressIndicator(
        modifier = Modifier.fillMaxWidth().height(3.dp),
        color = activeAccent,
        trackColor = StudioSurfaceElevated,
      )
    }

    if (selectedTab == 0) {
      PlaylistControlRow(
        accent = TikTokCyan,
        accentSoft = TikTokCyanSoft,
        addLabel = stringResource(R.string.action_add_videos),
        addTag = "add_videos_button",
        isPlaying = state.playback.isVideosPlaying,
        isShuffle = state.playback.shuffleVideos,
        hasItems = state.videos.isNotEmpty(),
        onAdd = onAddVideosClick,
        onTogglePlay = onToggleVideosPlayPause,
        onToggleShuffle = onToggleVideoShuffle,
      )

      if (state.videos.isEmpty()) {
        EmptyPlaylistCard(
          icon = Icons.Rounded.SmartDisplay,
          accent = TikTokCyan,
          accentSoft = TikTokCyanSoft,
          title = "Build your video loop",
          subtitle = "Add 4–8+ clips from your gallery. They play back-to-back with no camera.",
          buttonLabel = stringResource(R.string.action_add_videos),
          onAdd = onAddVideosClick,
        )
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          itemsIndexed(
            items = state.videos,
            key = { _, item -> item.id },
            contentType = { _, _ -> "video_track" },
          ) { index, track ->
            val isCurrent = index == state.playback.currentVideoIndex
            TrackRowCard(
              index = index,
              total = state.videos.size,
              track = track,
              isCurrent = isCurrent,
              isPlaying = isCurrent && state.playback.isVideosPlaying,
              accent = TikTokCyan,
              accentSoft = activeSoft,
              onPlayClick = { onJumpToVideo(index) },
              onMoveUp = { onMoveVideo(index, -1) },
              onMoveDown = { onMoveVideo(index, 1) },
              onRemove = { onRemoveVideo(track.id) },
            )
          }
        }
      }
    } else {
      PlaylistControlRow(
        accent = WhatsAppEmerald,
        accentSoft = WhatsAppEmeraldSoft,
        addLabel = stringResource(R.string.action_add_songs),
        addTag = "add_songs_button",
        isPlaying = state.playback.isSongsPlaying,
        isShuffle = state.playback.shuffleSongs,
        hasItems = state.songs.isNotEmpty(),
        onAdd = onAddSongsClick,
        onTogglePlay = onToggleSongsPlayPause,
        onToggleShuffle = onToggleSongShuffle,
      )

      if (state.songs.isEmpty()) {
        EmptyPlaylistCard(
          icon = Icons.Rounded.MusicNote,
          accent = WhatsAppEmerald,
          accentSoft = WhatsAppEmeraldSoft,
          title = "Add background songs",
          subtitle = "Pick MP3, M4A, AAC, or WAV tracks. Music keeps playing across clip changes.",
          buttonLabel = stringResource(R.string.action_add_songs),
          onAdd = onAddSongsClick,
        )
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          itemsIndexed(
            items = state.songs,
            key = { _, item -> item.id },
            contentType = { _, _ -> "song_track" },
          ) { index, track ->
            val isCurrent = index == state.playback.currentSongIndex
            TrackRowCard(
              index = index,
              total = state.songs.size,
              track = track,
              isCurrent = isCurrent,
              isPlaying = isCurrent && state.playback.isSongsPlaying,
              accent = WhatsAppEmerald,
              accentSoft = activeSoft,
              onPlayClick = { onJumpToSong(index) },
              onMoveUp = { onMoveSong(index, -1) },
              onMoveDown = { onMoveSong(index, 1) },
              onRemove = { onRemoveSong(track.id) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PlaylistTabButton(
  title: String,
  count: Int,
  selected: Boolean,
  accent: Color,
  accentSoft: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(10.dp),
    color = if (selected) accentSoft else Color.Transparent,
    border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.5f)) else null,
    modifier = modifier.height(48.dp),
  ) {
    Row(
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = if (selected) StudioTextPrimary else StudioTextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.width(6.dp))
      Box(
        modifier =
          Modifier.background(
            if (selected) accent.copy(alpha = 0.2f) else StudioSurfaceElevated,
            RoundedCornerShape(6.dp),
          ).padding(horizontal = 6.dp, vertical = 2.dp),
      ) {
        Text(
          text = count.toString(),
          style = MaterialTheme.typography.labelSmall,
          color = if (selected) accent else StudioTextMuted,
        )
      }
    }
  }
}

@Composable
private fun PlaylistControlRow(
  accent: Color,
  accentSoft: Color,
  addLabel: String,
  addTag: String,
  isPlaying: Boolean,
  isShuffle: Boolean,
  hasItems: Boolean,
  onAdd: () -> Unit,
  onTogglePlay: () -> Unit,
  onToggleShuffle: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Button(
      onClick = onAdd,
      colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = StudioBackground),
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.weight(1f).height(48.dp).testTag(addTag),
    ) {
      Icon(
        imageVector = Icons.Rounded.Add,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Spacer(Modifier.width(6.dp))
      Text(
        text = addLabel,
        style = MaterialTheme.typography.titleMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Surface(
      shape = RoundedCornerShape(12.dp),
      color = if (isShuffle) accentSoft else StudioSurface,
      border =
        BorderStroke(1.dp, if (isShuffle) accent else StudioSurfaceBorder),
    ) {
      IconButton(onClick = onToggleShuffle) {
        Icon(
          imageVector = Icons.Rounded.Shuffle,
          contentDescription = if (isShuffle) "Shuffle On" else "Shuffle Off",
          tint = if (isShuffle) accent else StudioTextSecondary,
          modifier = Modifier.size(20.dp),
        )
      }
    }

    if (hasItems) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isPlaying) accentSoft else StudioSurface,
        border =
          BorderStroke(1.dp, if (isPlaying) accent else StudioSurfaceBorder),
      ) {
        IconButton(onClick = onTogglePlay) {
          Icon(
            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (isPlaying) "Pause" else "Play",
            tint = accent,
            modifier = Modifier.size(22.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun TrackRowCard(
  index: Int,
  total: Int,
  track: MediaTrack,
  isCurrent: Boolean,
  isPlaying: Boolean,
  accent: Color,
  accentSoft: Color,
  onPlayClick: () -> Unit,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
  onRemove: () -> Unit,
) {
  var menuExpanded by remember { mutableStateOf(false) }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = if (isCurrent) StudioSurfaceElevated else StudioSurface,
    border =
      BorderStroke(
        1.dp,
        if (isCurrent) accent.copy(alpha = 0.65f) else StudioSurfaceBorder,
      ),
    modifier = Modifier.fillMaxWidth().clickable(onClick = onPlayClick),
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(40.dp)
            .background(
              if (isCurrent) accentSoft else StudioSurfaceElevated,
              RoundedCornerShape(10.dp),
            ),
        contentAlignment = Alignment.Center,
      ) {
        if (isPlaying) {
          Icon(
            imageVector = Icons.Rounded.GraphicEq,
            contentDescription = "Playing",
            tint = accent,
            modifier = Modifier.size(20.dp),
          )
        } else {
          Text(
            text = String.format(Locale.US, "%02d", index + 1),
            style = MaterialTheme.typography.labelMedium,
            color = if (isCurrent) accent else StudioTextSecondary,
          )
        }
      }

      Spacer(Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = track.displayName,
          style = MaterialTheme.typography.bodyLarge,
          color = if (isCurrent) StudioTextPrimary else StudioTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = formatDuration(track.durationMs),
            style = MaterialTheme.typography.labelSmall,
            color = StudioTextMuted,
          )
          if (isCurrent) {
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.size(5.dp).background(accent, CircleShape))
            Spacer(Modifier.width(5.dp))
            Text(
              text = if (isPlaying) "NOW PLAYING" else "QUEUED",
              style = MaterialTheme.typography.labelSmall,
              color = accent,
              maxLines = 1,
            )
          }
        }
      }

      // Single clean overflow menu prevents row crowding and keeps filenames fully readable
      Box {
        IconButton(onClick = { menuExpanded = true }) {
          Icon(
            imageVector = Icons.Rounded.MoreVert,
            contentDescription = "Track options",
            tint = StudioTextSecondary,
            modifier = Modifier.size(20.dp),
          )
        }
        DropdownMenu(
          expanded = menuExpanded,
          onDismissRequest = { menuExpanded = false },
          containerColor = StudioSurfaceActive,
          border = BorderStroke(1.dp, StudioSurfaceBorderStrong),
        ) {
          DropdownMenuItem(
            text = { Text("Play Now", color = StudioTextPrimary) },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = accent,
              )
            },
            onClick = {
              menuExpanded = false
              onPlayClick()
            },
          )
          DropdownMenuItem(
            text = {
              Text(
                "Move Up",
                color = if (index > 0) StudioTextPrimary else StudioTextMuted,
              )
            },
            enabled = index > 0,
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.ArrowUpward,
                contentDescription = null,
                tint = if (index > 0) StudioTextSecondary else StudioTextMuted,
              )
            },
            onClick = {
              menuExpanded = false
              onMoveUp()
            },
          )
          DropdownMenuItem(
            text = {
              Text(
                "Move Down",
                color = if (index < total - 1) StudioTextPrimary else StudioTextMuted,
              )
            },
            enabled = index < total - 1,
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.ArrowDownward,
                contentDescription = null,
                tint = if (index < total - 1) StudioTextSecondary else StudioTextMuted,
              )
            },
            onClick = {
              menuExpanded = false
              onMoveDown()
            },
          )
          HorizontalDivider(color = StudioSurfaceBorder)
          DropdownMenuItem(
            text = { Text("Remove", color = StudioError) },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = StudioError,
              )
            },
            onClick = {
              menuExpanded = false
              onRemove()
            },
          )
        }
      }
    }
  }
}

@Composable
private fun EmptyPlaylistCard(
  icon: ImageVector,
  accent: Color,
  accentSoft: Color,
  title: String,
  subtitle: String,
  buttonLabel: String,
  onAdd: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = StudioSurface,
    border = BorderStroke(1.dp, StudioSurfaceBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier.size(56.dp).background(accentSoft, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(28.dp),
        )
      }
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = StudioTextPrimary,
        textAlign = TextAlign.Center,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = StudioTextSecondary,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(6.dp))
      Button(
        onClick = onAdd,
        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = StudioBackground),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.height(48.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Add,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(text = buttonLabel, style = MaterialTheme.typography.titleMedium)
      }
    }
  }
}

private fun formatDuration(ms: Long): String {
  if (ms <= 0L) return "Loop item"
  val totalSec = ms / 1000L
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return String.format(Locale.US, "%02d:%02d", min, sec)
}
