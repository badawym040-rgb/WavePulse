package com.wavepulse.music.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EqBandInfo(
    val index: Int,
    val centerFreqHz: Int,
    val levelMb: Int
)

data class EqualizerState(
    val isSupported: Boolean = false,
    val enabled: Boolean = false,
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bands: List<EqBandInfo> = emptyList(),
    val presets: List<String> = listOf("Normal", "Pop", "Rock", "Jazz", "Bass", "Electronic"),
    val selectedPreset: Int = 0,
    val bassBoostStrength: Int = 0
)

class AudioEffectsManager {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var currentSessionId: Int = 0

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId == 0 || audioSessionId == currentSessionId) return
        release()
        currentSessionId = audioSessionId

        try {
            val eq = Equalizer(0, audioSessionId)
            val numBands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()

            val bands = List(numBands) { idx ->
                val band = idx.toShort()
                EqBandInfo(
                    index = idx,
                    centerFreqHz = eq.getCenterFreq(band) / 1000,
                    levelMb = eq.getBandLevel(band).toInt()
                )
            }

            val devicePresets = List(eq.numberOfPresets.toInt()) { idx ->
                eq.getPresetName(idx.toShort())
            }

            equalizer = eq

            val bass = try {
                BassBoost(0, audioSessionId)
            } catch (_: Exception) {
                null
            }
            bassBoost = bass

            _state.value = _state.value.copy(
                isSupported = true,
                minLevelMb = minMb,
                maxLevelMb = maxMb,
                bands = bands,
                presets = if (devicePresets.isNotEmpty()) devicePresets else _state.value.presets
            )
            applyCurrentSettings()
        } catch (_: Exception) {
            _state.value = _state.value.copy(isSupported = false)
        }
    }

    fun setEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(enabled = enabled)
        applyCurrentSettings()
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        val clamped = levelMb.coerceIn(_state.value.minLevelMb, _state.value.maxLevelMb)
        val updatedBands = _state.value.bands.map {
            if (it.index == bandIndex) it.copy(levelMb = clamped) else it
        }
        _state.value = _state.value.copy(bands = updatedBands, selectedPreset = -1)
        try {
            equalizer?.setBandLevel(bandIndex.toShort(), clamped.toShort())
        } catch (_: Exception) {
        }
    }

    fun selectPreset(presetIndex: Int) {
        val eq = equalizer
        if (eq != null && presetIndex in 0 until eq.numberOfPresets.toInt()) {
            try {
                eq.usePreset(presetIndex.toShort())
                val updatedBands = _state.value.bands.map {
                    it.copy(levelMb = eq.getBandLevel(it.index.toShort()).toInt())
                }
                _state.value = _state.value.copy(
                    selectedPreset = presetIndex,
                    bands = updatedBands
                )
                return
            } catch (_: Exception) {
            }
        }
        _state.value = _state.value.copy(selectedPreset = presetIndex)
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        _state.value = _state.value.copy(bassBoostStrength = clamped)
        try {
            bassBoost?.enabled = _state.value.enabled && clamped > 0
            bassBoost?.setStrength(clamped.toShort())
        } catch (_: Exception) {
        }
    }

    fun restoreSettings(
        enabled: Boolean,
        presetIndex: Int,
        bandLevels: List<Int>,
        bassBoostStrength: Int
    ) {
        val currentBands = _state.value.bands
        val updatedBands = if (bandLevels.size == currentBands.size) {
            currentBands.mapIndexed { idx, info -> info.copy(levelMb = bandLevels[idx]) }
        } else {
            currentBands
        }
        _state.value = _state.value.copy(
            enabled = enabled,
            selectedPreset = presetIndex,
            bands = updatedBands,
            bassBoostStrength = bassBoostStrength
        )
        applyCurrentSettings()
    }

    private fun applyCurrentSettings() {
        val current = _state.value
        try {
            equalizer?.enabled = current.enabled
            current.bands.forEach { band ->
                equalizer?.setBandLevel(band.index.toShort(), band.levelMb.toShort())
            }
        } catch (_: Exception) {
        }
        try {
            bassBoost?.enabled = current.enabled && current.bassBoostStrength > 0
            bassBoost?.setStrength(current.bassBoostStrength.toShort())
        } catch (_: Exception) {
        }
    }

    fun release() {
        try {
            equalizer?.release()
        } catch (_: Exception) {
        }
        try {
            bassBoost?.release()
        } catch (_: Exception) {
        }
        equalizer = null
        bassBoost = null
        currentSessionId = 0
    }
}
