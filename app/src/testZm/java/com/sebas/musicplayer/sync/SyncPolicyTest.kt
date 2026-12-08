package com.sebas.musicplayer.sync

import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.cancellation.CancellationException

class SyncPolicyTest {
    @Test
    fun cadaResultadoTieneSuEstado() {
        assertEquals(SyncStatus.SUBIDO, statusOf(SyncOutcome.Subido("h", Tamano(1, 0, 0))))
        assertEquals(SyncStatus.INCOMPLETO, statusOf(SyncOutcome.Incompleto))
        assertEquals(SyncStatus.SIN_CAMBIOS, statusOf(SyncOutcome.SinCambios))
        assertEquals(SyncStatus.NADA_QUE_SUBIR, statusOf(SyncOutcome.NadaQueSubir))
        assertEquals(SyncStatus.SIN_INTERNET, statusOf(SyncOutcome.Fallo(UploadError.SIN_INTERNET)))
        assertEquals(SyncStatus.TOKEN, statusOf(SyncOutcome.Fallo(UploadError.TOKEN)))
        assertEquals(SyncStatus.REPO, statusOf(SyncOutcome.Fallo(UploadError.REPO)))
        assertEquals(SyncStatus.TEMPORAL, statusOf(SyncOutcome.Fallo(UploadError.TEMPORAL)))
    }

    @Test
    fun soloTokenYRepoFrenanLaSubidaSola() {
        assertEquals(listOf(SyncStatus.TOKEN, SyncStatus.REPO), SyncStatus.entries.filter { blocksAuto(it) })
        assertFalse(blocksAuto(null))
    }

    @Test
    fun reintentaHastaElQuintoIntento() {
        for (status in listOf(SyncStatus.SIN_INTERNET, SyncStatus.TEMPORAL)) {
            // runAttemptCount empieza en 0.
            for (intento in 0..3) assertTrue(shouldRetry(status, intento))
            assertFalse(shouldRetry(status, 4))
            assertFalse(shouldRetry(status, 5))
        }
    }

    @Test
    fun losDemasNoReintentan() {
        val otros = SyncStatus.entries - listOf(SyncStatus.SIN_INTERNET, SyncStatus.TEMPORAL).toSet()
        for (status in otros) assertFalse(shouldRetry(status, 0))
        assertFalse(shouldRetry(null, 0))
    }

    @Test
    fun excepcionSeVuelveFalloTemporal() {
        assertEquals(
            SyncOutcome.Fallo(UploadError.TEMPORAL),
            guarded { throw JSONException("datos") },
        )
        assertEquals(SyncOutcome.SinCambios, guarded { SyncOutcome.SinCambios })
    }

    @Test
    fun jsonInvalidoNoRevienta() {
        val api = ContentsApi(HttpFalso())
        assertEquals(
            SyncOutcome.Fallo(UploadError.TEMPORAL),
            guarded { syncOnce("no es json", "t", null, false, api) },
        )
    }

    @Test
    fun laCancelacionPasa() {
        assertThrows(CancellationException::class.java) { guarded { throw CancellationException() } }
    }

    @Test
    fun textos() {
        assertEquals("Sin subidas todavía", statusText(null, null))
        assertEquals("Última subida: hoy 10:00", statusText(null, "hoy 10:00"))
        assertEquals("Última subida: hoy 10:00", statusText(SyncStatus.SUBIDO, "hoy 10:00"))
        assertEquals("Sin cambios desde la última subida: hoy 10:00", statusText(SyncStatus.SIN_CAMBIOS, "hoy 10:00"))
        assertEquals("Sin cambios desde la última subida", statusText(SyncStatus.SIN_CAMBIOS, null))
        assertEquals("Nada que subir todavía", statusText(SyncStatus.NADA_QUE_SUBIR, null))
        assertEquals("Nada que subir todavía. Última subida: hoy 10:00", statusText(SyncStatus.NADA_QUE_SUBIR, "hoy 10:00"))
        assertEquals(
            "El respaldo salió mucho más chico y no se subió. Revisa tu música y usa Subir ahora",
            statusText(SyncStatus.INCOMPLETO, "hoy 10:00"),
        )
        assertEquals("Sin internet", statusText(SyncStatus.SIN_INTERNET, null))
        assertEquals("Token inválido o vencido", statusText(SyncStatus.TOKEN, null))
        assertEquals("No se encontró el repo", statusText(SyncStatus.REPO, null))
        assertEquals("No se pudo subir, prueba luego", statusText(SyncStatus.TEMPORAL, null))
    }
}
