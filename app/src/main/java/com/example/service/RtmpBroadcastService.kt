package com.example.service

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.IntentCompat
import com.example.LoopCastApp
import com.example.MainActivity
import com.example.R
import com.example.data.BroadcastState
import com.example.data.RtmpConfig
import com.example.data.StreamPreset
import com.example.rtmp.FlvPacketizer
import com.example.rtmp.RtmpClient
import com.example.rtmp.RtmpEndpoint
import java.nio.ByteBuffer
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground MediaProjection service that hardware-encodes the 9:16 screen loop (H.264)
 * and mixed app/songs + optional mic audio (AAC) to TikTok RTMP/RTMPS.
 * Includes mandatory Android 14+ MediaProjection.Callback registration and WakeLock support.
 */
class RtmpBroadcastService : Service() {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val mainHandler = Handler(Looper.getMainLooper())
  private val streaming = AtomicBoolean(false)
  private var streamJob: Job? = null
  private var wakeLock: PowerManager.WakeLock? = null

  private var mediaProjection: MediaProjection? = null
  private var projectionCallback: MediaProjection.Callback? = null
  private var virtualDisplay: VirtualDisplay? = null
  private var videoEncoder: MediaCodec? = null
  private var audioEncoder: MediaCodec? = null
  private var playbackCapture: AudioRecord? = null
  private var rtmpClient: RtmpClient? = null

