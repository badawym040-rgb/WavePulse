package com.wavepulse.music.ui

import android.app.Application
import android.content.ComponentName
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.wavepulse.music.data.LocalAudioRepository
import com.wavepulse.music.data.UserPreferencesRepository
import com.wavepulse.music.model.AudioTrack
import com.wavepulse.music.model.DynamicThemeColors
import com.wavepulse.music.model.FolderGroup
import com.wavepulse.music.model.Playlist
import com.wavepulse.music.playback.EqualizerState
import com.wavepulse.music.playback.PlaybackSessionBridge
import com.wavepulse.music.playback.WavePulseMediaService
import com.wavepulse.music.ui.theme.extractDynamicColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryTab {
    SONGS, FOLDERS, PLAYLISTS, FAVORITES
}

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val audioRepo = LocalAudioRepository(application)
    private val prefsRepo = UserPreferencesRepository(application)
    private val effectsManager = PlaybackSessionBridge.audioEffectsManager

    private var mediaController: MediaController? = null
    private var sleepTimerJob: Job? = null

    private val _tracks = MutableStateFlow<List<AudioTrack>>(emptyList())
    val tracks: StateFlow<List<AudioTrack>> = _tracks.asStateFlow()

    private val _folders = MutableStateFlow<List<FolderGroup>>(emptyList())
    val folders: StateFlow<List<FolderGroup>> = _folders.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedTab = MutableStateFlow(LibraryTab.SONGS)
    val selectedTab: StateFlow<LibraryTab> = _selectedTab.asStateFlow()

    private val _currentTrack = MutableStateFlow<AudioTrack?>(null)
    val currentTrack: StateFlow<AudioTrack?> = _currentTrack.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()

    private val _waveformBars = MutableStateFlow(List(48) { 0.35f })
    val waveformBars: StateFlow<List<Float>> = _waveformBars.asStateFlow()

    private val _dynamicColors = MutableStateFlow(DynamicThemeColors())
    val dynamicColors: StateFlow<DynamicThemeColors> = _dynamicColors.asStateFlow()

    private val _sleepTimerRemainingMs = MutableStateFlow<Long?>(null)
    val sleepTimerRemainingMs: StateFlow<Long?> = _sleepTimerRemainingMs.asStateFlow()

    val favoriteIds: StateFlow<Set<Long>> = prefsRepo.favoriteIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val playlists: StateFlow<List<Playlist>> = prefsRepo.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playbackSpeed: StateFlow<Float> = prefsRepo.playbackSpeed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    val equalizerState: StateFlow<EqualizerState> = effectsManager.state

    val filteredTracks: StateFlow<List<AudioTrack>> = combine(_tracks, _searchQuery) { list, query ->
        if (query.isBlank()) list
        else {
            val q = query.trim().lowercase()
            list.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.folderName.lowercase().contains(q)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        connectMediaController()
        startPositionTicker()
        restoreEffectsPreferences()
    }

    private fun restoreEffectsPreferences() {
        viewModelScope.launch {
            val enabled = prefsRepo.eqEnabled.first()
            val preset = prefsRepo.eqPreset.first()
            val bands = prefsRepo.eqBands.first()
            val bass = prefsRepo.bassBoostStrength.first()
            effectsManager.restoreSettings(enabled, preset, bands, bass)
        }
    }

    private fun connectMediaController() {
        val context = getApplication<Application>()
        val sessionToken = SessionToken(
            context,
            ComponentName(context, WavePulseMediaService::class.java)
        )
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture.addListener(
            {
                try {
                    val controller = controllerFuture.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    syncFromController(controller)
                    viewModelScope.launch {
                        controller.setPlaybackSpeed(prefsRepo.playbackSpeed.first())
                    }
                } catch (_: Exception) {
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncCurrentTrackByMediaId(mediaItem?.mediaId)
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _shuffleEnabled.value = shuffleModeEnabled
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _repeatMode.value = repeatMode
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            mediaController?.let {
                _durationMs.value = it.duration.coerceAtLeast(0L)
            }
        }
    }

    private fun syncFromController(controller: MediaController) {
        _isPlaying.value = controller.isPlaying
        _shuffleEnabled.value = controller.shuffleModeEnabled
        _repeatMode.value = controller.repeatMode
        _durationMs.value = controller.duration.coerceAtLeast(0L)
        _positionMs.value = controller.currentPosition.coerceAtLeast(0L)
        syncCurrentTrackByMediaId(controller.currentMediaItem?.mediaId)
    }

    private fun syncCurrentTrackByMediaId(mediaId: String?) {
        val id = mediaId?.toLongOrNull() ?: return
        val matched = _tracks.value.find { it.id == id } ?: return
        onTrackActivated(matched)
    }

    private fun onTrackActivated(track: AudioTrack) {
        if (_currentTrack.value?.id == track.id) return
        _currentTrack.value = track
        _durationMs.value = track.durationMs
        viewModelScope.launch {
            _waveformBars.value = audioRepo.extractWaveformProfile(track, barCount = 48)
        }
        viewModelScope.launch {
            _dynamicColors.value = extractDynamicColors(getApplication(), track)
        }
    }

    private fun startPositionTicker() {
        viewModelScope.launch {
            while (true) {
                mediaController?.let { controller ->
                    if (controller.isPlaying) {
                        _positionMs.value = controller.currentPosition.coerceAtLeast(0L)
                        val dur = controller.duration
                        if (dur > 0) _durationMs.value = dur
                    }
                }
                delay(120L)
            }
        }
    }

    fun scanMp3Library() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            val scanned = audioRepo.scanLocalMp3Files()
            _tracks.value = scanned
            _folders.value = audioRepo.groupByFolder(scanned)
            mediaController?.currentMediaItem?.mediaId?.let { syncCurrentTrackByMediaId(it) }
            _isScanning.value = false
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectTab(tab: LibraryTab) {
        _selectedTab.value = tab
    }

    fun playTrack(track: AudioTrack, queue: List<AudioTrack> = _tracks.value) {
        val controller = mediaController ?: return
        val effectiveQueue = if (queue.contains(track)) queue else listOf(track)
        val startIndex = effectiveQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)

        val mediaItems = effectiveQueue.map { item ->
            MediaItem.Builder()
                .setMediaId(item.id.toString())
                .setUri(item.contentUri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(item.title)
                        .setArtist(item.artist)
                        .setAlbumTitle(item.album)
                        .setArtworkUri(item.albumArtUri)
                        .build()
                )
                .build()
        }

        controller.setMediaItems(mediaItems, startIndex, 0L)
        controller.prepare()
        controller.play()
        onTrackActivated(track)
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.mediaItemCount == 0 && _tracks.value.isNotEmpty()) {
                playTrack(_tracks.value.first(), _tracks.value)
            } else {
                controller.play()
            }
        }
    }

    fun skipNext() {
        mediaController?.let {
            if (it.hasNextMediaItem()) it.seekToNextMediaItem()
        }
    }

    fun skipPrevious() {
        mediaController?.let {
            if (it.currentPosition > 3000L) {
                it.seekTo(0L)
            } else if (it.hasPreviousMediaItem()) {
                it.seekToPreviousMediaItem()
            }
        }
    }

    fun seekToFraction(fraction: Float) {
        val dur = _durationMs.value
        if (dur <= 0L) return
        val target = (dur * fraction.coerceIn(0f, 1f)).toLong()
        _positionMs.value = target
        mediaController?.seekTo(target)
    }

    fun toggleShuffle() {
        mediaController?.let {
            it.shuffleModeEnabled = !it.shuffleModeEnabled
        }
    }

    fun cycleRepeatMode() {
        mediaController?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.setPlaybackSpeed(clamped)
        viewModelScope.launch {
            prefsRepo.setPlaybackSpeed(clamped)
        }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _sleepTimerRemainingMs.value = null
            return
        }
        val totalMs = minutes * 60_000L
        _sleepTimerRemainingMs.value = totalMs
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalMs
            while (remaining > 0) {
                delay(1000L)
                remaining -= 1000L
                _sleepTimerRemainingMs.value = remaining.coerceAtLeast(0L)
            }
            mediaController?.pause()
            _sleepTimerRemainingMs.value = null
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        _sleepTimerRemainingMs.value = null
    }

    fun toggleFavorite(trackId: Long) {
        viewModelScope.launch {
            prefsRepo.toggleFavorite(trackId)
        }
    }

    fun createPlaylist(name: String, initialTrackId: Long? = null) {
        if (name.isBlank()) return
        viewModelScope.launch {
            prefsRepo.createPlaylist(name, initialTrackId)
        }
    }

    fun addTrackToPlaylist(playlistId: String, trackId: Long) {
        viewModelScope.launch {
            prefsRepo.addTrackToPlaylist(playlistId, trackId)
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: Long) {
        viewModelScope.launch {
            prefsRepo.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            prefsRepo.deletePlaylist(playlistId)
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        effectsManager.setEnabled(enabled)
        persistEffects()
    }

    fun setEqualizerBand(bandIndex: Int, levelMb: Int) {
        effectsManager.setBandLevel(bandIndex, levelMb)
        persistEffects()
    }

    fun selectEqualizerPreset(presetIndex: Int) {
        effectsManager.selectPreset(presetIndex)
        persistEffects()
    }

    fun setBassBoost(strength: Int) {
        effectsManager.setBassBoost(strength)
        persistEffects()
    }

    private fun persistEffects() {
        val state = effectsManager.state.value
        viewModelScope.launch {
            prefsRepo.setEqualizerSettings(
                enabled = state.enabled,
                presetIndex = state.selectedPreset,
                bands = state.bands.map { it.levelMb },
                bassBoost = state.bassBoostStrength
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        sleepTimerJob?.cancel()
        mediaController?.removeListener(playerListener)
        mediaController?.release()
    }
}
