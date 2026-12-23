package com.example.rtmp

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Lightweight, hardened RTMP/RTMPS publisher client written in pure Kotlin.
 * - Verifies TLS hostname on rtmps:// connections.
 * - Uses SecureRandom for handshake entropy.
 * - Enforces strict inbound chunk and message size bounds to prevent infinite loops or OOM.
 */
class RtmpClient {

  private var socket: Socket? = null
  private var input: DataInputStream? = null
  private var output: DataOutputStream? = null
  private val writeLock = Any()
  private val secureRandom = SecureRandom()

  private var outChunkSize = 4096
  private var inChunkSize = 128
  private var streamId = 1.0
  private val bytesSentCounter = AtomicLong(0L)

  val bytesSent: Long
    get() = bytesSentCounter.get()

  @Volatile
  var isConnected: Boolean = false
    private set

  fun connectAndPublish(
    endpoint: RtmpEndpoint,
    width: Int,
    height: Int,
    fps: Int,
    videoBitrateKbps: Int,
  ) {
    close()
    bytesSentCounter.set(0L)
    inChunkSize = 128
    streamId = 1.0

    val sock: Socket =
      if (endpoint.useTls) {
        val ssl = SSLSocketFactory.getDefault().createSocket() as SSLSocket
        ssl.connect(InetSocketAddress(endpoint.host, endpoint.port), CONNECT_TIMEOUT_MS)
        ssl.soTimeout = HANDSHAKE_TIMEOUT_MS
        ssl.startHandshake()
        val verified =
          HttpsURLConnection.getDefaultHostnameVerifier().verify(endpoint.host, ssl.session)
        if (!verified) {
          runCatching { ssl.close() }
          throw IOException("TLS certificate hostname mismatch for ${endpoint.host}")
        }
        ssl
      } else {
        Socket().apply {
          connect(InetSocketAddress(endpoint.host, endpoint.port), CONNECT_TIMEOUT_MS)
        }
      }

    sock.tcpNoDelay = true
    sock.soTimeout = HANDSHAKE_TIMEOUT_MS

    synchronized(writeLock) {
      socket = sock
      input = DataInputStream(BufferedInputStream(sock.getInputStream(), 16_384))
      output = DataOutputStream(BufferedOutputStream(sock.getOutputStream(), 32_768))
    }

    performHandshake()
    sendSetChunkSize(outChunkSize)

    // 1. connect
    val connectPayload =
      Amf0Encoder.buildCommand { dos ->
        Amf0Encoder.writeString(dos, "connect")
        Amf0Encoder.writeNumber(dos, 1.0)
        Amf0Encoder.writeObject(
          dos,
          linkedMapOf(
            "app" to endpoint.app,
            "flashVer" to "FMLE/3.0 (compatible; LoopCast)",
            "tcUrl" to endpoint.tcUrl,
            "fpad" to false,
            "capabilities" to 15.0,
            "audioCodecs" to 1024.0,
            "videoCodecs" to 128.0,
            "videoFunction" to 1.0,
          ),
        )
      }
    writeMessage(csid = 3, timestamp = 0, typeId = MSG_AMF0_CMD, streamId = 0, payload = connectPayload)
    drainControlUntilAck(expectedMinMessages = 1, parseCreateStream = false)

    // 2. releaseStream & FCPublish
    val releasePayload =
      Amf0Encoder.buildCommand { dos ->
        Amf0Encoder.writeString(dos, "releaseStream")
        Amf0Encoder.writeNumber(dos, 2.0)
        Amf0Encoder.writeNull(dos)
        Amf0Encoder.writeString(dos, endpoint.streamKey)
      }
    writeMessage(csid = 3, timestamp = 0, typeId = MSG_AMF0_CMD, streamId = 0, payload = releasePayload)

    val fcPublishPayload =
      Amf0Encoder.buildCommand { dos ->
        Amf0Encoder.writeString(dos, "FCPublish")
        Amf0Encoder.writeNumber(dos, 3.0)
        Amf0Encoder.writeNull(dos)
        Amf0Encoder.writeString(dos, endpoint.streamKey)
      }
    writeMessage(csid = 3, timestamp = 0, typeId = MSG_AMF0_CMD, streamId = 0, payload = fcPublishPayload)

    // 3. createStream
    val createStreamPayload =
      Amf0Encoder.buildCommand { dos ->
        Amf0Encoder.writeString(dos, "createStream")
        Amf0Encoder.writeNumber(dos, 4.0)
        Amf0Encoder.writeNull(dos)
      }
    writeMessage(csid = 3, timestamp = 0, typeId = MSG_AMF0_CMD, streamId = 0, payload = createStreamPayload)
    drainControlUntilAck(expectedMinMessages = 1, parseCreateStream = true)

    // 4. publish
    val publishPayload =
      Amf0Encoder.buildCommand { dos ->
        Amf0Encoder.writeString(dos, "publish")
        Amf0Encoder.writeNumber(dos, 5.0)
        Amf0Encoder.writeNull(dos)
        Amf0Encoder.writeString(dos, endpoint.streamKey)
        Amf0Encoder.writeString(dos, "live")
      }
    writeMessage(
      csid = 8,
      timestamp = 0,
      typeId = MSG_AMF0_CMD,
      streamId = streamId.toInt(),
      payload = publishPayload,
    )
    drainControlUntilAck(expectedMinMessages = 1, parseCreateStream = false)

    // 5. @setDataFrame onMetaData
    val metadataPayload =
      Amf0Encoder.buildCommand { dos ->
        Amf0Encoder.writeString(dos, "@setDataFrame")
        Amf0Encoder.writeString(dos, "onMetaData")
        Amf0Encoder.writeEcmaArray(
          dos,
          linkedMapOf(
            "width" to width.toDouble(),
            "height" to height.toDouble(),
            "framerate" to fps.toDouble(),
            "videocodecid" to 7.0,
            "videodatarate" to videoBitrateKbps.toDouble(),
            "audiocodecid" to 10.0,
            "audiodatarate" to 128.0,
            "audiosamplerate" to 44100.0,
            "audiosamplesize" to 16.0,
            "stereo" to true,
          ),
        )
      }
    writeMessage(
      csid = 4,
      timestamp = 0,
      typeId = MSG_AMF0_DATA,
      streamId = streamId.toInt(),
      payload = metadataPayload,
    )

    sock.soTimeout = STREAM_TIMEOUT_MS
    isConnected = true
  }

