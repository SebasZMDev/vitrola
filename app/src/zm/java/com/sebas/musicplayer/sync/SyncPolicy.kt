package com.sebas.musicplayer.sync

import kotlin.coroutines.cancellation.CancellationException

private const val MAX_ATTEMPTS = 5

/** Cómo acabó el último intento; se guarda por su nombre. */
enum class SyncStatus { SUBIDO, SIN_CAMBIOS, NADA_QUE_SUBIR, INCOMPLETO, SIN_INTERNET, TOKEN, REPO, TEMPORAL }

fun statusOf(outcome: SyncOutcome): SyncStatus = when (outcome) {
    is SyncOutcome.Subido -> SyncStatus.SUBIDO
    SyncOutcome.SinCambios -> SyncStatus.SIN_CAMBIOS
    SyncOutcome.NadaQueSubir -> SyncStatus.NADA_QUE_SUBIR
    SyncOutcome.Incompleto -> SyncStatus.INCOMPLETO
    is SyncOutcome.Fallo -> when (outcome.error) {
        UploadError.SIN_INTERNET -> SyncStatus.SIN_INTERNET
        UploadError.TOKEN -> SyncStatus.TOKEN
        UploadError.REPO -> SyncStatus.REPO
        UploadError.TEMPORAL -> SyncStatus.TEMPORAL
    }
}

/** Errores que no se arreglan solos: la tarea diaria espera otro token o "Subir ahora". */
fun blocksAuto(status: SyncStatus?): Boolean = status == SyncStatus.TOKEN || status == SyncStatus.REPO

/** `attempt` es el runAttemptCount de WorkManager (empieza en 0). Tras el quinto intento se espera al día siguiente. */
fun shouldRetry(status: SyncStatus?, attempt: Int): Boolean =
    (status == SyncStatus.SIN_INTERNET || status == SyncStatus.TEMPORAL) && attempt < MAX_ATTEMPTS - 1

/**
 * Cualquier excepción pasa a fallo temporal, sin registrarla: su mensaje podría traer datos o el token.
 * La cancelación sigue su camino.
 */
inline fun guarded(block: () -> SyncOutcome): SyncOutcome = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    SyncOutcome.Fallo(UploadError.TEMPORAL)
}

/** `lastUpload` es la fecha ya formateada de la última subida, o null si no hubo ninguna. */
fun statusText(status: SyncStatus?, lastUpload: String?): String = when (status) {
    null, SyncStatus.SUBIDO -> if (lastUpload == null) "Sin subidas todavía" else "Última subida: $lastUpload"
    SyncStatus.SIN_CAMBIOS ->
        if (lastUpload == null) "Sin cambios desde la última subida" else "Sin cambios desde la última subida: $lastUpload"
    SyncStatus.NADA_QUE_SUBIR ->
        if (lastUpload == null) "Nada que subir todavía" else "Nada que subir todavía. Última subida: $lastUpload"
    SyncStatus.INCOMPLETO -> "El respaldo salió mucho más chico y no se subió. Revisa tu música y usa Subir ahora"
    SyncStatus.SIN_INTERNET -> "Sin internet"
    SyncStatus.TOKEN -> "Token inválido o vencido"
    SyncStatus.REPO -> "No se encontró el repo"
    SyncStatus.TEMPORAL -> "No se pudo subir, prueba luego"
}
