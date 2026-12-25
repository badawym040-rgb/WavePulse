package com.wavepulse.music.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.wavepulse.music.model.AudioTrack
import com.wavepulse.music.model.FolderGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

class LocalAudioRepository(private val context: Context) {

    suspend fun scanLocalMp3Files(): List<AudioTrack> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<AudioTrack>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.DURATION} > 1000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        context.contentResolver.query(
            collection,
            projection,
            selection,
            null,
            sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            }

            val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

            while (cursor.moveToNext()) {
                val mime = cursor.getString(mimeCol).orEmpty()
                val displayName = cursor.getString(displayNameCol).orEmpty()
                val isMp3 = mime.equals("audio/mpeg", ignoreCase = true) ||
                    mime.equals("audio/mp3", ignoreCase = true) ||
                    displayName.endsWith(".mp3", ignoreCase = true)

                if (!isMp3) continue

                val id = cursor.getLong(idCol)
                val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                    ?: displayName.removeSuffix(".mp3").ifBlank { "Unknown Track" }
                val artist = cursor.getString(artistCol)?.takeIf {
                    it.isNotBlank() && it != "<unknown>"
                } ?: "Unknown Artist"
                val album = cursor.getString(albumCol)?.takeIf {
                    it.isNotBlank() && it != "<unknown>"
                } ?: "Internal Storage"
                val albumId = cursor.getLong(albumIdCol)
                val duration = cursor.getLong(durationCol)
                val size = cursor.getLong(sizeCol)
                val dateAdded = cursor.getLong(dateCol)

                val rawPath = if (pathCol >= 0) cursor.getString(pathCol).orEmpty() else ""
                val folderPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    rawPath.trimEnd('/').ifBlank { "Internal Storage" }
                } else {
                    File(rawPath).parent ?: "Internal Storage"
                }
                val folderName = folderPath.substringAfterLast('/').ifBlank { "Internal Storage" }

                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id
                )
                val albumArtUri = ContentUris.withAppendedId(albumArtBaseUri, albumId)

                tracks.add(
                    AudioTrack(
                        id = id,
                        title = title,
                        artist = artist,
                        album = album,
                        albumId = albumId,
                        durationMs = duration,
                        contentUri = contentUri,
                        albumArtUri = albumArtUri,
                        folderPath = folderPath,
                        folderName = folderName,
                        sizeBytes = size,
                        dateAdded = dateAdded
                    )
                )
            }
        }
        tracks
    }

    fun groupByFolder(tracks: List<AudioTrack>): List<FolderGroup> {
        return tracks
            .groupBy { it.folderPath }
            .map { (path, list) ->
                FolderGroup(
                    folderPath = path,
                    folderName = list.firstOrNull()?.folderName ?: path,
                    tracks = list.sortedBy { it.title.lowercase() }
                )
            }
            .sortedBy { it.folderName.lowercase() }
    }

    suspend fun extractWaveformProfile(
        track: AudioTrack,
        barCount: Int = 48
    ): List<Float> = withContext(Dispatchers.IO) {
        val fallback = List(barCount) { index ->
            val seed = abs((track.id * 31 + index * 17).toInt()) % 100
            0.25f + (seed / 100f) * 0.70f
        }

        try {
            val stream = context.contentResolver.openInputStream(track.contentUri)
                ?: return@withContext fallback
            stream.use { input ->
                val maxReadBytes = 256 * 1024
                val buffer = ByteArray(4096)
                val buckets = FloatArray(barCount)
                val counts = IntArray(barCount)
                var totalRead = 0

                while (totalRead < maxReadBytes) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    for (i in 0 until read step 16) {
                        val bucket = ((totalRead + i).toLong() * barCount / maxReadBytes)
                            .toInt()
                            .coerceIn(0, barCount - 1)
                        val sample = abs(buffer[i].toInt()) / 128f
                        buckets[bucket] += sample
                        counts[bucket]++
                    }
                    totalRead += read
                }

                val raw = List(barCount) { idx ->
                    if (counts[idx] > 0) buckets[idx] / counts[idx] else 0.35f
                }
                val maxVal = raw.maxOrNull()?.coerceAtLeast(0.01f) ?: 1f
                raw.map { value ->
                    (0.22f + (value / maxVal) * 0.78f).coerceIn(0.22f, 1.0f)
                }
            }
        } catch (_: Exception) {
            fallback
        }
    }
}
