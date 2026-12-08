package com.sebas.musicplayer.sync

import android.content.Context
import com.sebas.musicplayer.MusicApp
import com.sebas.musicplayer.data.backup.BackupJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val AUTO = "automatico"
private const val STATUS = "estado"
private const val LAST_HASH = "ultimo_hash"
private const val LAST_UPLOAD = "ultima_subida"
private const val LAST_SIZE = "ultimo_tamano"

internal data class CloudState(val hasToken: Boolean, val auto: Boolean, val status: SyncStatus?, val lastUpload: Long?)

/** Estado de la subida y la única puerta para subir, compartida por la tarea diaria y "Subir ahora". */
internal object CloudSync {
    private val running = Mutex()
    private val uploadingFlow = MutableStateFlow(false)
    val uploading: StateFlow<Boolean> = uploadingFlow.asStateFlow()

    fun state(context: Context): CloudState {
        val prefs = syncPrefs(context)
        val hasToken = TokenStore(context).exists()
        return CloudState(
            hasToken = hasToken,
            auto = hasToken && prefs.getBoolean(AUTO, false),
            status = status(context),
            lastUpload = if (prefs.contains(LAST_UPLOAD)) prefs.getLong(LAST_UPLOAD, 0) else null,
        )
    }

    private fun status(context: Context): SyncStatus? {
        val name = syncPrefs(context).getString(STATUS, null)
        return SyncStatus.entries.firstOrNull { it.name == name }
    }

    /** Un token nuevo borra el error guardado. */
    @Synchronized
    fun saveToken(context: Context, token: String) {
        TokenStore(context).save(token.trim())
        syncPrefs(context).edit().remove(STATUS).apply()
    }

    @Synchronized
    fun clearToken(context: Context) {
        SyncWorker.cancel(context)
        TokenStore(context).clear()
        syncPrefs(context).edit().remove(STATUS).putBoolean(AUTO, false).apply()
    }

    @Synchronized
    fun setAuto(context: Context, auto: Boolean) {
        syncPrefs(context).edit().putBoolean(AUTO, auto).apply()
        if (auto) SyncWorker.schedule(context) else SyncWorker.cancel(context)
    }

    /**
     * Sube y guarda cómo acabó. `force` es "Subir ahora"; sin él no se intenta tras un error de token o repo.
     * null = no se intentó o el token cambió mientras subía.
     */
    suspend fun run(context: Context, force: Boolean): SyncStatus? = running.withLock {
        withContext(Dispatchers.IO) {
            if (!force && blocksAuto(status(context))) return@withContext null
            val token = TokenStore(context).read()
            if (token == null) {
                // Sin token legible la tarea diaria no tiene nada que hacer.
                SyncWorker.cancel(context)
                return@withContext null
            }
            uploadingFlow.value = true
            try {
                val lastHash = syncPrefs(context).getString(LAST_HASH, null)
                val outcome = guarded {
                    val container = (context.applicationContext as MusicApp).container
                    val json = BackupJson.encode(container.backupManager.export())
                    val antes = Tamano.leer(syncPrefs(context).getString(LAST_SIZE, null))
                    syncOnce(json, token, lastHash, force, ContentsApi(AndroidHttp()), antes)
                }
                record(context, token, outcome)
            } finally {
                uploadingFlow.value = false
            }
        }
    }

    @Synchronized
    private fun record(context: Context, usedToken: String, outcome: SyncOutcome): SyncStatus? {
        if (TokenStore(context).read() != usedToken) return null
        val status = statusOf(outcome)
        val edit = syncPrefs(context).edit().putString(STATUS, status.name)
        // Hash, fecha y tamaño solo al subir.
        if (outcome is SyncOutcome.Subido) {
            edit.putString(LAST_HASH, outcome.hash).putLong(LAST_UPLOAD, System.currentTimeMillis())
                .putString(LAST_SIZE, outcome.tamano.texto())
        }
        edit.apply()
        return status
    }
}
