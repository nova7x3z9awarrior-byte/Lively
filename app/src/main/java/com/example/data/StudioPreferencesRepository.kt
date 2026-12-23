package com.example.data

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.security.KeystoreSecretBox
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "loopcast_prefs")

data class PersistedStudioData(
  val target: StreamTarget = StreamTarget.TIKTOK,
  val videos: List<MediaTrack> = emptyList(),
  val songs: List<MediaTrack> = emptyList(),
  val videoVolume: Float = 0f,
  val songVolume: Float = 0.85f,
  val micGain: Float = 1.0f,
  val videoScaleMode: VideoScaleMode = VideoScaleMode.FILL_VERTICAL,
  val shuffleVideos: Boolean = false,
  val shuffleSongs: Boolean = false,
  val rtmpConfig: RtmpConfig = RtmpConfig(),
)

class StudioPreferencesRepository(private val context: Context) {

  private object Keys {
    val STREAM_TARGET = stringPreferencesKey("stream_target")
    val VIDEOS_JSON = stringPreferencesKey("videos_json")
    val SONGS_JSON = stringPreferencesKey("songs_json")
    val VIDEO_VOLUME = floatPreferencesKey("video_volume")
    val SONG_VOLUME = floatPreferencesKey("song_volume")
    val MIC_GAIN = floatPreferencesKey("mic_gain")
    val SCALE_MODE = stringPreferencesKey("scale_mode")
    val SHUFFLE_VIDEOS = booleanPreferencesKey("shuffle_videos")
    val SHUFFLE_SONGS = booleanPreferencesKey("shuffle_songs")
    val RTMP_URL = stringPreferencesKey("rtmp_url")
    val RTMP_KEY_ENC = stringPreferencesKey("rtmp_key_enc")
    val RTMP_KEY_LEGACY = stringPreferencesKey("rtmp_key")
    val RTMP_PRESET = stringPreferencesKey("rtmp_preset")
  }