  private val micQueue = ArrayBlockingQueue<ShortArray>(32)
  private val micListener: (ShortArray, Int) -> Unit = { samples, len ->
    if (streaming.get()) {
      micQueue.offer(samples.copyOf(len))
    }
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP -> {
        stopBroadcast()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
      }
      ACTION_START -> {
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
        val data = IntentCompat.getParcelableExtra(intent, EXTRA_RESULT_DATA, Intent::class.java)
        val serverUrl = intent.getStringExtra(EXTRA_SERVER_URL).orEmpty()
        val streamKey = intent.getStringExtra(EXTRA_STREAM_KEY).orEmpty()
        val presetName = intent.getStringExtra(EXTRA_PRESET).orEmpty()
        val preset =
          runCatching { StreamPreset.valueOf(presetName) }.getOrDefault(StreamPreset.HD_720P)

        if (resultCode != Activity.RESULT_OK || data == null) {
          _broadcastState.value =
            BroadcastState.Error("Screen capture permission was not granted.")
          stopSelf()
          return START_NOT_STICKY
        }

        startAsForeground("Connecting to stream server...")
        startBroadcast(resultCode, data, RtmpConfig(serverUrl, streamKey, preset))
      }
    }
    return START_NOT_STICKY
  }

  override fun onDestroy() {
    stopBroadcast()
    scope.cancel()
    super.onDestroy()
  }

  private fun startAsForeground(statusText: String) {
    val notification = buildNotification(statusText)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      ServiceCompat.startForeground(
        this,
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
  }

  private fun startBroadcast(resultCode: Int, data: Intent, config: RtmpConfig) {
    stopBroadcast()
    val endpointResult = RtmpEndpoint.parse(config.serverUrl, config.streamKey)
    if (endpointResult.isFailure) {
      _broadcastState.value =
        BroadcastState.Error(endpointResult.exceptionOrNull()?.message ?: "Invalid RTMP details")
      ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
      stopSelf()
      return
    }
    val endpoint = endpointResult.getOrThrow()

    _broadcastState.value = BroadcastState.Connecting
    streaming.set(true)
    acquireWakeLock()

    val app = application as LoopCastApp
    app.micAudioEngine.addPcmListener(micListener)

    streamJob =
      scope.launch {
        try {
          val projectionManager = getSystemService(MediaProjectionManager::class.java)
          val projection =
            projectionManager?.getMediaProjection(resultCode, data)
              ?: throw IllegalStateException("Could not initialize screen capture")
          mediaProjection = projection

          // Required on Android 14+ before createVirtualDisplay()
          val callback =
            object : MediaProjection.Callback() {
              override fun onStop() {
                if (streaming.get()) {
                  _broadcastState.value = BroadcastState.Idle
                  stopBroadcast()
                  ServiceCompat.stopForeground(
                    this@RtmpBroadcastService,
                    ServiceCompat.STOP_FOREGROUND_REMOVE,
                  )
                  stopSelf()
                }
              }
            }
          projectionCallback = callback
          projection.registerCallback(callback, mainHandler)

          val client = RtmpClient()
          rtmpClient = client
          client.connectAndPublish(
            endpoint = endpoint,
            width = config.preset.width,
            height = config.preset.height,
            fps = config.preset.fps,
            videoBitrateKbps = config.preset.videoBitrateKbps,
          )

          val vCodec = createVideoEncoder(config.preset)
          videoEncoder = vCodec
          val inputSurface = vCodec.createInputSurface()
          vCodec.start()

          val density = resources.displayMetrics.densityDpi
          virtualDisplay =
            projection.createVirtualDisplay(
              "LoopCastRTMP",
              config.preset.width,
              config.preset.height,
              density,
              DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
              inputSurface,
              null,
              null,
            )

          val aCodec = createAudioEncoder()
          audioEncoder = aCodec
          aCodec.start()

          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            playbackCapture = createPlaybackCapture(projection)
            playbackCapture?.startRecording()
          }

          val startedWallMs = System.currentTimeMillis()
          val startedMonoMs = SystemClock.elapsedRealtime()
          updateNotification("Live (${config.preset.label})")
          _broadcastState.value =
            BroadcastState.Live(
              startedAtMs = startedWallMs,
              bitrateKbps = config.preset.videoBitrateKbps,
              fps = config.preset.fps,
              bytesSent = client.bytesSent,
            )

          val videoJob = launch { drainVideoEncoder(vCodec, client, startedMonoMs) }
          val audioJob = launch { feedAndDrainAudio(aCodec, client, startedMonoMs) }
          val statsJob =
            launch {
              while (isActive && streaming.get()) {
                delay(1000L)
                _broadcastState.value =
                  BroadcastState.Live(
                    startedAtMs = startedWallMs,
                    bitrateKbps = config.preset.videoBitrateKbps,
                    fps = config.preset.fps,
                    bytesSent = client.bytesSent,
                  )
              }
            }

          videoJob.join()
          audioJob.cancel()
          statsJob.cancel()
        } catch (t: Throwable) {
          if (streaming.get()) {
            _broadcastState.value =
              BroadcastState.Error(t.message ?: "Stream disconnected unexpectedly")
          }
        } finally {
          cleanupResources()
          if (_broadcastState.value !is BroadcastState.Error) {
            _broadcastState.value = BroadcastState.Idle
          }
          ServiceCompat.stopForeground(
            this@RtmpBroadcastService,
            ServiceCompat.STOP_FOREGROUND_REMOVE,
          )
          stopSelf()
        }
      }
  }

  private fun stopBroadcast() {
    streaming.set(false)
    streamJob?.cancel()
    streamJob = null
    cleanupResources()
    if (_broadcastState.value !is BroadcastState.Error) {
      _broadcastState.value = BroadcastState.Idle
    }
  }

  private fun cleanupResources() {
    val app = application as LoopCastApp
    app.micAudioEngine.removePcmListener(micListener)
    micQueue.clear()

    runCatching { playbackCapture?.stop() }
    runCatching { playbackCapture?.release() }
    playbackCapture = null

    runCatching { virtualDisplay?.release() }
    virtualDisplay = null

    runCatching { videoEncoder?.stop() }
    runCatching { videoEncoder?.release() }
    videoEncoder = null

    runCatching { audioEncoder?.stop() }
    runCatching { audioEncoder?.release() }
    audioEncoder = null

    projectionCallback?.let { cb ->
      runCatching { mediaProjection?.unregisterCallback(cb) }
    }
    projectionCallback = null

    runCatching { mediaProjection?.stop() }
    mediaProjection = null

    runCatching { rtmpClient?.close() }
    rtmpClient = null

    releaseWakeLock()
  }

  private fun acquireWakeLock() {
    if (wakeLock == null) {
      val pm = getSystemService(PowerManager::class.java)
      wakeLock =
        pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LoopCast::RtmpWakeLock")?.apply {
          setReferenceCounted(false)
        }
    }
    if (wakeLock?.isHeld == false) {
      wakeLock?.acquire(6 * 60 * 60 * 1000L)
    }
  }

  private fun releaseWakeLock() {
    runCatching {
      if (wakeLock?.isHeld == true) wakeLock?.release()
    }
    wakeLock = null
  }

  private fun createVideoEncoder(preset: StreamPreset): MediaCodec {
    val format =
      MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, preset.width, preset.height)
        .apply {
          setInteger(
            MediaFormat.KEY_COLOR_FORMAT,
            MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface,
          )
          setInteger(MediaFormat.KEY_BIT_RATE, preset.videoBitrateKbps * 1000)
          setInteger(MediaFormat.KEY_FRAME_RATE, preset.fps)
          setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
        }
    return MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
      configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
    }
  }

  private fun createAudioEncoder(): MediaCodec {
    val format =
      MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, 44100, 2).apply {
        setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
        setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
        setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
      }
    return MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
      configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
    }
  }

  @SuppressLint("MissingPermission")
  private fun createPlaybackCapture(projection: MediaProjection): AudioRecord? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    return runCatching {
        val captureConfig =
          AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .build()
        val audioFormat =
          AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(44100)
            .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
            .build()
        val minBuf =
          AudioRecord.getMinBufferSize(
            44100,
            AudioFormat.CHANNEL_IN_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
          )
        AudioRecord.Builder()
          .setAudioFormat(audioFormat)
          .setBufferSizeInBytes(maxOf(minBuf * 2, 8192))
          .setAudioPlaybackCaptureConfig(captureConfig)
          .build()
      }
      .getOrNull()
  }

  private fun drainVideoEncoder(codec: MediaCodec, client: RtmpClient, startedMonoMs: Long) {
    val info = MediaCodec.BufferInfo()
    var sentSequenceHeader = false
    var sps: ByteArray? = null
    var pps: ByteArray? = null
    var lastSyncRequestMs = startedMonoMs

    while (streaming.get()) {
      val nowMono = SystemClock.elapsedRealtime()
      if (nowMono - lastSyncRequestMs >= 4_000L) {
        val params = Bundle().apply { putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0) }
        runCatching { codec.setParameters(params) }
        lastSyncRequestMs = nowMono
      }

      val outIdx = codec.dequeueOutputBuffer(info, 25_000L)
      if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
        val fmt = codec.outputFormat
        val csd0 = fmt.getByteBuffer("csd-0")
        val csd1 = fmt.getByteBuffer("csd-1")
        if (csd0 != null && csd1 != null) {
          val spsBytes = readRemaining(csd0)
          val ppsBytes = readRemaining(csd1)
          val parsedSps = FlvPacketizer.splitAnnexBNalus(spsBytes).firstOrNull() ?: spsBytes
          val parsedPps = FlvPacketizer.splitAnnexBNalus(ppsBytes).firstOrNull() ?: ppsBytes
          sps = parsedSps
          pps = parsedPps
          client.sendVideo(0, FlvPacketizer.buildAvcSequenceHeader(parsedSps, parsedPps))
          sentSequenceHeader = true
        }
      } else if (outIdx >= 0) {
        val buf = codec.getOutputBuffer(outIdx)
        if (buf != null && info.size > 0) {
          buf.position(info.offset)
          buf.limit(info.offset + info.size)
          val raw = ByteArray(info.size)
          buf.get(raw)
          val nalus = FlvPacketizer.splitAnnexBNalus(raw)

          if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
            nalus.forEach { nalu ->
              if (nalu.isNotEmpty()) {
                when (nalu[0].toInt() and 0x1F) {
                  7 -> sps = nalu
                  8 -> pps = nalu
                }
              }
            }
            val currentSps = sps
            val currentPps = pps
            if (!sentSequenceHeader && currentSps != null && currentPps != null) {
              client.sendVideo(0, FlvPacketizer.buildAvcSequenceHeader(currentSps, currentPps))
              sentSequenceHeader = true
            }
          } else if (sentSequenceHeader) {
            val isKey = (info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0
            val ts = (SystemClock.elapsedRealtime() - startedMonoMs).toInt().coerceAtLeast(0)
            FlvPacketizer.buildAvcVideoTag(nalus, isKey)?.let { tag ->
              client.sendVideo(ts, tag)
            }
          }
        }
        codec.releaseOutputBuffer(outIdx, false)
      }
    }
  }

  private fun feedAndDrainAudio(codec: MediaCodec, client: RtmpClient, startedMonoMs: Long) {
    val info = MediaCodec.BufferInfo()
    var sentAudioHeader = false
    val stereoShorts = ShortArray(2048) // 1024 stereo frames
    val pcmBytes = ByteArray(stereoShorts.size * 2)

    while (streaming.get()) {
      val inIdx = codec.dequeueInputBuffer(10_000L)
      if (inIdx >= 0) {
        val inBuf = codec.getInputBuffer(inIdx)
        if (inBuf != null) {
          stereoShorts.fill(0)
          val capture = playbackCapture
          if (capture != null && capture.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
            val read = capture.read(stereoShorts, 0, stereoShorts.size)
            if (read <= 0) stereoShorts.fill(0)
          }

          val micSamples = micQueue.poll()
          if (micSamples != null) {
            val frames = minOf(micSamples.size, stereoShorts.size / 2)
            for (i in 0 until frames) {
              val m = micSamples[i].toInt()
              val l =
                (stereoShorts[i * 2].toInt() + m)
                  .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
              val r =
                (stereoShorts[i * 2 + 1].toInt() + m)
                  .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
              stereoShorts[i * 2] = l.toShort()
              stereoShorts[i * 2 + 1] = r.toShort()
            }
          }

          for (i in stereoShorts.indices) {
            val s = stereoShorts[i].toInt()
            pcmBytes[i * 2] = (s and 0xFF).toByte()
            pcmBytes[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
          }

          inBuf.clear()
          val bytesToCopy = minOf(inBuf.remaining(), pcmBytes.size)
          inBuf.put(pcmBytes, 0, bytesToCopy)
          val ptsUs = (SystemClock.elapsedRealtime() - startedMonoMs).coerceAtLeast(0L) * 1000L
          codec.queueInputBuffer(inIdx, 0, bytesToCopy, ptsUs, 0)
        }
      }

      var outIdx = codec.dequeueOutputBuffer(info, 0L)
      while (outIdx >= 0) {
        val outBuf = codec.getOutputBuffer(outIdx)
        if (outBuf != null && info.size > 0) {
          outBuf.position(info.offset)
          outBuf.limit(info.offset + info.size)
          val raw = ByteArray(info.size)
          outBuf.get(raw)

          if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
            client.sendAudio(0, FlvPacketizer.buildAacSequenceHeader(raw))
            sentAudioHeader = true
          } else if (sentAudioHeader) {
            val ts = (SystemClock.elapsedRealtime() - startedMonoMs).toInt().coerceAtLeast(0)
            client.sendAudio(ts, FlvPacketizer.buildAacRawTag(raw))
          }
        }
        codec.releaseOutputBuffer(outIdx, false)
        outIdx = codec.dequeueOutputBuffer(info, 0L)
      }
    }
  }

  private fun readRemaining(buffer: ByteBuffer): ByteArray {
    val dup = buffer.duplicate()
    val bytes = ByteArray(dup.remaining())
    dup.get(bytes)
    return bytes
  }

  private fun updateNotification(text: String) {
    val manager = getSystemService(NotificationManager::class.java) ?: return
    manager.notify(NOTIFICATION_ID, buildNotification(text))
  }

  private fun buildNotification(statusText: String): Notification {
    val openIntent =
      PendingIntent.getActivity(
        this,
        10,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )

    val stopAction =
      NotificationCompat.Action(
        android.R.drawable.ic_menu_close_clear_cancel,
        "Stop Live",
        PendingIntent.getService(
          this,
          11,
          Intent(this, RtmpBroadcastService::class.java).setAction(ACTION_STOP),
          PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ),
      )

    return NotificationCompat.Builder(this, LoopCastApp.CHANNEL_STREAM)
      .setSmallIcon(R.drawable.ic_stat_loopcast)
      .setContentTitle("LoopCast RTMP Live")
      .setContentText(statusText)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setSilent(true)
      .setContentIntent(openIntent)
      .addAction(stopAction)
      .build()
  }

  companion object {
    const val NOTIFICATION_ID = 2002
    const val ACTION_START = "com.example.rtmp.START"
    const val ACTION_STOP = "com.example.rtmp.STOP"
    const val EXTRA_RESULT_CODE = "result_code"
    const val EXTRA_RESULT_DATA = "result_data"
    const val EXTRA_SERVER_URL = "server_url"
    const val EXTRA_STREAM_KEY = "stream_key"
    const val EXTRA_PRESET = "preset"

    private val _broadcastState = MutableStateFlow<BroadcastState>(BroadcastState.Idle)
    val broadcastState: StateFlow<BroadcastState> = _broadcastState.asStateFlow()

    fun start(
      context: Context,
      resultCode: Int,
      resultData: Intent,
      config: RtmpConfig,
    ) {
      val intent =
        Intent(context, RtmpBroadcastService::class.java).apply {
          action = ACTION_START
          putExtra(EXTRA_RESULT_CODE, resultCode)
          putExtra(EXTRA_RESULT_DATA, resultData)
          putExtra(EXTRA_SERVER_URL, config.serverUrl)
          putExtra(EXTRA_STREAM_KEY, config.streamKey)
          putExtra(EXTRA_PRESET, config.preset.name)
        }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun stop(context: Context) {
      val intent =
        Intent(context, RtmpBroadcastService::class.java).apply { action = ACTION_STOP }
      runCatching { context.startService(intent) }
    }
  }
}
