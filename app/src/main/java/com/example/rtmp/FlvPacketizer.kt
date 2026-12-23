package com.example.rtmp

import java.io.ByteArrayOutputStream

/**
 * Converts H.264 Annex-B NALUs and AAC frames into FLV video/audio tag payloads for RTMP.
 */
object FlvPacketizer {

  /**
   * Splits an H.264 Annex-B byte stream (00 00 01 or 00 00 00 01 start codes) into individual NALUs.
   */
  fun splitAnnexBNalus(data: ByteArray): List<ByteArray> {
    val nalus = mutableListOf<ByteArray>()
    var i = 0
    var naluStart = -1

    while (i < data.size) {
      val scLen = startCodeLength(data, i)
      if (scLen > 0) {
        if (naluStart >= 0 && i > naluStart) {
          nalus.add(data.copyOfRange(naluStart, i))
        }
        i += scLen
        naluStart = i
      } else {
        i++
      }
    }

    if (naluStart >= 0 && naluStart < data.size) {
      nalus.add(data.copyOfRange(naluStart, data.size))
    } else if (naluStart < 0 && data.isNotEmpty()) {
      nalus.add(data)
    }
    return nalus
  }

  private fun startCodeLength(data: ByteArray, index: Int): Int {
    if (index + 2 < data.size &&
      data[index] == 0.toByte() &&
      data[index + 1] == 0.toByte()
    ) {
      if (data[index + 2] == 1.toByte()) return 3
      if (index + 3 < data.size &&
        data[index + 2] == 0.toByte() &&
        data[index + 3] == 1.toByte()
      ) {
        return 4
      }
    }
    return 0
  }

  /**
   * Builds an FLV AVC Sequence Header tag (0x17 0x00 00 00 00 + AVCDecoderConfigurationRecord)
   * from SPS (NAL type 7) and PPS (NAL type 8).
   */
  fun buildAvcSequenceHeader(sps: ByteArray, pps: ByteArray): ByteArray {
    val out = ByteArrayOutputStream(16 + sps.size + pps.size)
    // FrameType=1 (keyframe), CodecID=7 (AVC)
    out.write(0x17)
    // AVCPacketType=0 (AVC sequence header)
    out.write(0x00)
    // CompositionTime = 0
    out.write(0x00)
    out.write(0x00)
    out.write(0x00)

    // AVCDecoderConfigurationRecord
    val profileIdc = if (sps.size > 1) sps[1].toInt() and 0xFF else 0x42
    val profileCompat = if (sps.size > 2) sps[2].toInt() and 0xFF else 0x00
    val levelIdc = if (sps.size > 3) sps[3].toInt() and 0xFF else 0x1F

    out.write(0x01) // configurationVersion
    out.write(profileIdc)
    out.write(profileCompat)
    out.write(levelIdc)
    out.write(0xFF) // lengthSizeMinusOne = 3 (4-byte NALU lengths)

    out.write(0xE1) // numOfSequenceParameterSets = 1 (0xE0 | 1)
    out.write((sps.size shr 8) and 0xFF)
    out.write(sps.size and 0xFF)
    out.write(sps)

    out.write(0x01) // numOfPictureParameterSets = 1
    out.write((pps.size shr 8) and 0xFF)
    out.write(pps.size and 0xFF)
    out.write(pps)

    return out.toByteArray()
  }

  /**
   * Builds an FLV AVC Video NALU tag from Annex-B frame bytes.
   */
  fun buildAvcVideoTag(nalus: List<ByteArray>, isKeyframe: Boolean): ByteArray? {
    val filtered =
      nalus.filter {
        if (it.isEmpty()) return@filter false
        val type = it[0].toInt() and 0x1F
        type != 7 && type != 8 && type != 9 // exclude SPS, PPS, AUD
      }
    if (filtered.isEmpty()) return null

    val totalSize = 5 + filtered.sumOf { 4 + it.size }
    val out = ByteArrayOutputStream(totalSize)
    out.write(if (isKeyframe) 0x17 else 0x27)
    out.write(0x01) // AVCPacketType = 1 (AVC NALU)
    out.write(0x00)
    out.write(0x00)
    out.write(0x00)

    for (nalu in filtered) {
      val len = nalu.size
      out.write((len shr 24) and 0xFF)
      out.write((len shr 16) and 0xFF)
      out.write((len shr 8) and 0xFF)
      out.write(len and 0xFF)
      out.write(nalu)
    }
    return out.toByteArray()
  }

  fun buildAacSequenceHeader(audioSpecificConfig: ByteArray): ByteArray {
    val out = ByteArrayOutputStream(2 + audioSpecificConfig.size)
    // SoundFormat=10(AAC), SoundRate=3(44kHz), SoundSize=1(16-bit), SoundType=1(Stereo) -> 0xAF
    out.write(0xAF)
    out.write(0x00) // AAC sequence header
    out.write(audioSpecificConfig)
    return out.toByteArray()
  }

  fun buildAacRawTag(rawAacFrame: ByteArray): ByteArray {
    val out = ByteArrayOutputStream(2 + rawAacFrame.size)
    out.write(0xAF)
    out.write(0x01) // AAC raw
    out.write(rawAacFrame)
    return out.toByteArray()
  }
}
