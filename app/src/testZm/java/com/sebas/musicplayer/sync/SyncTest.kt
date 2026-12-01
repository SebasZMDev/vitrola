package com.sebas.musicplayer.sync

import com.sebas.musicplayer.data.backup.BackupData
import com.sebas.musicplayer.data.backup.BackupFavorite
import com.sebas.musicplayer.data.backup.BackupJson
import com.sebas.musicplayer.data.backup.BackupPlaylist
import com.sebas.musicplayer.data.backup.BackupSong
import com.sebas.musicplayer.data.backup.SongKey
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.util.Base64

class SyncTest {
    private val llave = SongKey("Canción", "Artista", 180)
    private val cancion = BackupSong(llave, "Canción", "Artista", "Álbum", null)
    private val lista = BackupPlaylist("Noche 🎷", listOf(llave))

    private fun respaldo(
        library: List<BackupSong> = listOf(cancion),
        playlists: List<BackupPlaylist> = listOf(lista),
        favorites: List<BackupFavorite> = emptyList(),
        exportedAt: Long = 1,
    ) = BackupJson.encode(BackupData(exportedAt, playlists, favorites, emptyList(), emptyList(), library = library))

    /** El respaldo que llegó a Http en el PUT. */
    private fun subido(http: HttpFalso): String {
        val content = JSONObject(http.llamadas.last().body!!).getString("content")
        return String(Base64.getDecoder().decode(content), Charsets.UTF_8)
    }

    private fun noSube(json: String) {
        val http = HttpFalso()
        for (force in listOf(false, true)) {
            assertEquals(SyncOutcome.NadaQueSubir, syncOnce(json, "t", null, force, ContentsApi(http)))
        }
        assertEquals(0, http.llamadas.size)
    }

    @Test
    fun subeYDevuelveElHash() {
        val json = respaldo()
        val http = HttpFalso(res(404), res(201))
        assertEquals(SyncOutcome.Subido(contentHash(json)), syncOnce(json, "t", null, false, ContentsApi(http)))
    }

    @Test
    fun soloCambiaLaFecha() {
        val antes = respaldo(exportedAt = 1)
        val ahora = respaldo(exportedAt = 2)
        assertEquals(contentHash(antes), contentHash(ahora))

        val http = HttpFalso(res(404), res(201))
        val api = ContentsApi(http)
        assertEquals(SyncOutcome.SinCambios, syncOnce(ahora, "t", contentHash(antes), false, api))
        assertEquals(0, http.llamadas.size)
        assertEquals(SyncOutcome.Subido(contentHash(ahora)), syncOnce(ahora, "t", contentHash(antes), true, api))
        assertEquals(2, http.llamadas.size)
    }

    @Test
    fun subeCompacto() {
        val json = respaldo()
        val http = HttpFalso(res(404), res(201))
        syncOnce(json, "t", null, false, ContentsApi(http))

        val contenido = subido(http)
        assertFalse(contenido.contains('\n'))
        assertEquals(1, JSONObject(contenido).getJSONArray("library").length())
        // Sigue siendo un respaldo que la app sabe importar.
        assertEquals(BackupJson.decode(json), BackupJson.decode(contenido))
    }

    @Test
    fun otrosDatosCambianElHash() {
        assertNotEquals(contentHash(respaldo()), contentHash(respaldo(favorites = listOf(BackupFavorite(llave, 5)))))
    }

    @Test
    fun hashEsSha256() {
        // SHA-256 de "{}"
        assertEquals(
            "44136fa355b3678a1146ad16f7e8649e94fb4fc21fe77e8310c060f61caaff8a",
            contentHash("""{"exportedAt":5}"""),
        )
    }

    @Test
    fun bibliotecaVaciaNoPisaElRepo() {
        noSube(respaldo(library = emptyList()))
    }

    @Test
    fun respaldoVacioNoSube() {
        noSube(respaldo(playlists = emptyList()))
    }

    @Test
    fun soloUnaPlaylistSiSube() {
        val json = respaldo()
        val http = HttpFalso(res(404), res(201))
        assertEquals(SyncOutcome.Subido(contentHash(json)), syncOnce(json, "t", null, false, ContentsApi(http)))
    }

    @Test
    fun soloFavoritasSiSube() {
        val json = respaldo(playlists = emptyList(), favorites = listOf(BackupFavorite(llave, 5)))
        val http = HttpFalso(res(404), res(201))
        assertEquals(SyncOutcome.Subido(contentHash(json)), syncOnce(json, "t", null, false, ContentsApi(http)))
    }

    @Test
    fun archivoGrandeConservaElSha() {
        // Pasado 1 MB, GitHub responde sin el contenido, pero con el sha.
        val http = HttpFalso(res(200, """{"sha":"abc","encoding":"none","content":""}"""), res(200))
        syncOnce(respaldo(), "t", null, false, ContentsApi(http))
        assertEquals("abc", JSONObject(http.llamadas[1].body!!).getString("sha"))
    }

    @Test
    fun falloNoDaHash() {
        val api = ContentsApi(HttpFalso(res(401)))
        assertEquals(SyncOutcome.Fallo(UploadError.TOKEN), syncOnce(respaldo(), "t", null, false, api))
    }

    @Test
    fun tokenConEspaciosSeRecorta() {
        val http = HttpFalso(res(404), res(201))
        syncOnce(respaldo(), " abc\n", null, false, ContentsApi(http))
        assertEquals(listOf("abc", "abc"), http.llamadas.map { it.token })
    }
}
