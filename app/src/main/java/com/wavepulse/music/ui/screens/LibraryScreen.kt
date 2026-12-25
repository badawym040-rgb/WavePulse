package com.wavepulse.music.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wavepulse.music.model.AudioTrack
import com.wavepulse.music.model.DynamicThemeColors
import com.wavepulse.music.model.FolderGroup
import com.wavepulse.music.model.Playlist
import com.wavepulse.music.ui.LibraryTab
import com.wavepulse.music.ui.components.AlbumArtCard
import com.wavepulse.music.ui.components.CreatePlaylistDialog

@Composable
fun LibraryScreen(
    tracks: List<AudioTrack>,
    allTracks: List<AudioTrack>,
    folders: List<FolderGroup>,
    playlists: List<Playlist>,
    favoriteIds: Set<Long>,
    selectedTab: LibraryTab,
    searchQuery: String,
    isScanning: Boolean,
    hasStoragePermission: Boolean,
    currentTrack: AudioTrack?,
    isPlaying: Boolean,
    dynamicColors: DynamicThemeColors,
    onRequestPermission: () -> Unit,
    onRescan: () -> Unit,
    onSelectTab: (LibraryTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onPlayTrack: (AudioTrack, List<AudioTrack>) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onOpenEqualizer: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onOpenAddToPlaylist: (AudioTrack) -> Unit
) {
    val animTop by animateColorAsState(dynamicColors.backgroundTop, tween(700), label = "libTop")
    val animMid by animateColorAsState(dynamicColors.backgroundMid, tween(700), label = "libMid")
    val animBottom by animateColorAsState(dynamicColors.backgroundBottom, tween(700), label = "libBottom")
    val animPrimary by animateColorAsState(dynamicColors.primary, tween(700), label = "libPrimary")
    val animTertiary by animateColorAsState(dynamicColors.tertiary, tween(700), label = "libTertiary")

    var selectedFolder by remember { mutableStateOf<FolderGroup?>(null) }
    var selectedPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var showCreatePlaylist by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(animTop, animMid, animBottom)))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "WavePulse",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = "${allTracks.size} MP3s on Internal Storage",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }

                Row {
                    IconButton(onClick = onOpenEqualizer) {
                        Icon(
                            imageVector = Icons.Rounded.Equalizer,
                            contentDescription = "Equalizer",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = onRescan) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Rescan MP3s",
                            tint = Color.White
                        )
                    }
                }
            }

            if (!hasStoragePermission) {
                PermissionPromptCard(
                    dynamicColors = dynamicColors,
                    onRequestPermission = onRequestPermission
                )
                return@Column
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text("Search MP3s, artists, folders...", color = Color.White.copy(alpha = 0.65f))
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White)
                },
                singleLine = true,
                shape = RoundedCornerShape(50),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                    focusedContainerColor = Color.White.copy(alpha = 0.12f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.08f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Category Tabs
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val tabs = listOf(
                    LibraryTab.SONGS to "Songs",
                    LibraryTab.FOLDERS to "Folders",
                    LibraryTab.PLAYLISTS to "Playlists",
                    LibraryTab.FAVORITES to "Favorites"
                )
                items(tabs) { (tab, label) ->
                    val isSelected = selectedTab == tab
                    Surface(
                        onClick = {
                            selectedFolder = null
                            selectedPlaylist = null
                            onSelectTab(tab)
                        },
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) animBottom else Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Content Area
            Box(modifier = Modifier.weight(1f)) {
                if (isScanning) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White)
                    }
                } else {
                    when (selectedTab) {
                        LibraryTab.SONGS -> {
                            TrackList(
                                tracks = tracks,
                                currentTrackId = currentTrack?.id,
                                favoriteIds = favoriteIds,
                                primaryColor = animPrimary,
                                tertiaryColor = animTertiary,
                                emptyMessage = "No MP3 files found in internal storage.",
                                onPlayTrack = { track -> onPlayTrack(track, tracks) },
                                onToggleFavorite = onToggleFavorite,
                                onAddToPlaylist = onOpenAddToPlaylist
                            )
                        }

                        LibraryTab.FOLDERS -> {
                            val activeFolder = selectedFolder
                            if (activeFolder == null) {
                                FolderList(
                                    folders = folders,
                                    onSelectFolder = { selectedFolder = it }
                                )
                            } else {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = { selectedFolder = null }) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = "Back to folders",
                                                tint = Color.White
                                            )
                                        }
                                        Text(
                                            text = activeFolder.folderName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                    TrackList(
                                        tracks = activeFolder.tracks,
                                        currentTrackId = currentTrack?.id,
                                        favoriteIds = favoriteIds,
                                        primaryColor = animPrimary,
                                        tertiaryColor = animTertiary,
                                        emptyMessage = "Empty folder",
                                        onPlayTrack = { track -> onPlayTrack(track, activeFolder.tracks) },
                                        onToggleFavorite = onToggleFavorite,
                                        onAddToPlaylist = onOpenAddToPlaylist
                                    )
                                }
                            }
                        }

                        LibraryTab.PLAYLISTS -> {
                            val activePlaylist = selectedPlaylist?.let { sel ->
                                playlists.find { it.id == sel.id }
                            }
                            if (activePlaylist == null) {
                                PlaylistList(
                                    playlists = playlists,
                                    dynamicColors = dynamicColors,
                                    onCreateClick = { showCreatePlaylist = true },
                                    onSelectPlaylist = { selectedPlaylist = it },
                                    onDeletePlaylist = onDeletePlaylist
                                )
                            } else {
                                val playlistTracks = activePlaylist.trackIds.mapNotNull { id ->
                                    allTracks.find { it.id == id }
                                }
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = { selectedPlaylist = null }) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = "Back to playlists",
                                                tint = Color.White
                                            )
                                        }
                                        Text(
                                            text = activePlaylist.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                    TrackList(
                                        tracks = playlistTracks,
                                        currentTrackId = currentTrack?.id,
                                        favoriteIds = favoriteIds,
                                        primaryColor = animPrimary,
                                        tertiaryColor = animTertiary,
                                        emptyMessage = "No songs in this playlist yet.",
                                        onPlayTrack = { track -> onPlayTrack(track, playlistTracks) },
                                        onToggleFavorite = onToggleFavorite,
                                        onAddToPlaylist = onOpenAddToPlaylist
                                    )
                                }
                            }
                        }

                        LibraryTab.FAVORITES -> {
                            val favTracks = allTracks.filter { favoriteIds.contains(it.id) }
                            TrackList(
                                tracks = favTracks,
                                currentTrackId = currentTrack?.id,
                                favoriteIds = favoriteIds,
                                primaryColor = animPrimary,
                                tertiaryColor = animTertiary,
                                emptyMessage = "Tap the heart on any song to add it to Favorites.",
                                onPlayTrack = { track -> onPlayTrack(track, favTracks) },
                                onToggleFavorite = onToggleFavorite,
                                onAddToPlaylist = onOpenAddToPlaylist
                            )
                        }
                    }
                }
            }

            // Mini-Player Bar
            if (currentTrack != null) {
                MiniPlayerBar(
                    track = currentTrack,
                    isPlaying = isPlaying,
                    primaryColor = animPrimary,
                    tertiaryColor = animTertiary,
                    backgroundColor = animBottom,
                    onOpenNowPlaying = onOpenNowPlaying,
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext
                )
            }
        }
    }

    if (showCreatePlaylist) {
        CreatePlaylistDialog(
            dynamicColors = dynamicColors,
            onCreate = { name ->
                onCreatePlaylist(name)
                showCreatePlaylist = false
            },
            onDismiss = { showCreatePlaylist = false }
        )
    }
}