  fun sendVideo(timestampMs: Int, payload: ByteArray) {
    if (!isConnected) return
    writeMessage(
      csid = 6,
      timestamp = timestampMs.coerceAtLeast(0),
      typeId = MSG_VIDEO,
      streamId = streamId.toInt(),
      payload = payload,
    )
  }

  fun sendAudio(timestampMs: Int, payload: ByteArray) {
    if (!isConnected) return
    writeMessage(
      csid = 4,
      timestamp = timestampMs.coerceAtLeast(0),
      typeId = MSG_AUDIO,
      streamId = streamId.toInt(),
      payload = payload,
    )
  }

  fun close() {
    isConnected = false
    synchronized(writeLock) {
      runCatching { output?.close() }
      runCatching { input?.close() }
      runCatching { socket?.close() }
      output = null
      input = null
      socket = null
    }
  }

  private fun performHandshake() {
    val inp = input ?: throw IOException("No input stream")
    val c1 = ByteArray(1536)
    secureRandom.nextBytes(c1)
    for (i in 0 until 8) c1[i] = 0

    synchronized(writeLock) {
      val out = output ?: throw IOException("No output stream")
      out.writeByte(0x03)
      out.write(c1)
      out.flush()
    }

    val s0 = inp.readByte().toInt()
    if (s0 != 0x03) throw IOException("Unsupported RTMP protocol version")
    val s1 = ByteArray(1536)
    inp.readFully(s1)
    val s2 = ByteArray(1536)
    inp.readFully(s2)

    synchronized(writeLock) {
      val out = output ?: throw IOException("No output stream")
      out.write(s1)
      out.flush()
    }
    bytesSentCounter.addAndGet((1 + 1536 + 1536).toLong())
  }

