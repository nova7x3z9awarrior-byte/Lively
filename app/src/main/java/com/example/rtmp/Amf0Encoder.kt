package com.example.rtmp

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.URI
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class RtmpEndpoint(
  val useTls: Boolean,
  val host: String,
  val port: Int,
  val app: String,
  val tcUrl: String,
  val streamKey: String,
) {
  companion object {
    private val CONTROL_CHARS = Regex("[\\u0000-\\u001F\\u007F]")

    fun parse(serverUrl: String, streamKey: String): Result<RtmpEndpoint> {
      val trimmedUrl = serverUrl.trim().trimEnd('/')
      val trimmedKey = streamKey.trim().trimStart('/')
      if (trimmedUrl.isBlank()) {
        return Result.failure(IllegalArgumentException("Enter TikTok RTMP Server URL"))
      }
      if (trimmedKey.isBlank()) {
        return Result.failure(IllegalArgumentException("Enter TikTok Stream Key"))
      }
      if (CONTROL_CHARS.containsMatchIn(trimmedUrl) || CONTROL_CHARS.containsMatchIn(trimmedKey)) {
        return Result.failure(IllegalArgumentException("Invalid characters in RTMP settings"))
      }
      if (trimmedKey.length > 512) {
        return Result.failure(IllegalArgumentException("Stream Key is too long"))
      }
      val lower = trimmedUrl.lowercase()
      if (!lower.startsWith("rtmp://") && !lower.startsWith("rtmps://")) {
        return Result.failure(
          IllegalArgumentException("Server URL must start with rtmp:// or rtmps://")
        )
      }
      return runCatching {
        val uri = URI(trimmedUrl)
        val useTls = uri.scheme.equals("rtmps", ignoreCase = true)
        val rawHost = uri.host?.trim()?.lowercase()
          ?: throw IllegalArgumentException("Invalid RTMP host")
        if (rawHost.isBlank() || isDisallowedHost(rawHost)) {
          throw IllegalArgumentException("RTMP host address is not allowed")
        }
        val port = if (uri.port != -1) uri.port else if (useTls) 443 else 1935
        if (port !in 1..65535) {
          throw IllegalArgumentException("RTMP port must be between 1 and 65535")
        }
        val rawPath = uri.path?.trim('/') ?: ""
        val app = rawPath.ifBlank { "live" }
        if (app.length > 256) {
          throw IllegalArgumentException("RTMP app path is too long")
        }
        val tcUrl = "${uri.scheme.lowercase()}://$rawHost:$port/$app"
        RtmpEndpoint(
          useTls = useTls,
          host = rawHost,
          port = port,
          app = app,
          tcUrl = tcUrl,
          streamKey = trimmedKey,
        )
      }
    }

    private fun isDisallowedHost(host: String): Boolean {
      val h = host.trim('[', ']').lowercase()
      if (h == "localhost" || h == "::1" || h == "0.0.0.0") return true
      if (h.startsWith("127.") || h.startsWith("169.254.")) return true
      if (h.endsWith(".local") || h.endsWith(".localhost")) return true
      return false
    }
  }
}

object Amf0Encoder {
  private const val TYPE_NUMBER = 0x00
  private const val TYPE_BOOLEAN = 0x01
  private const val TYPE_STRING = 0x02
  private const val TYPE_OBJECT = 0x03
  private const val TYPE_NULL = 0x05
  private const val TYPE_ECMA_ARRAY = 0x08
  private const val TYPE_OBJECT_END = 0x09
  private const val MAX_AMF_STRING_BYTES = 65_535

  fun writeNumber(out: DataOutputStream, value: Double) {
    out.writeByte(TYPE_NUMBER)
    out.writeDouble(value)
  }

  fun writeBoolean(out: DataOutputStream, value: Boolean) {
    out.writeByte(TYPE_BOOLEAN)
    out.writeByte(if (value) 1 else 0)
  }

  fun writeString(out: DataOutputStream, value: String) {
    val bytes = value.toByteArray(Charsets.UTF_8)
    require(bytes.size <= MAX_AMF_STRING_BYTES) { "AMF0 string exceeds 65535 bytes" }
    out.writeByte(TYPE_STRING)
    out.writeShort(bytes.size)
    out.write(bytes)
  }

  fun writeNull(out: DataOutputStream) {
    out.writeByte(TYPE_NULL)
  }

  fun writeObject(out: DataOutputStream, properties: Map<String, Any?>) {
    out.writeByte(TYPE_OBJECT)
    for ((key, value) in properties) {
      writeRawKey(out, key)
      writeValue(out, value)
    }
    out.writeShort(0)
    out.writeByte(TYPE_OBJECT_END)
  }

  fun writeEcmaArray(out: DataOutputStream, properties: Map<String, Any?>) {
    out.writeByte(TYPE_ECMA_ARRAY)
    out.writeInt(properties.size)
    for ((key, value) in properties) {
      writeRawKey(out, key)
      writeValue(out, value)
    }
    out.writeShort(0)
    out.writeByte(TYPE_OBJECT_END)
  }

  private fun writeRawKey(out: DataOutputStream, key: String) {
    val bytes = key.toByteArray(Charsets.UTF_8)
    require(bytes.size <= MAX_AMF_STRING_BYTES) { "AMF0 object key exceeds 65535 bytes" }
    out.writeShort(bytes.size)
    out.write(bytes)
  }

  private fun writeValue(out: DataOutputStream, value: Any?) {
    when (value) {
      null -> writeNull(out)
      is String -> writeString(out, value)
      is Number -> writeNumber(out, value.toDouble())
      is Boolean -> writeBoolean(out, value)
      else -> writeString(out, value.toString())
    }
  }

  fun buildCommand(block: (DataOutputStream) -> Unit): ByteArray {
    val baos = ByteArrayOutputStream(256)
    DataOutputStream(baos).use { block(it) }
    return baos.toByteArray()
  }

  fun extractFirstString(payload: ByteArray): String? {
    if (payload.size < 4 || payload[0].toInt() != TYPE_STRING) return null
    val len = ((payload[1].toInt() and 0xFF) shl 8) or (payload[2].toInt() and 0xFF)
    if (3 + len > payload.size) return null
    return String(payload, 3, len, Charsets.UTF_8)
  }

  /**
   * Extracts the numeric stream ID from a createStream `_result` AMF0 response if present.
   * Format: String("_result") + Number(txId) + Null + Number(streamId)
   */
  fun extractStreamIdFromResult(payload: ByteArray): Double? {
    if (payload.size < 4 || payload[0].toInt() != TYPE_STRING) return null
    val cmdLen = ((payload[1].toInt() and 0xFF) shl 8) or (payload[2].toInt() and 0xFF)
    var pos = 3 + cmdLen
    if (pos + 9 + 1 + 9 > payload.size) return null
    if (payload[pos].toInt() != TYPE_NUMBER) return null
    pos += 9 // txId
    if (payload[pos].toInt() != TYPE_NULL) return null
    pos += 1
    if (payload[pos].toInt() != TYPE_NUMBER) return null
    pos += 1
    val id = ByteBuffer.wrap(payload, pos, 8).order(ByteOrder.BIG_ENDIAN).double
    return if (id.isFinite() && id >= 1.0 && id <= 65535.0) id else null
  }
}
