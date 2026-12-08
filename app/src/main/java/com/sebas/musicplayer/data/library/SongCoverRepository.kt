package com.sebas.musicplayer.data.library

import android.net.Uri
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Portadas propias: un archivo en [dir] por cada imagen elegida, compartido por las canciones que la usan. */
class SongCoverRepository(
    private val dao: SongCoverDao,
    private val dir: File,
    private val writer: (source: Uri, target: File) -> Boolean,
) {
    /** Un cambio a la vez: así ninguno borra el archivo que otro está por usar. */
    private val mutex = Mutex()

    /** Ruta de la portada de cada canción; si el archivo ya no existe, no cuenta. */
    suspend fun paths(): Map<Long, String> = withContext(Dispatchers.IO) {
        val rows = dao.getAll()
        // Muchas canciones comparten archivo: cada uno se mira una sola vez.
        val present = rows.mapTo(HashSet()) { it.path }.filterTo(HashSet()) { File(it).exists() }
        rows.filter { it.path in present }.associate { it.songId to it.path }
    }

    /** false si no se pudo leer [source]; en ese caso no cambia nada. */
    suspend fun setCover(songIds: List<Long>, source: Uri): Boolean = withContext(Dispatchers.IO) {
        val ids = songIds.distinct()
        if (ids.isEmpty()) return@withContext true
        mutex.withLock {
            dir.mkdirs()
            // Nombre nuevo en cada cambio: las cachés de imagen y color van por ruta.
            val target = File(dir, "${UUID.randomUUID()}.jpg")
            if (!writer(source, target)) {
                target.delete()
                return@withLock false
            }
            val old = pathsOf(ids)
            dao.upsertAll(ids.map { SongCoverEntity(it, target.absolutePath) })
            deleteUnused(old)
            true
        }
    }

    suspend fun removeCovers(songIds: List<Long>): Unit = withContext(Dispatchers.IO) {
        mutex.withLock {
            val old = pathsOf(songIds)
            // SQLite limita la cantidad de parámetros por consulta.
            songIds.chunked(900).forEach { dao.deleteByIds(it) }
            deleteUnused(old)
        }
    }

    private suspend fun pathsOf(ids: List<Long>): Set<String> {
        val wanted = ids.toSet()
        return dao.getAll().filter { it.songId in wanted }.mapTo(HashSet()) { it.path }
    }

    private suspend fun deleteUnused(candidates: Set<String>) {
        if (candidates.isEmpty()) return
        val used = dao.getAll().mapTo(HashSet()) { it.path }
        candidates.filterNot { it in used }.forEach { File(it).delete() }
    }
}
