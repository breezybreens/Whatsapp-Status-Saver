package com.breens.whatsappstatussaver.watcher

import org.junit.Assert.assertEquals
import org.junit.Test

class NewStatusesTest {

    private val key = { name: String -> name }

    @Test
    fun `files not in the snapshot are new, in folder order`() {
        val new = NewStatuses.find(setOf("a.jpg", "b.mp4"), listOf("c.jpg", "a.jpg", "d.mp4", "b.mp4"), key)
        assertEquals(listOf("c.jpg", "d.mp4"), new)
    }

    @Test
    fun `nothing is new when the folder hasn't changed`() {
        assertEquals(emptyList<String>(), NewStatuses.find(setOf("a.jpg"), listOf("a.jpg"), key))
    }

    @Test
    fun `the snapshot is what's in the folder now, so expired statuses drop out`() {
        assertEquals(setOf("b.jpg", "c.jpg"), NewStatuses.snapshotOf(listOf("b.jpg", "c.jpg"), key))
    }
}
