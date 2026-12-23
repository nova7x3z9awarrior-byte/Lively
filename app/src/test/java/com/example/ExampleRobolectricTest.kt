package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.MediaTrack
import com.example.data.MixerState
import com.example.data.StudioPreferencesRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

  @Test
  fun `read app name string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("LoopCast", appName)
  }

  @Test
  fun `track json roundtrip preserves playlist order and fields`() {
    val tracks =
      listOf(
        MediaTrack("1", "content://media/1", "clip_one.mp4", 12_000L, 1024L),
        MediaTrack("2", "content://media/2", "clip_two.mp4", 25_000L, 2048L),
      )
    val encoded = StudioPreferencesRepository.encodeTracks(tracks)
    val decoded = StudioPreferencesRepository.decodeTracks(encoded)
    assertEquals(tracks, decoded)
  }

  @Test
  fun `track json drops disallowed uri schemes sanitizes names and caps list size`() {
    val mixed =
      listOf(
        MediaTrack("1", "file:///etc/passwd", "evil_file.mp4", 1_000L, 100L),
        MediaTrack("2", "http://example.com/v.mp4", "evil_http.mp4", 1_000L, 100L),
        MediaTrack("3", "javascript:alert(1)", "evil_js", 1_000L, 100L),
        MediaTrack("4", "content://media/4", "safe\r\nclip\u0000.mp4", -50L, -10L),
      )
    val encoded = StudioPreferencesRepository.encodeTracks(mixed)
    val decoded = StudioPreferencesRepository.decodeTracks(encoded)
    assertEquals(1, decoded.size)
    assertEquals("4", decoded[0].id)
    assertEquals("content://media/4", decoded[0].uriString)
    assertEquals("safeclip.mp4", decoded[0].displayName)
    assertEquals(0L, decoded[0].durationMs)
    assertEquals(0L, decoded[0].sizeBytes)

    val oversized =
      (1..(StudioPreferencesRepository.MAX_TRACKS + 25)).map { idx ->
        MediaTrack("$idx", "content://media/$idx", "clip_$idx.mp4", 1_000L, 10L)
      }
    val capped = StudioPreferencesRepository.decodeTracks(StudioPreferencesRepository.encodeTracks(oversized))
    assertEquals(StudioPreferencesRepository.MAX_TRACKS, capped.size)
  }

  @Test
  fun `mixer defaults keep external mic off and video audio muted`() {
    val defaults = MixerState()
    assertFalse(defaults.isMicEnabled)
    assertEquals(0f, defaults.videoVolume, 0.001f)
    assertTrue(defaults.songVolume > 0.5f)
  }
}
