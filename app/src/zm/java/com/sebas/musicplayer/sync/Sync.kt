package com.sebas.musicplayer.sync

import org.json.JSONObject
import java.security.MessageDigest

sealed interface SyncOutcome {
    data object SinCambios : SyncOutcome
    data object NadaQueSubir : SyncOutcome
    data class Subido(val hash: String, val tamano: Tamano) : SyncOutcome
    /** Mucho más chico que la última subida: probablemente falta música, no se pisa el repo. */
    data object Incompleto : SyncOutcome
    data class Fallo(val error: UploadError) : SyncOutcome
}

/** SHA-256 del JSON sin "exportedAt", que cambia en cada exportación. */
fun contentHash(json: String): String {
    val data = JSONObject(json).apply { remove("exportedAt") }
    return MessageDigest.getInstance("SHA-256")
        .digest(data.toString().toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}

private val LISTAS = listOf("favorites", "stats", "overrides", "gains")

/** Cuánto lleva un respaldo: canciones en playlists, favoritas e historial. */
data class Tamano(val enPlaylists: Int, val favoritas: Int, val historial: Int) {
    fun texto() = "$enPlaylists,$favoritas,$historial"

    /** Perder todo, o más del 30 % y al menos 5, no es lo normal de un día. */
    fun cayoDesde(antes: Tamano): Boolean {
        fun cayo(viejo: Int, nuevo: Int) =
            (nuevo == 0 && viejo > 1) || (viejo - nuevo >= 5 && nuevo * 10 < viejo * 7)
        return cayo(antes.enPlaylists, enPlaylists) || cayo(antes.favoritas, favoritas) || cayo(antes.historial, historial)
    }

    companion object {
        fun leer(texto: String?): Tamano? {
            val n = texto?.split(",")?.mapNotNull { it.toIntOrNull() }
            return if (n?.size == 3) Tamano(n[0], n[1], n[2]) else null
        }
    }
}

private fun tamanoDe(data: JSONObject): Tamano {
    val listas = data.getJSONArray("playlists")
    return Tamano(
        enPlaylists = (0 until listas.length()).sumOf { listas.getJSONObject(it).getJSONArray("songs").length() },
        favoritas = data.getJSONArray("favorites").length(),
        historial = data.getJSONArray("stats").length(),
    )
}

/**
 * `force` sube aunque no haya cambios, pero nunca un respaldo vacío: pisaría el del repo. Sin biblioteca
 * (p. ej. sin permiso de audio) las playlists salen sin canciones, así que tampoco se sube.
 */
fun syncOnce(
    json: String,
    token: String,
    lastHash: String?,
    force: Boolean,
    api: ContentsApi,
    antes: Tamano? = null,
): SyncOutcome {
    val data = JSONObject(json)
    fun vacia(nombre: String) = data.getJSONArray(nombre).length() == 0
    val tamano = tamanoDe(data)
    if (vacia("library") || (tamano.enPlaylists == 0 && LISTAS.all(::vacia))) return SyncOutcome.NadaQueSubir
    // Compacto: con sangrías el archivo pesa mucho más.
    val compacto = data.toString()
    val hash = contentHash(compacto)
    if (!force && hash == lastHash) return SyncOutcome.SinCambios
    if (!force && antes != null && tamano.cayoDesde(antes)) return SyncOutcome.Incompleto
    val error = api.upload(token.trim(), compacto)
    return if (error == null) SyncOutcome.Subido(hash, tamano) else SyncOutcome.Fallo(error)
}
