package com.wavepulse.music.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.wavepulse.music.model.Playlist
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "wavepulse_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val FAVORITES = stringSetPreferencesKey("favorite_track_ids")
        val PLAYLISTS = stringPreferencesKey("playlists_json")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = intPreferencesKey("eq_preset")
        val EQ_BANDS = stringPreferencesKey("eq_bands")
        val BASS_BOOST = intPreferencesKey("bass_boost")
    }

    val favoriteIds: Flow<Set<Long>> = context.dataStore.data.map { prefs ->
        prefs[Keys.FAVORITES]?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()
    }

    val playlists: Flow<List<Playlist>> = context.dataStore.data.map { prefs ->
        parsePlaylists(prefs[Keys.PLAYLISTS].orEmpty())
    }

    val playbackSpeed: Flow<Float> = context.dataStore.data.map { prefs ->
        prefs[Keys.PLAYBACK_SPEED] ?: 1.0f
    }

    val eqEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.EQ_ENABLED] ?: false
    }

    val eqPreset: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.EQ_PRESET] ?: 0
    }

    val eqBands: Flow<List<Int>> = context.dataStore.data.map { prefs ->
        prefs[Keys.EQ_BANDS]
            ?.split(",")
            ?.mapNotNull { it.toIntOrNull() }
            ?: emptyList()
    }

    val bassBoostStrength: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.BASS_BOOST] ?: 0
    }

    suspend fun toggleFavorite(trackId: Long) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITES]?.toMutableSet() ?: mutableSetOf()
            val key = trackId.toString()
            if (current.contains(key)) current.remove(key) else current.add(key)
            prefs[Keys.FAVORITES] = current
        }
    }

    suspend fun createPlaylist(name: String, initialTrackId: Long? = null) {
        context.dataStore.edit { prefs ->
            val list = parsePlaylists(prefs[Keys.PLAYLISTS].orEmpty()).toMutableList()
            val newPlaylist = Playlist(
                id = System.currentTimeMillis().toString(),
                name = name.trim(),
                trackIds = if (initialTrackId != null) listOf(initialTrackId) else emptyList()
            )
            list.add(newPlaylist)
            prefs[Keys.PLAYLISTS] = serializePlaylists(list)
        }
    }

    suspend fun addTrackToPlaylist(playlistId: String, trackId: Long) {
        context.dataStore.edit { prefs ->
            val list = parsePlaylists(prefs[Keys.PLAYLISTS].orEmpty()).map { playlist ->
                if (playlist.id == playlistId && !playlist.trackIds.contains(trackId)) {
                    playlist.copy(trackIds = playlist.trackIds + trackId)
                } else {
                    playlist
                }
            }
            prefs[Keys.PLAYLISTS] = serializePlaylists(list)
        }
    }

    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: Long) {
        context.dataStore.edit { prefs ->
            val list = parsePlaylists(prefs[Keys.PLAYLISTS].orEmpty()).map { playlist ->
                if (playlist.id == playlistId) {
                    playlist.copy(trackIds = playlist.trackIds.filterNot { it == trackId })
                } else {
                    playlist
                }
            }
            prefs[Keys.PLAYLISTS] = serializePlaylists(list)
        }
    }

    suspend fun deletePlaylist(playlistId: String) {
        context.dataStore.edit { prefs ->
            val list = parsePlaylists(prefs[Keys.PLAYLISTS].orEmpty())
                .filterNot { it.id == playlistId }
            prefs[Keys.PLAYLISTS] = serializePlaylists(list)
        }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.PLAYBACK_SPEED] = speed }
    }

    suspend fun setEqualizerSettings(
        enabled: Boolean,
        presetIndex: Int,
        bands: List<Int>,
        bassBoost: Int
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = enabled
            prefs[Keys.EQ_PRESET] = presetIndex
            prefs[Keys.EQ_BANDS] = bands.joinToString(",")
            prefs[Keys.BASS_BOOST] = bassBoost
        }
    }

    private fun parsePlaylists(json: String): List<Playlist> {
        if (json.isBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            List(array.length()) { index ->
                val obj = array.getJSONObject(index)
                val tracksJson = obj.optJSONArray("trackIds") ?: JSONArray()
                val trackIds = List(tracksJson.length()) { i -> tracksJson.getLong(i) }
                Playlist(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    trackIds = trackIds
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializePlaylists(playlists: List<Playlist>): String {
        val array = JSONArray()
        playlists.forEach { playlist ->
            val obj = JSONObject()
            obj.put("id", playlist.id)
            obj.put("name", playlist.name)
            val ids = JSONArray()
            playlist.trackIds.forEach { ids.put(it) }
            obj.put("trackIds", ids)
            array.put(obj)
        }
        return array.toString()
    }
}
