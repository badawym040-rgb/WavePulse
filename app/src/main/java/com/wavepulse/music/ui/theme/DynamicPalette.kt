package com.wavepulse.music.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.palette.graphics.Palette
import com.wavepulse.music.model.AudioTrack
import com.wavepulse.music.model.DynamicThemeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

private val fallbackPalettes = listOf(
    DynamicThemeColors(
        primary = Color(0xFFFF4D8D),
        secondary = Color(0xFF7B2CBF),
        tertiary = Color(0xFF00BBF9),
        backgroundTop = Color(0xFF3A0CA3),
        backgroundMid = Color(0xFF7209B7),
        backgroundBottom = Color(0xFF140826)
    ),
    DynamicThemeColors(
        primary = Color(0xFFFF7B00),
        secondary = Color(0xFFE01E5A),
        tertiary = Color(0xFFFFD166),
        backgroundTop = Color(0xFF6A040F),
        backgroundMid = Color(0xFF9D0208),
        backgroundBottom = Color(0xFF1A0509)
    ),
    DynamicThemeColors(
        primary = Color(0xFF00F5D4),
        secondary = Color(0xFF00BBF9),
        tertiary = Color(0xFF9B5DE5),
        backgroundTop = Color(0xFF0B3954),
        backgroundMid = Color(0xFF087E8B),
        backgroundBottom = Color(0xFF071A26)
    ),
    DynamicThemeColors(
        primary = Color(0xFFFF006E),
        secondary = Color(0xFF8338EC),
        tertiary = Color(0xFF3A86FF),
        backgroundTop = Color(0xFF3C096C),
        backgroundMid = Color(0xFF5A189A),
        backgroundBottom = Color(0xFF10002B)
    )
)

suspend fun extractDynamicColors(
    context: Context,
    track: AudioTrack?
): DynamicThemeColors = withContext(Dispatchers.IO) {
    if (track == null) return@withContext fallbackPalettes.first()

    val bitmap = loadAlbumArtBitmap(context, track.contentUri, track.albumArtUri)
    if (bitmap != null) {
        val palette = Palette.from(bitmap).generate()
        bitmap.recycle()

        val vibrant = palette.vibrantSwatch?.rgb?.let { Color(it) }
        val lightVibrant = palette.lightVibrantSwatch?.rgb?.let { Color(it) }
        val darkVibrant = palette.darkVibrantSwatch?.rgb?.let { Color(it) }
        val dominant = palette.dominantSwatch?.rgb?.let { Color(it) }
        val muted = palette.mutedSwatch?.rgb?.let { Color(it) }

        val primary = vibrant ?: lightVibrant ?: dominant ?: Color(0xFFFF4D8D)
        val secondary = darkVibrant ?: muted ?: lerp(primary, Color(0xFF7B2CBF), 0.5f)
        val tertiary = lightVibrant ?: lerp(primary, Color(0xFF00F5D4), 0.45f)

        val bgTop = lerp(primary, Color(0xFF0F0C1D), 0.45f)
        val bgMid = lerp(secondary, Color(0xFF130F26), 0.55f)
        val bgBottom = lerp(secondary, Color(0xFF090712), 0.85f)

        DynamicThemeColors(
            primary = primary,
            secondary = secondary,
            tertiary = tertiary,
            backgroundTop = bgTop,
            backgroundMid = bgMid,
            backgroundBottom = bgBottom
        )
    } else {
        val idx = abs(track.id.toInt()) % fallbackPalettes.size
        fallbackPalettes[idx]
    }
}

private fun loadAlbumArtBitmap(
    context: Context,
    contentUri: Uri,
    albumArtUri: Uri
): Bitmap? {
    try {
        context.contentResolver.openInputStream(albumArtUri)?.use { stream ->
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeStream(stream, null, opts)?.let { return it }
        }
    } catch (_: Exception) {
    }

    return try {
        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(context, contentUri)
        val art = retriever.embeddedPicture
        retriever.release()
        if (art != null) {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeByteArray(art, 0, art.size, opts)
        } else {
            null
        }
    } catch (_: Exception) {
        null
    }
}
