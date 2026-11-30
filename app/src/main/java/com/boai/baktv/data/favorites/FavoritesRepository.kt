package com.boai.baktv.data.favorites

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** 收藏切换：已收藏则移除，未收藏则放在最前；结果去重。 */
fun toggleFavoriteIds(current: List<String>, songId: String): List<String> {
    if (songId.isBlank()) return current
    return if (current.contains(songId)) {
        current.filterNot { it == songId }
    } else {
        listOf(songId) + current.filterNot { it == songId }
    }
}

/** 删除指定收藏 id，其余顺序不变。 */
fun removeFavoriteId(current: List<String>, songId: String): List<String> =
    current.filterNot { it == songId }

/** 解析收藏 JSON；坏数据回退空列表，重复 id 去重。 */
internal fun decodeFavoriteIds(
    raw: String?,
    json: Json = Json { ignoreUnknownKeys = true },
): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    val list = runCatching {
        json.decodeFromString(ListSerializer(String.serializer()), raw)
    }.getOrNull()
    return list?.distinct() ?: emptyList()
}

/**
 * 本地收藏：DataStore 存有序 song id 列表（最新收藏在前）。
 * 只存 id；歌曲被删除时由调用方按曲库过滤。
 */
class FavoritesRepository(private val dataStore: DataStore<Preferences>) {

    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(String.serializer())

    val ids: Flow<List<String>> = dataStore.data.map { decode(it[Keys.IDS]) }

    suspend fun toggle(songId: String) {
        if (songId.isBlank()) return
        dataStore.edit { prefs ->
            val next = toggleFavoriteIds(decode(prefs[Keys.IDS]), songId)
            prefs[Keys.IDS] = json.encodeToString(serializer, next)
        }
    }

    suspend fun remove(songId: String) {
        dataStore.edit { prefs ->
            val next = removeFavoriteId(decode(prefs[Keys.IDS]), songId)
            prefs[Keys.IDS] = json.encodeToString(serializer, next)
        }
    }

    private fun decode(raw: String?): List<String> = decodeFavoriteIds(raw, json)

    private object Keys {
        val IDS = stringPreferencesKey("favorite_song_ids")
    }
}
