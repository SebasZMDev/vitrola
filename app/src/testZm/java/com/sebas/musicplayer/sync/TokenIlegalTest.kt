package com.sebas.musicplayer.sync

import org.junit.Assert.assertEquals
import org.junit.Test

class TokenIlegalTest {
    @Test
    fun tokenConCaracteresIlegalesNoLlamaAHttp() {
        for (token in listOf("abc\ndef", "abc def", "abc\r\nX: y", "abc\tdef", "contraseña", "abc\u0000", "abc\u007f", "")) {
            val http = HttpFalso()
            assertEquals(UploadError.TOKEN, ContentsApi(http).upload(token, "{}"))
            assertEquals(0, http.llamadas.size)
        }
    }

    @Test
    fun todoElAsciiImprimibleVale() {
        val token = ('!'..'~').joinToString("")
        val http = HttpFalso(res(404), res(201))
        assertEquals(null, ContentsApi(http).upload(token, "{}"))
        assertEquals(2, http.llamadas.size)
    }
}
