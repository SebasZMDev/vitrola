package com.sebas.musicplayer.sync

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.Base64

data class HttpResponse(val code: Int, val body: String)

fun interface Http {
    /** Lanza IOException si no hay conexión. */
    fun send(method: String, url: String, token: String, body: String?): HttpResponse
}

enum class UploadError { SIN_INTERNET, TOKEN, REPO, TEMPORAL }

private const val URL = "https://api.github.com/repos/SebasZMDev/zm-data/contents/data/vitrola.json"
private const val MESSAGE = "vitrola: respaldo"

/** Sube el respaldo con la API de contenidos de GitHub. */
class ContentsApi(private val http: Http) {

    /** null = subido. */
    fun upload(token: String, json: String): UploadError? {
        // Un carácter ilegal en una cabecera haría fallar a Http con el token dentro del mensaje.
        if (token.isEmpty() || token.any { it !in '!'..'~' }) return UploadError.TOKEN
        return try {
            var response = getAndPut(token, json)
            // El sha cambió entre el GET y el PUT: un solo reintento.
            if (response.isConflict()) response = getAndPut(token, json)
            response.error()
        } catch (e: IOException) {
            UploadError.SIN_INTERNET
        } catch (e: JSONException) {
            UploadError.TEMPORAL
        }
    }

    private fun getAndPut(token: String, json: String): Result {
        val current = http.send("GET", URL, token, null)
        val sha = when (current.code) {
            200 -> JSONObject(current.body).getString("sha")
            404 -> null
            else -> return Result("GET", current)
        }
        val body = JSONObject()
            .put("message", MESSAGE)
            .put("content", Base64.getEncoder().encodeToString(json.toByteArray(Charsets.UTF_8)))
        if (sha != null) body.put("sha", sha)
        return Result("PUT", http.send("PUT", URL, token, body.toString()))
    }

    private class Result(val method: String, val response: HttpResponse) {
        fun isConflict(): Boolean = method == "PUT" && (response.code == 409 || response.code == 422)

        fun error(): UploadError? = when {
            method == "PUT" && (response.code == 200 || response.code == 201) -> null
            method == "PUT" && response.code == 404 -> UploadError.REPO
            response.code == 401 -> UploadError.TOKEN
            response.code == 403 ->
                if (response.body.contains("rate limit", ignoreCase = true)) UploadError.TEMPORAL else UploadError.TOKEN
            else -> UploadError.TEMPORAL
        }
    }
}
