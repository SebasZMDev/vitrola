package com.sebas.musicplayer.widget

import android.net.Uri
import com.sebas.musicplayer.domain.model.Song
import com.sebas.musicplayer.playback.session.SavedQueue
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class WidgetRestoreTest {
    private fun song(id: Long) = Song(id, mockk<Uri>(), "T$id", "A", "Al", 1L, 5_000L, null)

    @Test fun `con la app cerrada se muestra la cancion guardada, en pausa`() {
        val state = widgetStateFrom(SavedQueue(listOf(song(1), song(2), song(3)), 1, 900, false, 0), setOf(2L))
        assertEquals("T2", state.title)
        assertEquals(2, state.track)
        assertEquals("T3", state.nextTitle)
        assertEquals(900L, state.positionMs)
        assertEquals(true, state.isFavorite)
        assertFalse(state.isPlaying)
    }
}
