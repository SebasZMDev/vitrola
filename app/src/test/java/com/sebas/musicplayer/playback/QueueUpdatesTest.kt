package com.sebas.musicplayer.playback

import com.sebas.musicplayer.playback.session.entrySignature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class QueueUpdatesTest {

    @Test
    fun `cambiar la portada o los datos cambia la huella de la cola`() {
        val base = entrySignature("1", "T", "A", "Al", "content://art/1")
        assertEquals(base, entrySignature("1", "T", "A", "Al", "content://art/1"))
        assertNotEquals(base, entrySignature("1", "T", "A", "Al", "file:///x.jpg"))
        assertNotEquals(base, entrySignature("1", "Otro", "A", "Al", "content://art/1"))
    }

    @Test
    fun `las posiciones a reemplazar se agrupan en tramos seguidos`() {
        val queue = listOf("1", "2", "3", "4", "2")
        assertEquals(listOf(0..1, 4..4), replacementRanges(queue, setOf("1", "2")))
        assertEquals(emptyList<IntRange>(), replacementRanges(queue, setOf("9")))
    }
}