  val studioDataFlow: Flow<PersistedStudioData> =
    context.studioDataStore.data
      .catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
      }
      .map { prefs ->
        val encryptedKey = prefs[Keys.RTMP_KEY_ENC]
        val decryptedKey =
          if (!encryptedKey.isNullOrEmpty()) {
            KeystoreSecretBox.decrypt(encryptedKey)
          } else {
            ""
          }
        PersistedStudioData(
          target =
            runCatching { StreamTarget.valueOf(prefs[Keys.STREAM_TARGET] ?: "") }
              .getOrDefault(StreamTarget.TIKTOK),
          videos = decodeTracks(prefs[Keys.VIDEOS_JSON]),
          songs = decodeTracks(prefs[Keys.SONGS_JSON]),
          videoVolume = (prefs[Keys.VIDEO_VOLUME] ?: 0f).coerceIn(0f, 1f),
          songVolume = (prefs[Keys.SONG_VOLUME] ?: 0.85f).coerceIn(0f, 1f),
          micGain = (prefs[Keys.MIC_GAIN] ?: 1.0f).coerceIn(0f, 1.5f),
          videoScaleMode =
            runCatching { VideoScaleMode.valueOf(prefs[Keys.SCALE_MODE] ?: "") }
              .getOrDefault(VideoScaleMode.FILL_VERTICAL),
          shuffleVideos = prefs[Keys.SHUFFLE_VIDEOS] ?: false,
          shuffleSongs = prefs[Keys.SHUFFLE_SONGS] ?: false,
          rtmpConfig =
            RtmpConfig(
              serverUrl = prefs[Keys.RTMP_URL] ?: "",
              streamKey = decryptedKey,
              preset =
                runCatching { StreamPreset.valueOf(prefs[Keys.RTMP_PRESET] ?: "") }
                  .getOrDefault(StreamPreset.HD_720P),
            ),
        )
      }

  suspend fun saveTarget(target: StreamTarget) {
    context.studioDataStore.edit { it[Keys.STREAM_TARGET] = target.name }
  }

  suspend fun updateVideos(transform: (List<MediaTrack>) -> List<MediaTrack>) {
    context.studioDataStore.edit { prefs ->
      val current = decodeTracks(prefs[Keys.VIDEOS_JSON])
      val updated = transform(current).take(MAX_TRACKS)
      prefs[Keys.VIDEOS_JSON] = encodeTracks(updated)
    }
  }

  suspend fun updateSongs(transform: (List<MediaTrack>) -> List<MediaTrack>) {
    context.studioDataStore.edit { prefs ->
      val current = decodeTracks(prefs[Keys.SONGS_JSON])
      val updated = transform(current).take(MAX_TRACKS)
      prefs[Keys.SONGS_JSON] = encodeTracks(updated)
    }
  }

  suspend fun saveVideoVolume(volume: Float) {
    context.studioDataStore.edit { it[Keys.VIDEO_VOLUME] = volume.coerceIn(0f, 1f) }
  }

  suspend fun saveSongVolume(volume: Float) {
    context.studioDataStore.edit { it[Keys.SONG_VOLUME] = volume.coerceIn(0f, 1f) }
  }

  suspend fun saveMicGain(gain: Float) {
    context.studioDataStore.edit { it[Keys.MIC_GAIN] = gain.coerceIn(0f, 1.5f) }
  }

  suspend fun saveScaleMode(mode: VideoScaleMode) {
    context.studioDataStore.edit { it[Keys.SCALE_MODE] = mode.name }
  }

  suspend fun saveShuffleVideos(enabled: Boolean) {
    context.studioDataStore.edit { it[Keys.SHUFFLE_VIDEOS] = enabled }
  }

  suspend fun saveShuffleSongs(enabled: Boolean) {
    context.studioDataStore.edit { it[Keys.SHUFFLE_SONGS] = enabled }
  }

  suspend fun updateRtmpUrl(url: String) {
    context.studioDataStore.edit { it[Keys.RTMP_URL] = sanitizeSingleLine(url, 512) }
  }

  suspend fun updateRtmpStreamKey(key: String) {
    val sanitized = sanitizeSingleLine(key, 512)
    val encrypted = if (sanitized.isEmpty()) "" else KeystoreSecretBox.encrypt(sanitized)
    context.studioDataStore.edit {
      // Remove any legacy plaintext key immediately.
      it.remove(Keys.RTMP_KEY_LEGACY)
      it[Keys.RTMP_KEY_ENC] = encrypted
    }
  }

  suspend fun updateRtmpPreset(preset: StreamPreset) {
    context.studioDataStore.edit { it[Keys.RTMP_PRESET] = preset.name }
  }

  suspend fun resolveMediaTracks(uris: List<Uri>, fallbackPrefix: String): List<MediaTrack> =
    withContext(Dispatchers.IO) {
      uris.take(MAX_IMPORT_BATCH).mapIndexedNotNull { idx, uri ->
        if (!isAllowedMediaUri(uri.toString())) return@mapIndexedNotNull null
        runCatching {
            try {
              context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
              )
            } catch (_: SecurityException) {
              // Photo Picker URIs may grant temporary read access without persistable flags.
            }

            var name = "$fallbackPrefix ${idx + 1}"
            var size = 0L
            val projection = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
              if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) {
                  cursor.getString(nameIndex)?.takeIf { it.isNotBlank() }?.let {
                    name = sanitizeDisplayName(it, name)
                  }
                }
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                  size = cursor.getLong(sizeIndex).coerceAtLeast(0L)
                }
              }
            }

            val durationMs = extractDurationMs(uri)
            MediaTrack(
              id = UUID.randomUUID().toString(),
              uriString = uri.toString(),
              displayName = name,
              durationMs = durationMs,
              sizeBytes = size,
            )
          }
          .getOrNull()
      }
    }

  private fun extractDurationMs(uri: Uri): Long {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, uri)
      retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
        ?.toLongOrNull()
        ?.coerceAtLeast(0L) ?: 0L
    } catch (_: Exception) {
      0L
    } finally {
      runCatching { retriever.release() }
    }
  }

  companion object {
    const val MAX_TRACKS = 200
    const val MAX_IMPORT_BATCH = 50
    private const val MAX_NAME_LENGTH = 120

    fun isAllowedMediaUri(uriString: String): Boolean {
      val trimmed = uriString.trim()
      if (trimmed.isEmpty() || trimmed.length > 2048) return false
      val lower = trimmed.lowercase()
      return lower.startsWith("content://") || lower.startsWith("android.resource://")
    }

    fun sanitizeDisplayName(raw: String, fallback: String): String {
      val cleaned =
        raw.filter { ch -> ch >= ' ' && ch != '\u007F' }.trim().take(MAX_NAME_LENGTH)
      return cleaned.ifBlank { fallback }
    }

    fun sanitizeSingleLine(raw: String, maxLen: Int): String =
      raw.filter { ch -> ch >= ' ' && ch != '\u007F' }.trim().take(maxLen)

    fun encodeTracks(tracks: List<MediaTrack>): String {
      val array = JSONArray()
      tracks.forEach { track ->
        if (isAllowedMediaUri(track.uriString)) {
          val obj =
            JSONObject().apply {
              put("id", track.id)
              put("uri", track.uriString)
              put("name", sanitizeDisplayName(track.displayName, "Media"))
              put("durationMs", track.durationMs.coerceAtLeast(0L))
              put("sizeBytes", track.sizeBytes.coerceAtLeast(0L))
            }
          array.put(obj)
        }
      }
      return array.toString()
    }

    fun decodeTracks(raw: String?): List<MediaTrack> {
      if (raw.isNullOrBlank()) return emptyList()
      return runCatching {
          val array = JSONArray(raw)
          val count = minOf(array.length(), MAX_TRACKS)
          buildList(count) {
            for (i in 0 until count) {
              val obj = array.getJSONObject(i)
              val uri = obj.optString("uri")
              if (isAllowedMediaUri(uri)) {
                add(
                  MediaTrack(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    uriString = uri,
                    displayName = sanitizeDisplayName(obj.optString("name"), "Media ${i + 1}"),
                    durationMs = obj.optLong("durationMs", 0L).coerceAtLeast(0L),
                    sizeBytes = obj.optLong("sizeBytes", 0L).coerceAtLeast(0L),
                  )
                )
              }
            }
          }
        }
        .getOrDefault(emptyList())
    }
  }
}
