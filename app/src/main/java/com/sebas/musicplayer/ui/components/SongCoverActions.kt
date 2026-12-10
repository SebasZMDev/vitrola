package com.sebas.musicplayer.ui.components

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.sebas.musicplayer.MusicApp
import com.sebas.musicplayer.domain.model.Song
import com.sebas.musicplayer.ui.playlists.PickSongCoverDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Portada propia de canciones. La provee [ProvideSongCovers]. */
interface SongCoverActions {
    /** Pregunta de dónde sacar la imagen; [onPicked] solo se llama si se elige una. */
    fun change(songIds: List<Long>, onPicked: () -> Unit = {})
    fun remove(songIds: List<Long>)
    suspend fun hasCover(songIds: List<Long>): Boolean
}

val LocalSongCovers = compositionLocalOf<SongCoverActions> {
    object : SongCoverActions {
        override fun change(songIds: List<Long>, onPicked: () -> Unit) = Unit
        override fun remove(songIds: List<Long>) = Unit
        override suspend fun hasCover(songIds: List<Long>) = false
    }
}

/**
 * Un solo selector de portada para toda la app: los menús desaparecen al cerrarse y no pueden
 * recibir el resultado de la galería.
 */
@Composable
fun ProvideSongCovers(content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    val container = (context as MusicApp).container

    var pending by rememberSaveable { mutableStateOf(LongArray(0)) }
    val afterPick = remember { mutableStateOf({}) }

    /** Avisa a las listas y actualiza en el reproductor cada canción afectada que esté en la cola. */
    suspend fun refresh(ids: Set<Long>) {
        container.songEdits.emit(Unit)
        // Si Android cerró la app mientras estabas en la galería, el reproductor tarda en reconectar.
        withTimeoutOrNull(2_000) { container.playerController.state.first { it.isConnected } }
        container.playerController.updateSongsInfo(container.songEditor.getSongs(false).filter { it.id in ids })
    }

    fun apply(ids: List<Long>, source: Uri) {
        container.appScope.launch {
            if (container.songCovers.setCover(ids, source)) {
                refresh(ids.toSet())
            } else {
                withContext(Dispatchers.Main) { Toast.makeText(context, "No se pudo leer la imagen", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    var choosing by rememberSaveable { mutableStateOf(false) }
    var fromSong by rememberSaveable { mutableStateOf(false) }

    fun finish(source: Uri?) {
        val ids = pending.toList()
        pending = LongArray(0)
        choosing = false
        fromSong = false
        if (source != null && ids.isNotEmpty()) {
            apply(ids, source)
            afterPick.value()
        }
        afterPick.value = {}
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        finish(uri)
    }

    val actions = remember {
        object : SongCoverActions {
            override fun change(songIds: List<Long>, onPicked: () -> Unit) {
                pending = songIds.distinct().toLongArray()
                afterPick.value = onPicked
                choosing = true
            }

            override fun remove(songIds: List<Long>) {
                container.appScope.launch {
                    container.songCovers.removeCovers(songIds.distinct())
                    refresh(songIds.toSet())
                }
            }

            override suspend fun hasCover(songIds: List<Long>): Boolean {
                val covered = container.songCovers.paths()
                return songIds.any { it in covered }
            }
        }
    }

    CompositionLocalProvider(LocalSongCovers provides actions) { content() }

    if (choosing) {
        AlertDialog(
            onDismissRequest = { finish(null) },
            title = { Text("Cambiar portada") },
            text = {
                Column {
                    TextButton(onClick = {
                        choosing = false
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text("De la galería") }
                    TextButton(onClick = { choosing = false; fromSong = true }) { Text("De otra canción") }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { finish(null) }) { Text("Cancelar") } },
        )
    }

    if (fromSong) {
        // null = todavía cargando: así no se muestra "ninguna canción" antes de tiempo.
        val songs by produceState<List<Song>?>(null) {
            value = withContext(Dispatchers.IO) { withArtwork(context, container.songEditor.getSongs(false)) }
        }
        songs?.let { PickSongCoverDialog(it, onPick = { uri -> finish(uri) }, onDismiss = { finish(null) }) }
    }
}

/** Android da una dirección de carátula a toda canción, tenga o no: se deja solo las que se pueden abrir. */
private fun withArtwork(context: Context, songs: List<Song>): List<Song> {
    val readable = HashMap<Uri, Boolean>()
    return songs.filter { song ->
        val uri = song.artworkUri ?: return@filter false
        readable.getOrPut(uri) { runCatching { context.contentResolver.openInputStream(uri)?.use { true } }.getOrNull() == true }
    }
}
