package ug.formpilot.ai

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class GeminiApiClient {
    fun testConnection(apiKey: String) {
        require(apiKey.isNotBlank()) { "Enter a Gemini API key first." }
        val connection = (URL(MODELS_ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MILLIS
            readTimeout = READ_TIMEOUT_MILLIS
            instanceFollowRedirects = false
            setRequestProperty("x-goog-api-key", apiKey)
            setRequestProperty("Accept", "application/json")
        }
        try {
            when (val status = connection.responseCode) {
                in 200..299 -> Unit
                401, 403 -> throw GeminiConnectionException(
                    "Gemini rejected this API key. Check that it is valid and enabled for the Gemini API."
                )
                429 -> throw GeminiConnectionException(
                    "Gemini rate-limited the connection test. Try again later."
                )
                in 300..399 -> throw GeminiConnectionException(
                    "Gemini returned an unexpected redirect. The connection was not followed."
                )
                else -> throw GeminiConnectionException(
                    "Gemini connection test failed with HTTP $status."
                )
            }
        } catch (exception: IOException) {
            throw GeminiConnectionException(
                "Gemini could not be reached. Check the network and try again.",
                exception
            )
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val MODELS_ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models"
        const val CONNECT_TIMEOUT_MILLIS = 10_000
        const val READ_TIMEOUT_MILLIS = 15_000
    }
}

class GeminiConnectionException(message: String, cause: Throwable? = null) : Exception(message, cause)
