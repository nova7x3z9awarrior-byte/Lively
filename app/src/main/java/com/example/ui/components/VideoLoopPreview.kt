package com.example.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.VideoScaleMode
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.TikTokCyan

/**
 * Pure Kotlin TextureView surface bound to the looping video ExoPlayer.
 * Tracks attached TextureView reference to avoid redundant rebinding flicker during recomposition.
 */
@Composable
fun VideoLoopPreview(
  exoPlayer: ExoPlayer,
  hasVideos: Boolean,
  scaleMode: VideoScaleMode,
  modifier: Modifier = Modifier,
  accent: Color = TikTokCyan,
) {
  var videoWidth by remember { mutableIntStateOf(0) }
  var videoHeight by remember { mutableIntStateOf(0) }
  var boundView by remember { mutableStateOf<TextureView?>(null) }

  DisposableEffect(exoPlayer) {
    val listener =
      object : Player.Listener {
        override fun onVideoSizeChanged(videoSize: VideoSize) {
          if (videoSize.width > 0 && videoSize.height > 0) {
            videoWidth = videoSize.width
            videoHeight = videoSize.height
          }
        }
      }
    val current = exoPlayer.videoSize
    if (current.width > 0 && current.height > 0) {
      videoWidth = current.width
      videoHeight = current.height
    }
    exoPlayer.addListener(listener)
    onDispose {
      exoPlayer.removeListener(listener)
      if (boundView != null) {
        exoPlayer.setVideoTextureView(null)
        boundView = null
      }
    }
  }

  Box(modifier = modifier.background(Color(0xFF050608)), contentAlignment = Alignment.Center) {
    if (hasVideos) {
      AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
          TextureView(ctx).apply {
            surfaceTextureListener =
              object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(
                  surface: SurfaceTexture,
                  width: Int,
                  height: Int,
                ) {
                  exoPlayer.setVideoTextureView(this@apply)
                  boundView = this@apply
                  applyAspectMatrix(this@apply, videoWidth, videoHeight, scaleMode)
                }

                override fun onSurfaceTextureSizeChanged(
                  surface: SurfaceTexture,
                  width: Int,
                  height: Int,
                ) {
                  applyAspectMatrix(this@apply, videoWidth, videoHeight, scaleMode)
                }

                override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                  if (boundView === this@apply) {
                    exoPlayer.setVideoTextureView(null)
                    boundView = null
                  }
                  return true
                }

                override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
              }
          }
        },
        update = { textureView ->
          if (boundView !== textureView && textureView.isAvailable) {
            exoPlayer.setVideoTextureView(textureView)
            boundView = textureView
          }
          applyAspectMatrix(textureView, videoWidth, videoHeight, scaleMode)
        },
      )
    } else {
      Column(
        modifier = Modifier.padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        Box(
          modifier =
            Modifier.size(52.dp).background(StudioSurfaceElevated, RoundedCornerShape(14.dp)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.SmartDisplay,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(26.dp),
          )
        }
        Spacer(Modifier.height(12.dp))
        Text(
          text = "No videos loaded",
          style = MaterialTheme.typography.titleMedium,
          color = StudioTextPrimary,
          textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = "Add clips in Playlists",
          style = MaterialTheme.typography.bodyMedium,
          color = StudioTextSecondary,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

private fun applyAspectMatrix(
  view: TextureView,
  videoW: Int,
  videoH: Int,
  scaleMode: VideoScaleMode,
) {
  val viewW = view.width.toFloat()
  val viewH = view.height.toFloat()
  if (viewW <= 0f || viewH <= 0f || videoW <= 0 || videoH <= 0) return

  val videoAspect = videoW.toFloat() / videoH.toFloat()
  val viewAspect = viewW / viewH

  val scaleX: Float
  val scaleY: Float

  when (scaleMode) {
    VideoScaleMode.FILL_VERTICAL -> {
      if (videoAspect > viewAspect) {
        scaleX = videoAspect / viewAspect
        scaleY = 1f
      } else {
        scaleX = 1f
        scaleY = viewAspect / videoAspect
      }
    }
    VideoScaleMode.FIT_CENTER -> {
      if (videoAspect > viewAspect) {
        scaleX = 1f
        scaleY = viewAspect / videoAspect
      } else {
        scaleX = videoAspect / viewAspect
        scaleY = 1f
      }
    }
  }

  val matrix = Matrix()
  matrix.setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
  view.setTransform(matrix)
}
