package com.example

import com.example.data.StudioPreferencesRepository
import com.example.rtmp.Amf0Encoder
import com.example.rtmp.FlvPacketizer
import com.example.rtmp.RtmpEndpoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoopCastUnitTest {

  @Test
  fun `rtmp endpoint parses standard rtmp and rtmps urls`() {
    val rtmp = RtmpEndpoint.parse("rtmp://push.tiktokv.com/live/", "live-key-123").getOrThrow()
    assertFalse(rtmp.useTls)
    assertEquals("push.tiktokv.com", rtmp.host)
    assertEquals(1935, rtmp.port)
    assertEquals("live", rtmp.app)
    assertEquals("live-key-123", rtmp.streamKey)

    val rtmps = RtmpEndpoint.parse("rtmps://ingest.example.com:8443/app/stream", "/mykey").getOrThrow()
    assertTrue(rtmps.useTls)
    assertEquals("ingest.example.com", rtmps.host)
    assertEquals(8443, rtmps.port)
    assertEquals("app/stream", rtmps.app)
    assertEquals("mykey", rtmps.streamKey)
  }

  @Test
  fun `rtmp endpoint rejects empty url or key or bad scheme`() {
    assertTrue(RtmpEndpoint.parse("", "abc").isFailure)
    assertTrue(RtmpEndpoint.parse("rtmp://host/live", "").isFailure)
    assertTrue(RtmpEndpoint.parse("https://host/live", "abc").isFailure)
  }

  @Test
  fun `rtmp endpoint rejects loopback link-local control chars bad ports and oversized keys`() {
    assertTrue(RtmpEndpoint.parse("rtmp://localhost/live", "abc").isFailure)
    assertTrue(RtmpEndpoint.parse("rtmp://127.0.0.1/live", "abc").isFailure)
    assertTrue(RtmpEndpoint.parse("rtmp://169.254.169.254/live", "abc").isFailure)
    assertTrue(RtmpEndpoint.parse("rtmp://[::1]/live", "abc").isFailure)
    assertTrue(RtmpEndpoint.parse("rtmp://0.0.0.0/live", "abc").isFailure)
    assertTrue(RtmpEndpoint.parse("rtmp://stream.local/live", "abc").isFailure)
    assertTrue(RtmpEndpoint.parse("rtmp://push.tiktokv.com:99999/live", "abc").isFailure)
    assertTrue(RtmpEndpoint.parse("rtmp://push.tiktokv.com/live", "abc\r\ndef").isFailure)
    assertTrue(RtmpEndpoint.parse("rtmp://push.tiktokv.com/live", "k".repeat(513)).isFailure)
    assertTrue(RtmpEndpoint.parse("rtmp://push.tiktokv.com/" + "a".repeat(257), "abc").isFailure)
  }

  @Test
  fun `amf0 encoder serializes and extracts command string`() {
    val payload =
      Amf0Encoder.buildCommand { dos ->
        Amf0Encoder.writeString(dos, "_result")
        Amf0Encoder.writeNumber(dos, 1.0)
        Amf0Encoder.writeBoolean(dos, true)
      }
    assertEquals("_result", Amf0Encoder.extractFirstString(payload))
  }

  @Test(expected = IllegalArgumentException::class)
  fun `amf0 encoder rejects strings exceeding uint16 byte limit`() {
    Amf0Encoder.buildCommand { dos -> Amf0Encoder.writeString(dos, "x".repeat(65_536)) }
  }

  @Test
  fun `amf0 extracts valid createStream result stream id and rejects invalid values`() {
    val valid =
      Amf0Encoder.buildCommand { dos ->
        Amf0Encoder.writeString(dos, "_result")
        Amf0Encoder.writeNumber(dos, 2.0)
        Amf0Encoder.writeNull(dos)
        Amf0Encoder.writeNumber(dos, 7.0)
      }
    assertEquals(7.0, Amf0Encoder.extractStreamIdFromResult(valid)!!, 0.001)

    val invalidNegative =
      Amf0Encoder.buildCommand { dos ->
        Amf0Encoder.writeString(dos, "_result")
        Amf0Encoder.writeNumber(dos, 2.0)
        Amf0Encoder.writeNull(dos)
        Amf0Encoder.writeNumber(dos, -1.0)
      }
    assertNull(Amf0Encoder.extractStreamIdFromResult(invalidNegative))

    val invalidNaN =
      Amf0Encoder.buildCommand { dos ->
        Amf0Encoder.writeString(dos, "_result")
        Amf0Encoder.writeNumber(dos, 2.0)
        Amf0Encoder.writeNull(dos)
        Amf0Encoder.writeNumber(dos, Double.NaN)
      }
    assertNull(Amf0Encoder.extractStreamIdFromResult(invalidNaN))
    assertNull(Amf0Encoder.extractStreamIdFromResult(byteArrayOf(0x02, 0x00, 0x01, 0x41)))
  }

  @Test
  fun `uri allowlist and display name sanitizer enforce safe values`() {
    assertTrue(StudioPreferencesRepository.isAllowedMediaUri("content://media/external/video/1"))
    assertTrue(StudioPreferencesRepository.isAllowedMediaUri("android.resource://com.example/raw/a"))
    assertFalse(StudioPreferencesRepository.isAllowedMediaUri("file:///data/data/com.example/prefs"))
    assertFalse(StudioPreferencesRepository.isAllowedMediaUri("http://example.com/a.mp4"))
    assertFalse(StudioPreferencesRepository.isAllowedMediaUri("javascript:alert(1)"))
    assertFalse(StudioPreferencesRepository.isAllowedMediaUri(""))

    assertEquals(
      "My Clip.mp4",
      StudioPreferencesRepository.sanitizeDisplayName("  My\u0000 Clip\r\n.mp4\u007F  ", "Fallback"),
    )
    assertEquals(120, StudioPreferencesRepository.sanitizeDisplayName("a".repeat(200), "Fallback").length)
    assertEquals("Fallback", StudioPreferencesRepository.sanitizeDisplayName("\u0000\r\n", "Fallback"))
  }

  @Test
  fun `flv packetizer splits annex b nalus and builds avc tags`() {
    val sps = byteArrayOf(0x67, 0x42, 0xC0.toByte(), 0x1F)
    val pps = byteArrayOf(0x68, 0xCE.toByte(), 0x3C, 0x80.toByte())
    val idr = byteArrayOf(0x65, 0x88.toByte(), 0x84.toByte(), 0x21)

    val annexB =
      byteArrayOf(0, 0, 0, 1) +
        sps +
        byteArrayOf(0, 0, 1) +
        pps +
        byteArrayOf(0, 0, 0, 1) +
        idr

    val nalus = FlvPacketizer.splitAnnexBNalus(annexB)
    assertEquals(3, nalus.size)

    val seq = FlvPacketizer.buildAvcSequenceHeader(nalus[0], nalus[1])
    assertEquals(0x17, seq[0].toInt() and 0xFF)
    assertEquals(0x00, seq[1].toInt() and 0xFF)

    val videoTag = FlvPacketizer.buildAvcVideoTag(nalus, isKeyframe = true)
    assertNotNull(videoTag)
    assertEquals(0x17, videoTag!![0].toInt() and 0xFF)
    assertEquals(0x01, videoTag[1].toInt() and 0xFF)
    // 5 byte header + 4 byte length + 4 byte IDR = 13 bytes
    assertEquals(13, videoTag.size)

    val spsOnlyTag = FlvPacketizer.buildAvcVideoTag(listOf(sps, pps), isKeyframe = true)
    assertNull(spsOnlyTag)
  }

  @Test
  fun `flv packetizer builds aac tags cleanly`() {
    val seq = FlvPacketizer.buildAacSequenceHeader(byteArrayOf(0x12, 0x10))
    assertEquals(0xAF, seq[0].toInt() and 0xFF)
    assertEquals(0x00, seq[1].toInt() and 0xFF)
    assertEquals(4, seq.size)

    val raw = FlvPacketizer.buildAacRawTag(byteArrayOf(0x01, 0x02, 0x03))
    assertEquals(0xAF, raw[0].toInt() and 0xFF)
    assertEquals(0x01, raw[1].toInt() and 0xFF)
    assertEquals(5, raw.size)
  }
}
