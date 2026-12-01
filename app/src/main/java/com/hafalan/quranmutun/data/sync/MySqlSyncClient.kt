package com.hafalan.quranmutun.data.sync

import com.hafalan.quranmutun.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

object MySqlSyncClient {
    const val DEFAULT_SYNC_ENDPOINT = "https://elmumtaz.web-id.id/hafalan-api/sync.php"
    val DEFAULT_SYNC_API_TOKEN: String
        get() = BuildConfig.DEFAULT_SYNC_TOKEN

    suspend fun ping(endpointUrl: String, apiToken: String): SyncPingResult {
        val validationError = validateConfig(endpointUrl, apiToken)
        if (validationError != null) return SyncPingResult.Error(validationError)

        return when (val http = executeRequest(buildActionUrl(endpointUrl, "ping"), "GET", apiToken, null)) {
            is HttpResult.Body -> SyncJsonCodec.decodePingResponse(http.body)
            is HttpResult.Failure -> SyncPingResult.Error(http.message)
        }
    }

    suspend fun pushSnapshot(
        endpointUrl: String,
        apiToken: String,
        snapshot: HafalanSyncSnapshot
    ): SyncPushResult {
        val validationError = validateConfig(endpointUrl, apiToken)
        if (validationError != null) return SyncPushResult.Error(validationError)

        val payload = SyncJsonCodec.encodeSnapshot(snapshot)
        return when (val http = executeRequest(buildActionUrl(endpointUrl, "push"), "POST", apiToken, payload)) {
            is HttpResult.Body -> SyncJsonCodec.decodePushResponse(http.body)
            is HttpResult.Failure -> SyncPushResult.Error(http.message)
        }
    }

    suspend fun pullSnapshot(endpointUrl: String, apiToken: String): SyncPullResult {
        val validationError = validateConfig(endpointUrl, apiToken)
        if (validationError != null) return SyncPullResult.Error(validationError)

        return when (val http = executeRequest(buildActionUrl(endpointUrl, "pull"), "GET", apiToken, null)) {
            is HttpResult.Body -> SyncJsonCodec.decodePullResponse(http.body)
            is HttpResult.Failure -> SyncPullResult.Error(http.message)
        }
    }

    internal fun buildActionUrl(rawEndpoint: String, action: String): String {
        val trimmed = rawEndpoint.trim()
        val separator = if (trimmed.contains("?")) "&" else "?"
        return "${trimmed}${separator}action=$action"
    }

    internal fun validateConfig(endpointUrl: String, apiToken: String): String? {
        val cleanUrl = endpointUrl.trim()
        if (cleanUrl.isEmpty() || (!cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://"))) {
            return "URL endpoint harus diawali https:// (contoh: $DEFAULT_SYNC_ENDPOINT)"
        }
        if (apiToken.isBlank()) {
            return "Token API belum diisi. Samakan dengan api_token di config.php."
        }
        return null
    }

    private sealed class HttpResult {
        data class Body(val body: String) : HttpResult()
        data class Failure(val message: String) : HttpResult()
    }

    private suspend fun executeRequest(
        targetUrl: String,
        method: String,
        apiToken: String,
        jsonBody: String?
    ): HttpResult = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL(targetUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/json")
                setRequestProperty("X-Api-Key", apiToken.trim())
                setRequestProperty("User-Agent", "HafalanQuranMutun-Android/1.0")
                if (jsonBody != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
            }

            try {
                if (jsonBody != null) {
                    conn.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                        writer.write(jsonBody)
                    }
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

                if (code in 200..299) {
                    HttpResult.Body(text)
                } else {
                    val serverError = runCatching {
                        if (text.isNotBlank()) SimpleJson.parseObject(text)["error"]?.toString() else null
                    }.getOrNull()
                    HttpResult.Failure(
                        serverError?.takeIf { it.isNotBlank() }
                            ?: "Server mengembalikan HTTP $code"
                    )
                }
            } finally {
                conn.disconnect()
            }
        }.getOrElse { ex ->
            HttpResult.Failure(
                "Tidak dapat terhubung ke server: ${ex.localizedMessage ?: "Periksa koneksi internet Anda."}"
            )
        }
    }
}
