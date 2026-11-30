package com.boai.baktv.data.favorites

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesRepositoryTest {

    @Test
    fun `toggle 把新收藏放最前并去重`() {
        assertEquals(listOf("b", "a"), toggleFavoriteIds(listOf("a"), "b"))
        assertEquals(emptyList<String>(), toggleFavoriteIds(listOf("a"), "a"))
        assertEquals(listOf("a"), toggleFavoriteIds(listOf("a", "b"), "b"))
    }

    @Test
    fun `remove 只删指定 id`() {
        assertEquals(listOf("b"), removeFavoriteId(listOf("a", "b"), "a"))
        assertEquals(listOf("a", "b"), removeFavoriteId(listOf("a", "b"), "x"))
    }

    @Test
    fun `坏数据返回空且重复 id 去重`() {
        assertTrue(decodeFavoriteIds("not-json").isEmpty())
        assertEquals(listOf("a", "b"), decodeFavoriteIds("""["a","b","a"]"""))
        assertEquals(emptyList<String>(), decodeFavoriteIds(null))
    }
}
