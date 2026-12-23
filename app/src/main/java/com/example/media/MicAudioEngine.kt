package com.example.media

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lightweight External Microphone capture engine.
 * - Remains completely idle (zero threads, zero AudioRecord allocations) when OFF (default).
 * - Exits cleanly if Android revokes or preempts the mic (e.g. during a WhatsApp call).
 */
class MicAudioEngine {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var captureJob: Job? = null
  private val running = AtomicBoolean(false)

  private val _isMicActive = MutableStateFlow(false)
  val isMicActive: StateFlow<Boolean> = _isMicActive.asStateFlow()

  private val _micLevel = MutableStateFlow(0f)
  val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

  @Volatile var micGain: Float = 1.0f
  @Volatile var monitorEnabled: Boolean = false

  private val pcmListeners = CopyOnWriteArrayList<(ShortArray, Int) -> Unit>()

  fun addPcmListener(listener: (ShortArray, Int) -> Unit) {
    pcmListeners.addIfAbsent(listener)
  }

  fun removePcmListener(listener: (ShortArray, Int) -> Unit) {
    pcmListeners.remove(listener)
  }

  @SuppressLint("MissingPermission")
  fun start(): Boolean {
    if (running.get()) return true

    val minBuf =
      AudioRecord.getMinBufferSize(
        SAMPLE_RATE,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
      )
    if (minBuf <= 0) return false

    val bufferSize = maxOf(minBuf * 2, FRAME_SAMPLES * 4)
    val recorder =
      try {
        AudioRecord(
          MediaRecorder.AudioSource.VOICE_COMMUNICATION,
          SAMPLE_RATE,
          AudioFormat.CHANNEL_IN_MONO,
          AudioFormat.ENCODING_PCM_16BIT,
          bufferSize,
        )
      } catch (_: SecurityException) {
        return false
      } catch (_: IllegalArgumentException) {
        return false
      }

    if (recorder.state != AudioRecord.STATE_INITIALIZED) {
      recorder.release()
      return false
    }

    running.set(true)
    _isMicActive.value = true

    captureJob =
      scope.launch {
        var aec: AcousticEchoCanceler? = null
        var ns: NoiseSuppressor? = null
        var monitorTrack: AudioTrack? = null

        try {
          val sessionId = recorder.audioSessionId
          if (AcousticEchoCanceler.isAvailable()) {
            aec = runCatching { AcousticEchoCanceler.create(sessionId)?.apply { enabled = true } }.getOrNull()
          }
          if (NoiseSuppressor.isAvailable()) {
            ns = runCatching { NoiseSuppressor.create(sessionId)?.apply { enabled = true } }.getOrNull()
          }

          recorder.startRecording()
          val samples = ShortArray(FRAME_SAMPLES)
          var lastUiEmitNs = 0L
          var consecutiveErrors = 0

          while (isActive && running.get()) {
            val read = recorder.read(samples, 0, samples.size)
            if (read < 0) {
              consecutiveErrors++
              if (consecutiveErrors >= 10) break
              continue
            }
            if (read == 0) continue
            consecutiveErrors = 0

            val gain = micGain.coerceIn(0f, 1.5f)
            var peak = 0
            for (i in 0 until read) {
              val scaled =
                (samples[i] * gain)
                  .roundToInt()
                  .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
              samples[i] = scaled.toShort()
              val absSample = abs(scaled)
              if (absSample > peak) peak = absSample
            }

            if (pcmListeners.isNotEmpty()) {
              pcmListeners.forEach { it(samples, read) }
            }

            if (monitorEnabled) {
              if (monitorTrack == null) {
                monitorTrack = createMonitorTrack(bufferSize)
                monitorTrack?.play()
              }
              monitorTrack?.write(samples, 0, read)
            } else if (monitorTrack != null) {
              runCatching {
                monitorTrack.pause()
                monitorTrack.flush()
                monitorTrack.release()
              }
              monitorTrack = null
            }

            val nowNs = System.nanoTime()
            if (nowNs - lastUiEmitNs >= 80_000_000L) {
              _micLevel.value = (peak / 32767f).coerceIn(0f, 1f)
              lastUiEmitNs = nowNs
            }
          }
        } finally {
          runCatching { recorder.stop() }
          runCatching { recorder.release() }
          runCatching { aec?.release() }
          runCatching { ns?.release() }
          runCatching {
            monitorTrack?.stop()
            monitorTrack?.release()
          }
          running.set(false)
          _isMicActive.value = false
          _micLevel.value = 0f
        }
      }

    return true
  }

  fun stop() {
    running.set(false)
    captureJob?.cancel()
    captureJob = null
    _isMicActive.value = false
    _micLevel.value = 0f
  }

  private fun createMonitorTrack(bufferSize: Int): AudioTrack? {
    val outMin =
      AudioTrack.getMinBufferSize(
        SAMPLE_RATE,
        AudioFormat.CHANNEL_OUT_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
      )
    if (outMin <= 0) return null
    return runCatching {
        AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
              .build()
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setSampleRate(SAMPLE_RATE)
              .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .build()
          )
          .setBufferSizeInBytes(maxOf(outMin, bufferSize))
          .setTransferMode(AudioTrack.MODE_STREAM)
          .build()
      }
      .getOrNull()
  }

  companion object {
    const val SAMPLE_RATE = 44100
    const val FRAME_SAMPLES = 1024
  }
}
