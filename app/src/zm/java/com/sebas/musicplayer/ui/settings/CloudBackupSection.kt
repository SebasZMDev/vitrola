package com.sebas.musicplayer.ui.settings

import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sebas.musicplayer.MusicApp
import com.sebas.musicplayer.sync.CloudState
import com.sebas.musicplayer.sync.CloudSync
import com.sebas.musicplayer.sync.statusText
import com.sebas.musicplayer.sync.syncPrefs
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Subida del respaldo a GitHub. */
@Composable
internal fun CloudBackupSection() {
    val context = LocalContext.current.applicationContext
    val state = rememberCloudState(context)
    val uploading by CloudSync.uploading.collectAsStateWithLifecycle()
    // Sin rememberSaveable: el token no debe acabar en el estado guardado de la actividad.
    var token by remember { mutableStateOf("") }

    SectionTitle("Nube")
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Sube el mismo respaldo de arriba, sin los audios.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(statusText(state.status, state.lastUpload?.let { formatDateTime(it) }), style = MaterialTheme.typography.bodyMedium)
        if (state.hasToken) {
            Text("Token guardado", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { CloudSync.clearToken(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("Borrar token")
            }
        } else {
            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                label = { Text("Token") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                enabled = token.isNotBlank(),
                onClick = {
                    try {
                        CloudSync.saveToken(context, token)
                        token = ""
                    } catch (e: Exception) {
                        // Sin registrar la excepción: aquí pasa el token.
                        Toast.makeText(context, "No se pudo guardar el token", Toast.LENGTH_LONG).show()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Guardar")
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .toggleable(value = state.auto, enabled = state.hasToken, role = Role.Switch) {
                    CloudSync.setAuto(context, it)
                },
        ) {
            Text("Subir automáticamente", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(checked = state.auto, onCheckedChange = null, enabled = state.hasToken)
        }
        Button(
            enabled = state.hasToken && !uploading,
            onClick = { (context as MusicApp).container.appScope.launch { CloudSync.run(context, force = true) } },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Subir ahora")
        }
    }
}

@Composable
private fun rememberCloudState(context: Context): CloudState {
    var state by remember { mutableStateOf(CloudSync.state(context)) }
    DisposableEffect(context) {
        val prefs = syncPrefs(context)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> state = CloudSync.state(context) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        state = CloudSync.state(context)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return state
}

/** "15 de noviembre de 2026, 21:05" */
private fun formatDateTime(millis: Long): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.LONG, FormatStyle.SHORT)
        .format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
