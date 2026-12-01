package com.sebas.musicplayer.sync

import org.json.JSONObject
import java.security.MessageDigest

sealed interface SyncOutcome {
    data object SinCambios : SyncOutcome
    data object NadaQueSubir : SyncOutcome
    data class Subido(val hash: String) : SyncOutcome
    data class Fallo(val error: UploadError) : SyncOutcome
}

/** SHA-256 del JSON sin "exportedAt", que cambia en cada exportación. */
fun contentHash(json: String): String {
    val data = JSONObject(json).apply { remove("exportedAt") }
    return MessageDigest.getInstance("SHA-256")
        .digest(data.toString().toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}

private val LISTAS = listOf("playlists", "favorites", "stats", "overrides", "gains")

/**
 * `force` sube aunque no haya cambios, pero nunca un respaldo vacío: pisaría el del repo. Sin biblioteca
 * (p. ej. sin permiso de audio) las playlists salen sin canciones, así que tampoco se sube.
 */
fun syncOnce(json: String, token: String, lastHash: String?, force: Boolean, api: ContentsApi): SyncOutcome {
    val data = JSONObject(json)
    fun vacia(nombre: String) = data.getJSONArray(nombre).length() == 0
    if (vacia("library") || LISTAS.all(::vacia)) return SyncOutcome.NadaQueSubir
    // Compacto: con sangrías el archivo pesa mucho más.
    val compacto = data.toString()
    val hash = contentHash(compacto)
    if (!force && hash == lastHash) return SyncOutcome.SinCambios
    val error = api.upload(token.trim(), compacto)
    return if (error == null) SyncOutcome.Subido(hash) else SyncOutcome.Fallo(error)
}
