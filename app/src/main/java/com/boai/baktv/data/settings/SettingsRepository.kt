package com.boai.baktv.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 设置中与目录更新相关的部分。 */
interface CatalogSettings {
    val autoCheck: Flow<Boolean>
    val lastCatalogCheckAt: Flow<Long>
    val catalogUrlOverride: Flow<String?>
    suspend fun setLastCatalogCheckAt(v: Long)
}

/** 设置中与播放器相关的部分。 */
interface PlayerSettings {
    val defaultMelody: Flow<Boolean>
    suspend fun setContinue(songId: String?, positionMs: Long)
}

/** 全局 DataStore 实例。 */
val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "baktv_settings")

/**
 * DataStore 设置实现：自动检查、默认原唱、目录覆盖、继续欢唱位置。
 */
class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
) : CatalogSettings, PlayerSettings {

    private object Keys {
        val AUTO_CHECK = booleanPreferencesKey("auto_check")
        val DEFAULT_MELODY = booleanPreferencesKey("default_melody")
        val LAST_CHECK = longPreferencesKey("last_catalog_check_at")
        val URL_OVERRIDE = stringPreferencesKey("catalog_url_override")
        val CONTINUE_SONG = stringPreferencesKey("continue_song_id")
        val CONTINUE_POS = longPreferencesKey("continue_position_ms")
    }

    override val autoCheck: Flow<Boolean> = dataStore.data.map { it[Keys.AUTO_CHECK] ?: true }
    override val defaultMelody: Flow<Boolean> = dataStore.data.map { it[Keys.DEFAULT_MELODY] ?: true }
    override val lastCatalogCheckAt: Flow<Long> = dataStore.data.map { it[Keys.LAST_CHECK] ?: 0L }
    override val catalogUrlOverride: Flow<String?> = dataStore.data.map { it[Keys.URL_OVERRIDE] }
    val continueSongId: Flow<String?> = dataStore.data.map { it[Keys.CONTINUE_SONG] }
    val continuePositionMs: Flow<Long> = dataStore.data.map { it[Keys.CONTINUE_POS] ?: 0L }

    override suspend fun setLastCatalogCheckAt(v: Long) {
        dataStore.edit { it[Keys.LAST_CHECK] = v }
    }

    override suspend fun setContinue(songId: String?, positionMs: Long) {
        dataStore.edit { prefs ->
            if (songId.isNullOrBlank()) {
                prefs.remove(Keys.CONTINUE_SONG)
                prefs[Keys.CONTINUE_POS] = 0L
            } else {
                prefs[Keys.CONTINUE_SONG] = songId
                prefs[Keys.CONTINUE_POS] = positionMs.coerceAtLeast(0L)
            }
        }
    }

    suspend fun setAutoCheck(v: Boolean) {
        dataStore.edit { it[Keys.AUTO_CHECK] = v }
    }

    suspend fun setDefaultMelody(v: Boolean) {
        dataStore.edit { it[Keys.DEFAULT_MELODY] = v }
    }

    suspend fun setCatalogUrlOverride(v: String?) {
        dataStore.edit { prefs ->
            if (v.isNullOrBlank()) prefs.remove(Keys.URL_OVERRIDE) else prefs[Keys.URL_OVERRIDE] = v
        }
    }
}
