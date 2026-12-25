package com.wavepulse.music.model

import android.net.Uri
import androidx.compose.ui.graphics.Color

data class AudioTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val contentUri: Uri,
    val albumArtUri: Uri,
    val folderPath: String,
    val folderName: String,
    val sizeBytes: Long,
    val dateAdded: Long
)

data class FolderGroup(
    val folderPath: String,
    val folderName: String,
    val tracks: List<AudioTrack>
)

data class Playlist(
    val id: String,
    val name: String,
    val trackIds: List<Long>
)

data class DynamicThemeColors(
    val primary: Color = Color(0xFFFF4D8D),
    val secondary: Color = Color(0xFF7B2CBF),
    val tertiary: Color = Color(0xFF00BBF9),
    val backgroundTop: Color = Color(0xFF2B1055),
    val backgroundMid: Color = Color(0xFF4A154B),
    val backgroundBottom: Color = Color(0xFF120B24)
)