@Composable
private fun PermissionPromptCard(
    dynamicColors: DynamicThemeColors,
    onRequestPermission: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.GraphicEq,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(72.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Access Your MP3 Library",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Grant audio storage access so WavePulse can scan and play MP3 files from your internal storage.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.8f)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onRequestPermission,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = dynamicColors.backgroundBottom
            ),
            shape = RoundedCornerShape(50)
        ) {
            Text("Grant Storage Permission", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TrackList(
    tracks: List<AudioTrack>,
    currentTrackId: Long?,
    favoriteIds: Set<Long>,
    primaryColor: Color,
    tertiaryColor: Color,
    emptyMessage: String,
    onPlayTrack: (AudioTrack) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onAddToPlaylist: (AudioTrack) -> Unit
) {
    if (tracks.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.78f)
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(tracks, key = { it.id }) { track ->
            val isCurrent = track.id == currentTrackId
            val isFav = favoriteIds.contains(track.id)

            Surface(
                onClick = { onPlayTrack(track) },
                shape = RoundedCornerShape(16.dp),
                color = if (isCurrent) {
                    Color.White.copy(alpha = 0.22f)
                } else {
                    Color.White.copy(alpha = 0.10f)
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AlbumArtCard(
                        albumArtUri = track.albumArtUri,
                        primaryColor = primaryColor,
                        secondaryColor = tertiaryColor,
                        cornerRadius = 12.dp,
                        iconSize = 26.dp,
                        modifier = Modifier.size(50.dp)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${track.artist} • ${formatDuration(track.durationMs)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(onClick = { onAddToPlaylist(track) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            contentDescription = "Add to playlist",
                            tint = Color.White
                        )
                    }

                    IconButton(onClick = { onToggleFavorite(track.id) }) {
                        Icon(
                            imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderList(
    folders: List<FolderGroup>,
    onSelectFolder: (FolderGroup) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(folders, key = { it.folderPath }) { folder ->
            Surface(
                onClick = { onSelectFolder(folder) },
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.12f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = folder.folderName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = folder.folderPath,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${folder.tracks.size} MP3s",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistList(
    playlists: List<Playlist>,
    dynamicColors: DynamicThemeColors,
    onCreateClick: () -> Unit,
    onSelectPlaylist: (Playlist) -> Unit,
    onDeletePlaylist: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Button(
            onClick = onCreateClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = dynamicColors.backgroundBottom
            ),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Create New Playlist", fontWeight = FontWeight.Bold)
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(playlists, key = { it.id }) { playlist ->
                Surface(
                    onClick = { onSelectPlaylist(playlist) },
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playlist.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "${playlist.trackIds.size} songs",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                        }
                        IconButton(onClick = { onDeletePlaylist(playlist.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Delete playlist",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPlayerBar(
    track: AudioTrack,
    isPlaying: Boolean,
    primaryColor: Color,
    tertiaryColor: Color,
    backgroundColor: Color,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenNowPlaying),
        color = Color.White.copy(alpha = 0.20f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AlbumArtCard(
                albumArtUri = track.albumArtUri,
                primaryColor = primaryColor,
                secondaryColor = tertiaryColor,
                cornerRadius = 12.dp,
                iconSize = 24.dp,
                modifier = Modifier.size(46.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FilledIconButton(
                onClick = onTogglePlayPause,
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Color.White,
                    contentColor = backgroundColor
                ),
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play"
                )
            }

            IconButton(onClick = onSkipNext) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = Color.White
                )
            }
        }
    }
}