  private fun sendSetChunkSize(size: Int) {
    val bounded = size.coerceIn(128, MAX_CHUNK_SIZE)
    val payload =
      byteArrayOf(
        ((bounded shr 24) and 0x7F).toByte(),
        ((bounded shr 16) and 0xFF).toByte(),
        ((bounded shr 8) and 0xFF).toByte(),
        (bounded and 0xFF).toByte(),
      )
    writeMessage(csid = 2, timestamp = 0, typeId = MSG_SET_CHUNK_SIZE, streamId = 0, payload = payload)
  }

  private fun writeMessage(
    csid: Int,
    timestamp: Int,
    typeId: Int,
    streamId: Int,
    payload: ByteArray,
  ) {
    synchronized(writeLock) {
      val out = output ?: throw IOException("Connection closed")
      val len = payload.size
      val ts = timestamp.coerceAtLeast(0)
      val extTs = ts >= 0xFFFFFF
      val headerTs = if (extTs) 0xFFFFFF else ts

      // Type 0 chunk header (12 bytes total with basic header)
      out.writeByte(csid and 0x3F)
      out.writeByte((headerTs shr 16) and 0xFF)
      out.writeByte((headerTs shr 8) and 0xFF)
      out.writeByte(headerTs and 0xFF)
      out.writeByte((len shr 16) and 0xFF)
      out.writeByte((len shr 8) and 0xFF)
      out.writeByte(len and 0xFF)
      out.writeByte(typeId and 0xFF)
      out.writeByte(streamId and 0xFF)
      out.writeByte((streamId shr 8) and 0xFF)
      out.writeByte((streamId shr 16) and 0xFF)
      out.writeByte((streamId shr 24) and 0xFF)

      if (extTs) out.writeInt(ts)

      var offset = 0
      var headerBytes = 12 + if (extTs) 4 else 0
      while (offset < len) {
        if (offset > 0) {
          out.writeByte(0xC0 or (csid and 0x3F))
          headerBytes++
          if (extTs) {
            out.writeInt(ts)
            headerBytes += 4
          }
        }
        val toWrite = minOf(outChunkSize, len - offset)
        out.write(payload, offset, toWrite)
        offset += toWrite
      }
      out.flush()
      bytesSentCounter.addAndGet((headerBytes + len).toLong())
    }
  }

  private fun drainControlUntilAck(expectedMinMessages: Int, parseCreateStream: Boolean) {
    val inp = input ?: return
    var received = 0
    val prevChunkHeaderLen = hashMapOf<Int, Int>()
    val prevMsgType = hashMapOf<Int, Int>()

    repeat(16) {
      if (received >= expectedMinMessages && inp.available() <= 0) return
      val firstByte =
        try {
          inp.readUnsignedByte()
        } catch (_: EOFException) {
          throw IOException("RTMP server closed the connection")
        }

      val fmt = (firstByte shr 6) and 0x03
      var csid = firstByte and 0x3F
      if (csid == 0) {
        csid = inp.readUnsignedByte() + 64
      } else if (csid == 1) {
        val b0 = inp.readUnsignedByte()
        val b1 = inp.readUnsignedByte()
        csid = (b1 shl 8) + b0 + 64
      }

      when (fmt) {
        0 -> {
          val ts = read24(inp)
          val msgLen = read24(inp)
          val msgType = inp.readUnsignedByte()
          inp.readInt()
          if (ts == 0xFFFFFF) inp.readInt()
          prevChunkHeaderLen[csid] = msgLen
          prevMsgType[csid] = msgType
          readAndHandleChunkBody(inp, msgLen, msgType, parseCreateStream)
        }
        1 -> {
          val ts = read24(inp)
          val msgLen = read24(inp)
          val msgType = inp.readUnsignedByte()
          if (ts == 0xFFFFFF) inp.readInt()
          prevChunkHeaderLen[csid] = msgLen
          prevMsgType[csid] = msgType
          readAndHandleChunkBody(inp, msgLen, msgType, parseCreateStream)
        }
        2 -> {
          val ts = read24(inp)
          if (ts == 0xFFFFFF) inp.readInt()
          readAndHandleChunkBody(
            inp,
            prevChunkHeaderLen[csid] ?: 0,
            prevMsgType[csid] ?: 0,
            parseCreateStream,
          )
        }
        else -> {
          readAndHandleChunkBody(
            inp,
            prevChunkHeaderLen[csid] ?: 0,
            prevMsgType[csid] ?: 0,
            parseCreateStream,
          )
        }
      }
      received++
      if (received >= expectedMinMessages && inp.available() <= 0) return
    }
  }

