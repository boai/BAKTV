package com.boai.baktv.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.boai.baktv.data.nas.NasConfig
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

/** NAS 曲库配置。 */
interface NasSettings {
    val nasConfig: Flow<NasConfig>
    suspend fun setNasConfig(config: NasConfig)
}

/** 全局 DataStore 实例。 */
val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "baktv_settings")

/**
 * DataStore 设置实现：自动检查、默认原唱、目录覆盖、继续欢唱位置。
 */
class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
) : CatalogSettings, PlayerSettings, NasSettings {

    private object Keys {
        val AUTO_CHECK = booleanPreferencesKey("auto_check")
        val DEFAULT_MELODY = booleanPreferencesKey("default_melody")
        val LAST_CHECK = longPreferencesKey("last_catalog_check_at")
        val URL_OVERRIDE = stringPreferencesKey("catalog_url_override")
        val CONTINUE_SONG = stringPreferencesKey("continue_song_id")
        val CONTINUE_POS = longPreferencesKey("continue_position_ms")
        val NAS_URL = stringPreferencesKey("nas_url")
        val NAS_USER = stringPreferencesKey("nas_user")
        val NAS_PASS = stringPreferencesKey("nas_pass")
        val NAS_AUTO_SCAN = booleanPreferencesKey("nas_auto_scan")
    }

    override val autoCheck: Flow<Boolean> = dataStore.data.map { it[Keys.AUTO_CHECK] ?: true }
    override val defaultMelody: Flow<Boolean> = dataStore.data.map { it[Keys.DEFAULT_MELODY] ?: true }
    override val lastCatalogCheckAt: Flow<Long> = dataStore.data.map { it[Keys.LAST_CHECK] ?: 0L }
    override val catalogUrlOverride: Flow<String?> = dataStore.data.map { it[Keys.URL_OVERRIDE] }
    override val nasConfig: Flow<NasConfig> = dataStore.data.map { prefs ->
        NasConfig(
            baseUrl = prefs[Keys.NAS_URL].orEmpty().trim().trimEnd('/'),
            username = prefs[Keys.NAS_USER].orEmpty(),
            password = prefs[Keys.NAS_PASS].orEmpty(),
            autoScan = prefs[Keys.NAS_AUTO_SCAN] ?: true,
        )
    }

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

    override suspend fun setNasConfig(config: NasConfig) {
        dataStore.edit { prefs ->
            prefs[Keys.NAS_URL] = config.baseUrl.trim().trimEnd('/')
            prefs[Keys.NAS_USER] = config.username
            prefs[Keys.NAS_PASS] = config.password
            prefs[Keys.NAS_AUTO_SCAN] = config.autoScan
        }
    }
}
