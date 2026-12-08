package com.sebas.musicplayer.playback.gain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreamSongsTest {
    @Test fun `cada tramo de audio sabe de que cancion es`() {
        val s = StreamSongs()
        s.put(0L, 1L)
        s.put(200_000_000L, 2L)
        assertEquals(1L, s.songAt(0L))
        assertEquals(2L, s.songAt(200_000_000L))
        assertNull(s.songAt(5L))
    }

    @Test fun `solo guarda los tramos recientes`() {
        val s = StreamSongs()
        (1L..20L).forEach { s.put(it, it) }
        assertNull(s.songAt(1L))
        assertEquals(20L, s.songAt(20L))
    }
}
