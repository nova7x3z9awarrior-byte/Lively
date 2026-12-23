package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.BroadcastState
import com.example.data.StreamTarget
import com.example.ui.StudioViewModel
import com.example.ui.components.VideoLoopPreview
import com.example.ui.screens.AudioMixScreen
import com.example.ui.screens.FullscreenStreamScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.StudioDeckScreen
import com.example.ui.theme.LiveCrimsonSoft
import com.example.ui.theme.LoopCastTheme
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioAmberSoft
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioNavBackground
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceActive
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioTextMuted
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.TikTokCoral
import com.example.ui.theme.TikTokCyan
import com.example.ui.theme.TikTokCyanSoft
import com.example.ui.theme.WhatsAppEmerald
import com.example.ui.theme.WhatsAppEmeraldSoft

private enum class StudioRoute(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val tag: String,
) {
  STUDIO("studio", R.string.nav_studio, Icons.Rounded.PlayCircle, Icons.Outlined.PlayCircle, "nav_studio"),
  PLAYLISTS(
    "playlists",
    R.string.nav_playlists,
    Icons.Rounded.QueueMusic,
    Icons.Outlined.QueueMusic,
    "nav_playlists",
  ),
  AUDIO(
    "audio",
    R.string.nav_audio,
    Icons.Rounded.GraphicEq,
    Icons.Outlined.GraphicEq,
    "nav_audio",
  ),
}

class MainActivity : ComponentActivity() {

  private val viewModel: StudioViewModel by viewModels()
  private var isInPip by mutableStateOf(false)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    setContent {
      LoopCastTheme {
        LoopCastRoot(
          viewModel = viewModel,
          isInPip = isInPip,
          onRequestPip = { enterCompactPip() },
        )
      }
    }
  }

  override fun onPictureInPictureModeChanged(
    isInPictureInPictureMode: Boolean,
    newConfig: Configuration,
  ) {
    super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
    isInPip = isInPictureInPictureMode
  }

  private fun enterCompactPip() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
      packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    ) {
      val params = PictureInPictureParams.Builder().setAspectRatio(Rational(9, 16)).build()
      enterPictureInPictureMode(params)
    }
  }
}

