package com.breens.whatsappstatussaver.core.seen

import org.junit.Assert.assertEquals
import org.junit.Test

class SeenIdsTest {

    private val hour = 60L * 60 * 1000

    @Test
    fun `added ids decode back`() {
        val entries = SeenIds.add(emptySet(), listOf("a", "b"), now = 1_000)
        assertEquals(setOf("a", "b"), SeenIds.decode(entries, now = 2_000))
    }

    @Test
    fun `ids older than 48 hours are dropped`() {
        val entries = SeenIds.add(emptySet(), listOf("old"), now = 0)
        assertEquals(emptySet<String>(), SeenIds.decode(entries, now = 48 * hour))
        assertEquals(setOf("old"), SeenIds.decode(entries, now = 47 * hour))
    }

    @Test
    fun `adding prunes stale entries and refreshes repeats`() {
        val first = SeenIds.add(emptySet(), listOf("stale", "again"), now = 0)
        val second = SeenIds.add(first, listOf("again"), now = 47 * hour)
        val third = SeenIds.add(second, listOf("new"), now = 49 * hour)
        assertEquals(setOf("again", "new"), SeenIds.decode(third, now = 49 * hour))
        assertEquals(2, third.size)
    }

    @Test
    fun `ids containing the separator survive`() {
        val entries = SeenIds.add(emptySet(), listOf("content://x|y"), now = 0)
        assertEquals(setOf("content://x|y"), SeenIds.decode(entries, now = 1))
    }

    @Test
    fun `malformed entries are ignored`() {
        assertEquals(emptySet<String>(), SeenIds.decode(setOf("nope", "|x", "abc|y"), now = 0))
    }
}
