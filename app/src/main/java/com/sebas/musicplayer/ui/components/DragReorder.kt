package com.sebas.musicplayer.ui.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput

/** Mueve el elemento de [from] a [to] en una copia de la lista; índices fuera de rango la dejan igual. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from == to || from !in indices || to !in indices) return this
    return toMutableList().also { it.add(to, it.removeAt(from)) }
}

/**
 * Arrastrar para reordenar una lista perezosa. [keys] son las llaves de los elementos en su orden
 * original; los elementos de la lista con otra clase de llave (cabecera, vacío) no cuentan.
 * [onCommit] recibe, al soltar, la llave de donde salió y la llave del lugar donde quedó.
 */
class DragReorderState(
    private val listState: LazyListState,
    private val onCommit: (fromKey: Long, toKey: Long) -> Unit,
) {
    /** Orden visible mientras se arrastra; null si no hay nada que mostrar distinto. */
    var working by mutableStateOf<List<Long>?>(null)
        private set
    var draggingKey by mutableStateOf<Long?>(null)
        private set
    private var delta by mutableFloatStateOf(0f)
    private var startOffset = 0
    private var startKeys: List<Long> = emptyList()

    /** Traslado vertical del elemento arrastrado para que siga al dedo aunque la lista ya lo haya movido. */
    fun translationFor(key: Long): Float {
        if (key != draggingKey) return 0f
        val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return delta
        return delta - (info.offset - startOffset)
    }

    fun start(key: Long, keys: List<Long>) {
        val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return
        draggingKey = key
        startKeys = keys
        working = keys
        startOffset = info.offset
        delta = 0f
    }

    fun drag(dy: Float) {
        val key = draggingKey ?: return
        val order = working ?: return
        delta += dy
        val visible = listState.layoutInfo.visibleItemsInfo
        val own = visible.firstOrNull { it.key == key } ?: return
        val center = startOffset + own.size / 2f + delta
        val target = visible.firstOrNull { it.key != key && it.key is Long && center >= it.offset && center < it.offset + it.size }
            ?: return
        val from = order.indexOf(key)
        val to = order.indexOf(target.key as Long)
        if (from >= 0 && to >= 0) working = order.moved(from, to)
    }

    fun end() {
        val key = draggingKey
        val order = working
        if (key != null && order != null) {
            val to = order.indexOf(key)
            val from = startKeys.indexOf(key)
            // El lugar nuevo es el que ocupaba originalmente el elemento que hoy está en esa posición.
            if (to >= 0 && from >= 0 && to != from) onCommit(key, startKeys[to])
        }
        draggingKey = null
        delta = 0f
        // [working] se queda hasta que la lista real se actualice; [resetWorking] lo limpia.
    }

    fun cancel() { draggingKey = null; working = null; delta = 0f }

    fun resetWorking() { if (draggingKey == null) working = null }

    /** Para el asa: arrastrar sin esperar pulsación larga. */
    fun handleModifier(key: Long, keys: List<Long>): Modifier = Modifier.pointerInput(key, keys) {
        detectDragGestures(
            onDragStart = { start(key, keys) },
            onDrag = { change, amount -> change.consume(); drag(amount.y) },
            onDragEnd = ::end,
            onDragCancel = ::cancel,
        )
    }

    fun rowModifier(key: Long): Modifier = Modifier.graphicsLayer { translationY = translationFor(key) }
}

@Composable
fun rememberDragReorderState(listState: LazyListState, onCommit: (Long, Long) -> Unit): DragReorderState {
    val latest = androidx.compose.runtime.rememberUpdatedState(onCommit)
    return remember(listState) { DragReorderState(listState) { a, b -> latest.value(a, b) } }
}
