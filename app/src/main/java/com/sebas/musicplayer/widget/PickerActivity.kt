package com.sebas.musicplayer.widget

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.sebas.musicplayer.MusicApp
import com.sebas.musicplayer.ui.MainActivity
import com.sebas.musicplayer.ui.components.SongArtwork
import com.sebas.musicplayer.ui.theme.MusicPlayerTheme
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Ventanita sobre la pantalla de inicio para elegir qué escuchar sin abrir la app. */
class PickerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
            return
        }
        setContent { MusicPlayerTheme(darkTheme = true) { Picker() } }
    }

    private fun play(entry: PickerEntry) {
        val player = (application as MusicApp).container.playerController
        player.playList(entry.songs, shuffle = entry.kind == PickerEntry.Kind.SHUFFLE_ALL)
        // Se cierra cuando ya suena: así el servicio arranca con la app todavía en primer plano.
        lifecycleScope.launch {
            withTimeoutOrNull(3_000) { player.state.first { it.isPlaying } }
            finish()
        }
    }

    @Composable
    private fun Picker() {
        val container = (application as MusicApp).container
        var failed by remember { mutableStateOf(false) }
        val entries by produceState<List<PickerEntry>?>(null) {
            value = runCatching {
                val repo = container.playlistRepository
                pickerEntries(
                    all = container.songRepository.getSongs(),
                    favoriteIds = container.statsRepository.favoriteIds.first(),
                    playlists = repo.observePlaylists().first().map { it to repo.observeSongIds(it.id).first() },
                )
            }.onFailure { failed = true }.getOrDefault(emptyList())
        }
        var chosen by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = ::finish,
            title = { Text("¿Qué ponemos?") },
            text = {
                val list = entries
                when {
                    list == null -> Text("Cargando…")
                    failed -> Text("No se pudo cargar la música")
                    list.isEmpty() -> Text("No hay música")
                    else -> LazyColumn(Modifier.heightIn(max = 400.dp)) {
                        items(list) { entry ->
                            EntryRow(entry) {
                                if (!chosen) {
                                    chosen = true
                                    play(entry)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
        )
    }

    @Composable
    private fun EntryRow(entry: PickerEntry, onClick: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val tint = MaterialTheme.colorScheme.primary
            val size = Modifier.size(44.dp)
            when (entry.kind) {
                PickerEntry.Kind.FAVORITES -> Icon(Icons.Filled.Favorite, null, size.padding(8.dp), tint)
                PickerEntry.Kind.SHUFFLE_ALL -> Icon(Icons.Filled.Shuffle, null, size.padding(8.dp), tint)
                PickerEntry.Kind.PLAYLIST -> SongArtwork(
                    entry.coverPath?.let { Uri.fromFile(File(it)) } ?: entry.songs.firstNotNullOfOrNull { it.artworkUri },
                    size,
                )
            }
            Text(entry.name, Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${entry.songs.size}", style = MaterialTheme.typography.labelMedium)
        }
    }
}
