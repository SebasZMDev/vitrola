package com.sebas.musicplayer.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Edita artista, álbum y género de varias canciones a la vez. Los cambios se guardan en la app
 * (no se escriben en los archivos), así que se pueden deshacer con "Restaurar originales".
 */
@Composable
fun EditMetadataDialog(
    count: Int,
    initialArtist: String,
    initialAlbum: String,
    initialGenre: String,
    onApply: (artist: String, album: String, genre: String) -> Unit,
    onSplitFromTitle: () -> Unit,
    onRestore: () -> Unit,
    onDismiss: () -> Unit,
) {
    var artist by remember { mutableStateOf(initialArtist) }
    var album by remember { mutableStateOf(initialAlbum) }
    var genre by remember { mutableStateOf(initialGenre) }
    var confirmRestore by remember { mutableStateOf(false) }
    if (confirmRestore) {
        ConfirmRestoreDialog(count, onConfirm = { confirmRestore = false; onRestore() }, onDismiss = { confirmRestore = false })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (count == 1) "Editar canción" else "Editar $count canciones") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Deja un campo en blanco para no cambiarlo. No se modifica el archivo de audio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("Artista") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text("Álbum") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                OutlinedTextField(
                    value = genre,
                    onValueChange = { genre = it },
                    label = { Text("Género") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                OutlinedButton(onClick = onSplitFromTitle, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    Text("Usar «Artista - Título» del nombre")
                }
                TextButton(onClick = { confirmRestore = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Restaurar originales")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(artist, album, genre) }) { Text("Aplicar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Pide confirmar antes de perder las correcciones guardadas. */
@Composable
fun ConfirmRestoreDialog(count: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("¿Restaurar originales?") },
        text = {
            Text(
                if (count == 1) "Se pierden tus cambios de título, artista, álbum y género de esta canción."
                else "Se pierden tus cambios de título, artista, álbum y género de $count canciones.",
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Restaurar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
