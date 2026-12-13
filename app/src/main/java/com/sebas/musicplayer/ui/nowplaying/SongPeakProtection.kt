package com.sebas.musicplayer.ui.nowplaying

import com.sebas.musicplayer.playback.gain.PeakCurveStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Estado del botón "proteger de picos". */
sealed interface PeaksUi {
    data object Off : PeaksUi
    data object Working : PeaksUi
    data object On : PeaksUi
    data object Failed : PeaksUi
}

/**
 * Estado de la protección de picos de la canción actual. El análisis corre en [scope] (el de la app),
 * así que sigue aunque se cierre la hoja; el resultado se guarda para la canción analizada, no la actual.
 */
class SongPeakProtection(private val store: PeakCurveStore, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow<PeaksUi>(PeaksUi.Off)
    val state: StateFlow<PeaksUi> = _state

    private var current: Long? = null
    private val working = HashSet<Long>()
    private val failed = HashSet<Long>()

    /** Cambió la canción actual: se recalcula el estado. */
    @Synchronized
    fun select(songId: Long?) {
        current = songId
        refresh()
    }

    @Synchronized
    private fun refresh() {
        val id = current
        _state.value = when {
            id == null -> PeaksUi.Off
            id in working -> PeaksUi.Working
            store.peaks(id) != null -> PeaksUi.On
            id in failed -> PeaksUi.Failed
            else -> PeaksUi.Off
        }
    }

    fun protect(songId: Long, analyze: suspend () -> FloatArray?): Job? {
        synchronized(this) {
            if (!working.add(songId)) return null
            failed.remove(songId)
            refresh()
        }
        return scope.launch {
            var saved = false
            try {
                val peaks = try {
                    analyze()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                saved = peaks != null && runCatching { store.save(songId, peaks) }.isSuccess
            } finally {
                synchronized(this@SongPeakProtection) {
                    working.remove(songId)
                    if (!saved) failed.add(songId)
                    refresh()
                }
            }
        }
    }

    @Synchronized
    fun unprotect(songId: Long) {
        store.delete(songId)
        failed.remove(songId)
        refresh()
    }
}
