package com.sebas.musicplayer.playback

import com.sebas.musicplayer.domain.model.Song
import kotlinx.coroutines.flow.StateFlow

/**
 * Lo que la UI puede hacer con el reproductor y lo que puede observar.
 * La UI depende de esta interfaz, nunca de Media3 directamente.
 * CONTRATO: no cambiar sin avisar al orquestador.
 */
interface PlayerController {
    val state: StateFlow<PlayerState>

    /** Reemplaza la cola por [songs] y empieza a reproducir desde [startIndex]. */
    fun playQueue(songs: List<Song>, startIndex: Int)
    /** Pone [songs] como cola nueva: en orden y sin repetir, o en "mix" (aleatorio sin parar). */
    fun playList(songs: List<Song>, shuffle: Boolean)
    fun togglePlayPause()
    fun next()
    fun previous()
    fun seekTo(positionMs: Long)
    /** Velocidad de reproducción (1f = normal). Conserva el tono. */
    fun setSpeed(speed: Float)
    fun toggleShuffle()
    /** OFF -> ALL -> ONE -> OFF */
    fun cycleRepeatMode()

    // --- Cola. Los índices son posiciones en PlayerState.queue (orden de la cola, no el orden aleatorio). ---

    /** Salta a la canción en [index] de la cola y reproduce. */
    fun skipToQueueItem(index: Int)
    /** Inserta [song] justo después de la actual. Si la cola está vacía, empieza a reproducirla. */
    fun playNext(song: Song)
    /** Agrega [song] al final de la cola. Si la cola está vacía, empieza a reproducirla. */
    fun addToQueue(song: Song)
    fun removeFromQueue(index: Int)
    /** Vacía la cola y detiene la reproducción. */
    fun clearQueue()
    fun moveQueueItem(from: Int, to: Int)
    /** Actualiza título, artista y álbum de [song] en la cola sin cortar la reproducción (tras editarla). */
    fun updateSongInfo(song: Song) {}
    /** Igual que [updateSongInfo] para muchas canciones, recorriendo la cola una sola vez. */
    fun updateSongsInfo(songs: List<Song>) = songs.forEach(::updateSongInfo)
}

/** Tramos seguidos de la cola cuyos ids están en [wanted]. */
internal fun replacementRanges(queueIds: List<String>, wanted: Set<String>): List<IntRange> {
    val ranges = mutableListOf<IntRange>()
    queueIds.forEachIndexed { i, id ->
        if (id !in wanted) return@forEachIndexed
        val last = ranges.lastOrNull()
        if (last != null && last.last == i - 1) ranges[ranges.lastIndex] = last.first..i else ranges.add(i..i)
    }
    return ranges
}

data class PlayerState(
    val isConnected: Boolean = false,
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val speed: Float = 1f,
)

enum class RepeatMode { OFF, ALL, ONE }
