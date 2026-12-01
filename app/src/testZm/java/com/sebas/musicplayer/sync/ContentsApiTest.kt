package com.sebas.musicplayer.sync

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException
import java.util.Base64

data class Llamada(val method: String, val url: String, val token: String, val body: String?)

/** Devuelve las respuestas en orden y anota las llamadas. */
class HttpFalso(vararg respuestas: HttpResponse) : Http {
    private val pendientes = ArrayDeque(respuestas.toList())
    val llamadas = mutableListOf<Llamada>()

    override fun send(method: String, url: String, token: String, body: String?): HttpResponse {
        llamadas += Llamada(method, url, token, body)
        return pendientes.removeFirst()
    }
}

fun res(code: Int, body: String = "{}") = HttpResponse(code, body)

class ContentsApiTest {
    private val url = "https://api.github.com/repos/SebasZMDev/zm-data/contents/data/vitrola.json"
    private val json = """{"app":"Vitrola","nota":"añadí una canción"}"""

    private fun subir(vararg respuestas: HttpResponse): UploadError? =
        ContentsApi(HttpFalso(*respuestas)).upload("abc", json)

    @Test
    fun archivoNuevoSeSubeSinSha() {
        val http = HttpFalso(res(404), res(201))
        assertNull(ContentsApi(http).upload("abc", json))

        assertEquals(listOf("GET", "PUT"), http.llamadas.map { it.method })
        assertEquals(listOf(url, url), http.llamadas.map { it.url })
        assertNull(http.llamadas[0].body)
        val cuerpo = JSONObject(http.llamadas[1].body!!)
        assertFalse(cuerpo.has("sha"))
        assertEquals("vitrola: respaldo", cuerpo.getString("message"))
        assertEquals(json, String(Base64.getDecoder().decode(cuerpo.getString("content")), Charsets.UTF_8))
    }

    @Test
    fun archivoExistenteMandaSuSha() {
        val http = HttpFalso(res(200, """{"sha":"abc"}"""), res(200))
        assertNull(ContentsApi(http).upload("t", json))
        assertEquals("abc", JSONObject(http.llamadas[1].body!!).getString("sha"))
    }

    @Test
    fun conflictoSeReintentaUnaVez() {
        for (conflicto in listOf(409, 422)) {
            val bien = HttpFalso(res(200, """{"sha":"a"}"""), res(conflicto), res(200, """{"sha":"b"}"""), res(200))
            assertNull(ContentsApi(bien).upload("t", json))
            assertEquals(4, bien.llamadas.size)
            assertEquals("b", JSONObject(bien.llamadas[3].body!!).getString("sha"))

            val mal = HttpFalso(res(200, """{"sha":"a"}"""), res(conflicto), res(200, """{"sha":"b"}"""), res(conflicto))
            assertEquals(UploadError.TEMPORAL, ContentsApi(mal).upload("t", json))
            assertEquals(4, mal.llamadas.size)
        }
    }

    @Test
    fun codigosDeError() {
        assertEquals(UploadError.TOKEN, subir(res(401)))
        assertEquals(UploadError.TOKEN, subir(res(404), res(401)))
        assertEquals(UploadError.TEMPORAL, subir(res(403, """{"message":"API rate limit exceeded"}""")))
        assertEquals(UploadError.TOKEN, subir(res(403, """{"message":"Resource not accessible"}""")))
        assertEquals(UploadError.TOKEN, subir(res(404), res(403)))
        assertEquals(UploadError.REPO, subir(res(404), res(404)))
        assertEquals(UploadError.TEMPORAL, subir(res(429)))
        assertEquals(UploadError.TEMPORAL, subir(res(500)))
        assertEquals(UploadError.TEMPORAL, subir(res(404), res(503)))
    }

    @Test
    fun respuestaIlegibleEsTemporal() {
        assertEquals(UploadError.TEMPORAL, subir(res(200, "<html>")))
    }

    @Test
    fun sinInternet() {
        val api = ContentsApi { _, _, _, _ -> throw IOException("sin red") }
        assertEquals(UploadError.SIN_INTERNET, api.upload("t", json))
    }
}
