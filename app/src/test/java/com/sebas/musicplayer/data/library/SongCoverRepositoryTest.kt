package com.sebas.musicplayer.data.library

import android.net.Uri
import io.mockk.mockk
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SongCoverRepositoryTest {

    private class FakeDao : SongCoverDao {
        val rows = mutableMapOf<Long, SongCoverEntity>()
        override suspend fun getAll() = rows.values.toList()
        override suspend fun upsertAll(items: List<SongCoverEntity>) { items.forEach { rows[it.songId] = it } }
        override suspend fun deleteByIds(ids: List<Long>) { ids.forEach { rows.remove(it) } }
    }

    @get:Rule val tmp = TemporaryFolder()
    private val uri = mockk<Uri>()
    private val dao = FakeDao()
    private var readable = true

    private fun repo() = SongCoverRepository(dao, tmp.root) { _, target -> target.writeText("jpg"); readable }

    private fun files() = tmp.root.listFiles().orEmpty().size

    @Test
    fun `una portada se comparte entre las elegidas`() = runBlocking {
        val r = repo()
        assertTrue(r.setCover(listOf(1, 2, 1), uri))
        assertEquals(setOf(1L, 2L), r.paths().keys)
        assertEquals(1, files())
    }

    @Test
    fun `si la imagen no se lee no cambia nada`() = runBlocking {
        val r = repo()
        r.setCover(listOf(1), uri)
        val before = r.paths()
        readable = false
        assertFalse(r.setCover(listOf(1), uri))
        assertEquals(before, r.paths())
        assertEquals(1, files())
    }

    @Test
    fun `el archivo viejo se borra solo cuando nadie lo usa`() = runBlocking {
        val r = repo()
        r.setCover(listOf(1, 2), uri)
        r.setCover(listOf(1), uri)
        assertEquals(2, files())
        r.removeCovers(listOf(2))
        assertEquals(1, files())
    }

    @Test
    fun `un archivo perdido no cuenta`() = runBlocking {
        val r = repo()
        r.setCover(listOf(1), uri)
        File(dao.rows.getValue(1).path).delete()
        assertTrue(r.paths().isEmpty())
    }
}