@Composable
private fun LoopCastRoot(
  viewModel: StudioViewModel,
  isInPip: Boolean,
  onRequestPip: () -> Unit,
) {
  val context = LocalContext.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(uiState.statusNotice) {
    val msg = uiState.statusNotice
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      viewModel.dismissNotice()
    }
  }

  val videoPicker =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickMultipleVisualMedia(25),
    ) { uris ->
      viewModel.addVideos(uris)
    }

  val songPicker =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
      viewModel.addSongs(uris)
    }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
      viewModel.setMicEnabled(enable = granted, hasPermission = granted)
    }

  val rtmpProjectionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
      val data = result.data
      if (result.resultCode == android.app.Activity.RESULT_OK && data != null) {
        viewModel.startRtmpBroadcast(result.resultCode, data)
      }
    }

  val notificationLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
      // Playback and streaming continue cleanly regardless of notification grant
    }

  val handleMicToggle: (Boolean) -> Unit = { enable ->
    if (!enable) {
      viewModel.setMicEnabled(enable = false, hasPermission = true)
    } else {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
          PackageManager.PERMISSION_GRANTED
      if (granted) {
        viewModel.setMicEnabled(enable = true, hasPermission = true)
      } else {
        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
      }
    }
  }

  val requestNotificationPermissionIfNeeded: () -> Unit = {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) {
        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

  if (isInPip) {
    VideoLoopPreview(
      exoPlayer = viewModel.videoPlayer,
      hasVideos = uiState.videos.isNotEmpty(),
      scaleMode = uiState.videoScaleMode,
      modifier = Modifier.fillMaxSize(),
    )
    return
  }

  if (uiState.isFullscreen) {
    FullscreenStreamScreen(
      state = uiState,
      videoPlayer = viewModel.videoPlayer,
      onPlayPauseAll = {
        requestNotificationPermissionIfNeeded()
        if (uiState.playback.isVideosPlaying || uiState.playback.isSongsPlaying) {
          viewModel.pauseAll()
        } else {
          viewModel.playAll()
        }
      },
      onNextVideo = viewModel::nextVideo,
      onNextSong = viewModel::nextSong,
      onToggleMic = handleMicToggle,
      onExitFullscreen = viewModel::exitFullscreen,
    )
    return
  }

  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: StudioRoute.STUDIO.route
  val isTikTok = uiState.target == StreamTarget.TIKTOK
  val accent = if (isTikTok) TikTokCyan else WhatsAppEmerald
  val accentSoft = if (isTikTok) TikTokCyanSoft else WhatsAppEmeraldSoft
  val isLive = uiState.broadcastState is BroadcastState.Live

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 760.dp

    Scaffold(
      containerColor = StudioBackground,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = {
        SnackbarHost(hostState = snackbarHostState) { data ->
          Snackbar(
            snackbarData = data,
            containerColor = StudioSurfaceActive,
            contentColor = StudioTextPrimary,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
          )
        }
      },
      topBar = {
        StudioTopHeader(
          accent = accent,
          accentSoft = accentSoft,
          isLive = isLive,
          isMicEnabled = uiState.mixer.isMicEnabled,
          sectionTitle =
            when (currentRoute) {
              StudioRoute.PLAYLISTS.route -> stringResource(R.string.nav_playlists)
              StudioRoute.AUDIO.route -> stringResource(R.string.nav_audio)
              else -> stringResource(R.string.app_name)
            },
        )
      },
      bottomBar = {
        if (!useRail) {
          Column(modifier = Modifier.fillMaxWidth().background(StudioNavBackground)) {
            HorizontalDivider(thickness = 1.dp, color = StudioSurfaceBorder)
            NavigationBar(
              containerColor = StudioNavBackground,
              tonalElevation = 0.dp,
            ) {
              StudioRoute.entries.forEach { dest ->
                val selected = currentRoute == dest.route
                NavigationBarItem(
                  selected = selected,
                  onClick = {
                    navController.navigate(dest.route) {
                      popUpTo(StudioRoute.STUDIO.route) { saveState = true }
                      launchSingleTop = true
                      restoreState = true
                    }
                  },
                  icon = {
                    Icon(
                      imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                      contentDescription = stringResource(dest.labelRes),
                      modifier = Modifier.size(22.dp),
                    )
                  },
                  label = {
                    Text(
                      text = stringResource(dest.labelRes),
                      style = MaterialTheme.typography.labelLarge,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  },
                  colors =
                    NavigationBarItemDefaults.colors(
                      selectedIconColor = accent,
                      selectedTextColor = StudioTextPrimary,
                      indicatorColor = accentSoft,
                      unselectedIconColor = StudioTextMuted,
                      unselectedTextColor = StudioTextMuted,
                    ),
                  modifier = Modifier.testTag(dest.tag),
                )
              }
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail) {
          Row {
            NavigationRail(containerColor = StudioNavBackground) {
              Spacer(Modifier.height(12.dp))
              StudioRoute.entries.forEach { dest ->
                val selected = currentRoute == dest.route
                NavigationRailItem(
                  selected = selected,
                  onClick = {
                    navController.navigate(dest.route) {
                      popUpTo(StudioRoute.STUDIO.route) { saveState = true }
                      launchSingleTop = true
                      restoreState = true
                    }
                  },
                  icon = {
                    Icon(
                      imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                      contentDescription = stringResource(dest.labelRes),
                      modifier = Modifier.size(22.dp),
                    )
                  },
                  label = {
                    Text(
                      text = stringResource(dest.labelRes),
                      style = MaterialTheme.typography.labelLarge,
                      maxLines = 1,
                    )
                  },
                  colors =
                    NavigationRailItemDefaults.colors(
                      selectedIconColor = accent,
                      selectedTextColor = StudioTextPrimary,
                      indicatorColor = accentSoft,
                      unselectedIconColor = StudioTextMuted,
                      unselectedTextColor = StudioTextMuted,
                    ),
                  modifier = Modifier.padding(vertical = 4.dp).testTag(dest.tag),
                )
              }
            }
            Box(
              modifier = Modifier.width(1.dp).fillMaxSize().background(StudioSurfaceBorder),
            )
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
          NavHost(
            navController = navController,
            startDestination = StudioRoute.STUDIO.route,
          ) {
            composable(StudioRoute.STUDIO.route) {
              StudioDeckScreen(
                state = uiState,
                videoPlayer = viewModel.videoPlayer,
                onSelectTarget = viewModel::selectTarget,
                onPlayPauseAll = {
                  requestNotificationPermissionIfNeeded()
                  if (uiState.playback.isVideosPlaying || uiState.playback.isSongsPlaying) {
                    viewModel.pauseAll()
                  } else {
                    viewModel.playAll()
                  }
                },
                onNextVideo = viewModel::nextVideo,
                onNextSong = viewModel::nextSong,
                onToggleScaleMode = viewModel::toggleVideoScaleMode,
                onEnterFullscreen = {
                  requestNotificationPermissionIfNeeded()
                  viewModel.enterFullscreen()
                },
                onEnterPip = {
                  requestNotificationPermissionIfNeeded()
                  if (uiState.videos.isNotEmpty()) viewModel.playAll()
                  onRequestPip()
                },
                onUpdateRtmpUrl = viewModel::updateRtmpServerUrl,
                onUpdateRtmpKey = viewModel::updateRtmpStreamKey,
                onSelectPreset = viewModel::selectStreamPreset,
                onStartRtmp = {
                  if (viewModel.validateRtmpBeforeCapture()) {
                    requestNotificationPermissionIfNeeded()
                    val projectionManager =
                      context.getSystemService(MediaProjectionManager::class.java)
                    rtmpProjectionLauncher.launch(projectionManager.createScreenCaptureIntent())
                  }
                },
                onStopRtmp = viewModel::stopRtmpBroadcast,
                onOpenPlaylists = {
                  navController.navigate(StudioRoute.PLAYLISTS.route) {
                    popUpTo(StudioRoute.STUDIO.route) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
              )
            }

            composable(StudioRoute.PLAYLISTS.route) {
              PlaylistsScreen(
                state = uiState,
                onAddVideosClick = {
                  videoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                  )
                },
                onAddSongsClick = { songPicker.launch(arrayOf("audio/*")) },
                onJumpToVideo = { idx ->
                  requestNotificationPermissionIfNeeded()
                  viewModel.jumpToVideo(idx)
                },
                onJumpToSong = { idx ->
                  requestNotificationPermissionIfNeeded()
                  viewModel.jumpToSong(idx)
                },
                onMoveVideo = viewModel::moveVideo,
                onMoveSong = viewModel::moveSong,
                onRemoveVideo = viewModel::removeVideo,
                onRemoveSong = viewModel::removeSong,
                onToggleVideoShuffle = viewModel::toggleVideoShuffle,
                onToggleSongShuffle = viewModel::toggleSongShuffle,
                onToggleVideosPlayPause = {
                  requestNotificationPermissionIfNeeded()
                  viewModel.toggleVideosPlayPause()
                },
                onToggleSongsPlayPause = {
                  requestNotificationPermissionIfNeeded()
                  viewModel.toggleSongsPlayPause()
                },
              )
            }

            composable(StudioRoute.AUDIO.route) {
              AudioMixScreen(
                state = uiState,
                onVideoVolumeChange = viewModel::setVideoVolume,
                onSongVolumeChange = viewModel::setSongVolume,
                onToggleMic = handleMicToggle,
                onMicGainChange = viewModel::setMicGain,
                onToggleMicMonitor = viewModel::toggleMicMonitor,
                onToggleVideosPlayPause = {
                  requestNotificationPermissionIfNeeded()
                  viewModel.toggleVideosPlayPause()
                },
                onToggleSongsPlayPause = {
                  requestNotificationPermissionIfNeeded()
                  viewModel.toggleSongsPlayPause()
                },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StudioTopHeader(
  accent: Color,
  accentSoft: Color,
  isLive: Boolean,
  isMicEnabled: Boolean,
  sectionTitle: String,
) {
  Column(modifier = Modifier.fillMaxWidth().background(StudioBackground)) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.size(34.dp).background(accentSoft, RoundedCornerShape(10.dp)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_brand_loopcast),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp),
          )
        }
        Spacer(Modifier.width(10.dp))
        Text(
          text = sectionTitle,
          style = MaterialTheme.typography.titleLarge,
          color = StudioTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Spacer(Modifier.width(8.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (isLive) {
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
                text = "LIVE",
                style = MaterialTheme.typography.labelSmall,
                color = TikTokCoral,
                maxLines = 1,
              )
            }
          }
        }

        Surface(
          shape = RoundedCornerShape(8.dp),
          color = if (isMicEnabled) StudioAmberSoft else StudioSurface,
          border =
            BorderStroke(
              1.dp,
              if (isMicEnabled) StudioAmber else StudioSurfaceBorder,
            ),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = if (isMicEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
              contentDescription = null,
              tint = if (isMicEnabled) StudioAmber else StudioTextSecondary,
              modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
              text = if (isMicEnabled) "MIC ON" else "MIC OFF",
              style = MaterialTheme.typography.labelSmall,
              color = if (isMicEnabled) StudioAmber else StudioTextSecondary,
              maxLines = 1,
            )
          }
        }
      }
    }
    HorizontalDivider(thickness = 1.dp, color = StudioSurfaceBorder)
  }
}