  private fun readAndHandleChunkBody(
    inp: DataInputStream,
    totalLen: Int,
    msgType: Int,
    parseCreateStream: Boolean,
  ) {
    if (totalLen <= 0) return
    if (totalLen > MAX_INBOUND_MESSAGE_BYTES) {
      throw IOException("RTMP server sent oversized control message")
    }
    val buf = ByteArray(totalLen)
    var read = 0
    while (read < totalLen) {
      val chunk = minOf(inChunkSize.coerceIn(1, MAX_CHUNK_SIZE), totalLen - read)
      inp.readFully(buf, read, chunk)
      read += chunk
      if (read < totalLen) {
        val cont = inp.readUnsignedByte()
        if ((cont and 0xC0) != 0xC0) {
          throw IOException("Unexpected RTMP chunk framing")
        }
      }
    }

    when (msgType) {
      MSG_SET_CHUNK_SIZE -> {
        if (buf.size >= 4) {
          val parsed =
            ((buf[0].toInt() and 0x7F) shl 24) or
              ((buf[1].toInt() and 0xFF) shl 16) or
              ((buf[2].toInt() and 0xFF) shl 8) or
              (buf[3].toInt() and 0xFF)
          if (parsed !in 1..MAX_CHUNK_SIZE) {
            throw IOException("RTMP server requested invalid chunk size")
          }
          inChunkSize = parsed
        }
      }
      MSG_USER_CONTROL -> {
        if (buf.size >= 6) {
          val eventType = ((buf[0].toInt() and 0xFF) shl 8) or (buf[1].toInt() and 0xFF)
          if (eventType == 6) {
            val pong = buf.copyOfRange(0, 6).apply {
              this[0] = 0
              this[1] = 7
            }
            writeMessage(csid = 2, timestamp = 0, typeId = MSG_USER_CONTROL, streamId = 0, payload = pong)
          }
        }
      }
      MSG_AMF0_CMD -> {
        val cmdName = Amf0Encoder.extractFirstString(buf)
        if (cmdName == "_error") {
          throw IOException("RTMP server rejected stream credentials")
        }
        if (parseCreateStream && cmdName == "_result") {
          Amf0Encoder.extractStreamIdFromResult(buf)?.let { id -> streamId = id }
        }
      }
    }
  }

  private fun read24(inp: DataInputStream): Int {
    val b0 = inp.readUnsignedByte()
    val b1 = inp.readUnsignedByte()
    val b2 = inp.readUnsignedByte()
    return (b0 shl 16) or (b1 shl 8) or b2
  }

  companion object {
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val HANDSHAKE_TIMEOUT_MS = 10_000
    private const val STREAM_TIMEOUT_MS = 6_000
    private const val MAX_CHUNK_SIZE = 65_536
    private const val MAX_INBOUND_MESSAGE_BYTES = 262_144

    private const val MSG_SET_CHUNK_SIZE = 1
    private const val MSG_USER_CONTROL = 4
    private const val MSG_AUDIO = 8
    private const val MSG_VIDEO = 9
    private const val MSG_AMF0_DATA = 18
    private const val MSG_AMF0_CMD = 20
  }
}
