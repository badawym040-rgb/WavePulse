package com.wavepulse.music

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wavepulse.music.model.AudioTrack
import com.wavepulse.music.ui.MusicViewModel
import com.wavepulse.music.ui.components.AddToPlaylistBottomSheet
import com.wavepulse.music.ui.components.EqualizerBottomSheet
import com.wavepulse.music.ui.components.PlaybackSpeedBottomSheet
import com.wavepulse.music.ui.components.SleepTimerBottomSheet
import com.wavepulse.music.ui.screens.LibraryScreen
import com.wavepulse.music.ui.screens.NowPlayingScreen
import com.wavepulse.music.ui.theme.WavePulseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val viewModel: MusicViewModel = viewModel()
            val dynamicColors by viewModel.dynamicColors.collectAsStateWithLifecycle()
            val tracks by viewModel.filteredTracks.collectAsStateWithLifecycle()
            val allTracks by viewModel.tracks.collectAsStateWithLifecycle()
            val folders by viewModel.folders.collectAsStateWithLifecycle()
            val playlists by viewModel.playlists.collectAsStateWithLifecycle()
            val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
            val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
            val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
            val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
            val currentTrack by viewModel.currentTrack.collectAsStateWithLifecycle()
            val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
            val positionMs by viewModel.positionMs.collectAsStateWithLifecycle()
            val durationMs by viewModel.durationMs.collectAsStateWithLifecycle()
            val shuffleEnabled by viewModel.shuffleEnabled.collectAsStateWithLifecycle()
            val repeatMode by viewModel.repeatMode.collectAsStateWithLifecycle()
            val waveformBars by viewModel.waveformBars.collectAsStateWithLifecycle()
            val playbackSpeed by viewModel.playbackSpeed.collectAsStateWithLifecycle()
            val sleepTimerRemainingMs by viewModel.sleepTimerRemainingMs.collectAsStateWithLifecycle()
            val eqState by viewModel.equalizerState.collectAsStateWithLifecycle()

            val storagePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }

            var hasStoragePermission by remember {
                mutableStateOf(
                    ContextCompat.checkSelfPermission(
                        this,
                        storagePermission
                    ) == PackageManager.PERMISSION_GRANTED
                )
            }

            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { results ->
                val granted = results[storagePermission] == true
                hasStoragePermission = granted
                if (granted) {
                    viewModel.scanMp3Library()
                }
            }

            LaunchedEffect(hasStoragePermission) {
                if (hasStoragePermission) {
                    viewModel.scanMp3Library()
                } else {
                    val toRequest = buildList {
                        add(storagePermission)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }.toTypedArray()
                    permissionLauncher.launch(toRequest)
                }
            }

            var showNowPlaying by remember { mutableStateOf(false) }
            var showEqualizerSheet by remember { mutableStateOf(false) }
            var showSleepTimerSheet by remember { mutableStateOf(false) }
            var showSpeedSheet by remember { mutableStateOf(false) }
            var playlistTargetTrack by remember { mutableStateOf<AudioTrack?>(null) }

            WavePulseTheme(dynamicColors = dynamicColors) {
                AnimatedContent(
                    targetState = showNowPlaying && currentTrack != null,
                    transitionSpec = {
                        if (targetState) {
                            (slideInVertically { it / 3 } + fadeIn()) togetherWith fadeOut()
                        } else {
                            fadeIn() togetherWith (slideOutVertically { it / 3 } + fadeOut())
                        }
                    },
                    label = "screen_transition"
                ) { inPlayer ->
                    val activeTrack = currentTrack
                    if (inPlayer && activeTrack != null) {
                        NowPlayingScreen(
                            track = activeTrack,
                            isPlaying = isPlaying,
                            positionMs = positionMs,
                            durationMs = durationMs,
                            waveformBars = waveformBars,
                            dynamicColors = dynamicColors,
                            isFavorite = favoriteIds.contains(activeTrack.id),
                            shuffleEnabled = shuffleEnabled,
                            repeatMode = repeatMode,
                            playbackSpeed = playbackSpeed,
                            sleepTimerRemainingMs = sleepTimerRemainingMs,
                            onBack = { showNowPlaying = false },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSkipNext = viewModel::skipNext,
                            onSkipPrevious = viewModel::skipPrevious,
                            onSeekFraction = viewModel::seekToFraction,
                            onToggleShuffle = viewModel::toggleShuffle,
                            onCycleRepeat = viewModel::cycleRepeatMode,
                            onToggleFavorite = { viewModel.toggleFavorite(activeTrack.id) },
                            onOpenEqualizer = { showEqualizerSheet = true },
                            onOpenSleepTimer = { showSleepTimerSheet = true },
                            onOpenSpeedPicker = { showSpeedSheet = true },
                            onOpenAddToPlaylist = { playlistTargetTrack = activeTrack }
                        )
                    } else {
                        LibraryScreen(
                            tracks = tracks,
                            allTracks = allTracks,
                            folders = folders,
                            playlists = playlists,
                            favoriteIds = favoriteIds,
                            selectedTab = selectedTab,
                            searchQuery = searchQuery,
                            isScanning = isScanning,
                            hasStoragePermission = hasStoragePermission,
                            currentTrack = currentTrack,
                            isPlaying = isPlaying,
                            dynamicColors = dynamicColors,
                            onRequestPermission = {
                                permissionLauncher.launch(arrayOf(storagePermission))
                            },
                            onRescan = viewModel::scanMp3Library,
                            onSelectTab = viewModel::selectTab,
                            onSearchChange = viewModel::setSearchQuery,
                            onPlayTrack = { track, queue ->
                                viewModel.playTrack(track, queue)
                                showNowPlaying = true
                            },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSkipNext = viewModel::skipNext,
                            onOpenNowPlaying = { showNowPlaying = true },
                            onToggleFavorite = viewModel::toggleFavorite,
                            onOpenEqualizer = { showEqualizerSheet = true },
                            onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                            onDeletePlaylist = viewModel::deletePlaylist,
                            onOpenAddToPlaylist = { track -> playlistTargetTrack = track }
                        )
                    }
                }

                if (showEqualizerSheet) {
                    EqualizerBottomSheet(
                        eqState = eqState,
                        dynamicColors = dynamicColors,
                        onToggleEnabled = viewModel::setEqualizerEnabled,
                        onSelectPreset = viewModel::selectEqualizerPreset,
                        onBandChange = viewModel::setEqualizerBand,
                        onBassBoostChange = viewModel::setBassBoost,
                        onDismiss = { showEqualizerSheet = false }
                    )
                }

                if (showSleepTimerSheet) {
                    SleepTimerBottomSheet(
                        remainingMs = sleepTimerRemainingMs,
                        dynamicColors = dynamicColors,
                        onSelectMinutes = viewModel::startSleepTimer,
                        onCancelTimer = viewModel::cancelSleepTimer,
                        onDismiss = { showSleepTimerSheet = false }
                    )
                }

                if (showSpeedSheet) {
                    PlaybackSpeedBottomSheet(
                        currentSpeed = playbackSpeed,
                        dynamicColors = dynamicColors,
                        onSelectSpeed = viewModel::setPlaybackSpeed,
                        onDismiss = { showSpeedSheet = false }
                    )
                }

                playlistTargetTrack?.let { target ->
                    AddToPlaylistBottomSheet(
                        track = target,
                        playlists = playlists,
                        dynamicColors = dynamicColors,
                        onAddToPlaylist = { playlistId ->
                            viewModel.addTrackToPlaylist(playlistId, target.id)
                        },
                        onCreatePlaylist = { name ->
                            viewModel.createPlaylist(name, target.id)
                        },
                        onDismiss = { playlistTargetTrack = null }
                    )
                }
            }
        }
    }
}
