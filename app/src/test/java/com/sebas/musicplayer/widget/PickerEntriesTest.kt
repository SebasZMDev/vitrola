package com.sebas.musicplayer.widget

import android.net.Uri
import com.sebas.musicplayer.domain.model.Playlist
import com.sebas.musicplayer.domain.model.Song
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PickerEntriesTest {
    private val uri = mockk<Uri>()
    private fun song(id: Long) = Song(id, uri, "T$id", "A", "Al", 1L, 1_000L, null)
    private val all = listOf(song(1), song(2), song(3))

    @Test fun `favoritas, playlists y aleatorio en ese orden, sin ids borrados`() {
        val entries = pickerEntries(all, listOf(2), listOf(Playlist(7, "Gym", 3) to listOf(3L, 99L, 1L)))
        assertEquals(listOf("Favoritas", "Gym", "Todo en aleatorio"), entries.map { it.name })
        assertEquals(listOf(3L, 1L), entries[1].songs.map { it.id })
        assertEquals(PickerEntry.Kind.SHUFFLE_ALL, entries.last().kind)
        assertEquals(3, entries.last().songs.size)
    }

    @Test fun `las listas sin canciones no aparecen`() {
        val entries = pickerEntries(all, emptyList(), listOf(Playlist(7, "Vieja", 1) to listOf(99L)))
        assertEquals(listOf("Todo en aleatorio"), entries.map { it.name })
    }

    @Test fun `sin musica no hay nada que elegir`() =
        assertTrue(pickerEntries(emptyList(), listOf(1), emptyList()).isEmpty())
}
