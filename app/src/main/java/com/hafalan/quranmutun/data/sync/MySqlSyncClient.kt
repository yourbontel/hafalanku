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

    suspend fun checkAuthStatus(endpointUrl: String, apiToken: String): AuthStatusResult {
        val validationError = validateConfig(endpointUrl, apiToken)
        if (validationError != null) return AuthStatusResult.Error(validationError)

        return when (val http = executeRequest(buildActionUrl(endpointUrl, "auth_status"), "GET", apiToken, null, null)) {
            is HttpResult.Body -> SyncJsonCodec.decodeAuthStatusResponse(http.body)
            is HttpResult.Failure -> AuthStatusResult.Error(http.message)
        }
    }

    suspend fun setupOwnerAccount(
        endpointUrl: String,
        apiToken: String,
        username: String,
        password: String,
        deviceLabel: String
    ): AuthLoginResult {
        val validationError = validateConfig(endpointUrl, apiToken)
        if (validationError != null) return AuthLoginResult.Error(validationError)

        val payload = SyncJsonCodec.encodeLoginPayload(username, password, deviceLabel)
        return when (val http = executeRequest(buildActionUrl(endpointUrl, "setup_owner"), "POST", apiToken, null, payload)) {
            is HttpResult.Body -> SyncJsonCodec.decodeAuthLoginResponse(http.body)
            is HttpResult.Failure -> AuthLoginResult.Error(http.message)
        }
    }

    suspend fun login(
        endpointUrl: String,
        apiToken: String,
        username: String,
        password: String,
        deviceLabel: String
    ): AuthLoginResult {
        val validationError = validateConfig(endpointUrl, apiToken)
        if (validationError != null) return AuthLoginResult.Error(validationError)

        val payload = SyncJsonCodec.encodeLoginPayload(username, password, deviceLabel)
        return when (val http = executeRequest(buildActionUrl(endpointUrl, "login"), "POST", apiToken, null, payload)) {
            is HttpResult.Body -> SyncJsonCodec.decodeAuthLoginResponse(http.body)
            is HttpResult.Failure -> AuthLoginResult.Error(http.message)
        }
    }

    suspend fun logout(endpointUrl: String, apiToken: String, sessionToken: String): Boolean {
        if (validateConfig(endpointUrl, apiToken) != null || sessionToken.isBlank()) return false
        return when (executeRequest(buildActionUrl(endpointUrl, "logout"), "POST", apiToken, sessionToken, "{}")) {
            is HttpResult.Body -> true
            is HttpResult.Failure -> false
        }
    }

    suspend fun changePassword(
        endpointUrl: String,
        apiToken: String,
        sessionToken: String,
        currentPassword: String,
        newPassword: String,
        newUsername: String = ""
    ): AuthChangePasswordResult {
        val validationError = validateConfig(endpointUrl, apiToken)
        if (validationError != null) return AuthChangePasswordResult.Error(validationError)
        if (sessionToken.isBlank()) return AuthChangePasswordResult.Error("Anda belum login.")

        val payload = SyncJsonCodec.encodeChangePasswordPayload(currentPassword, newPassword, newUsername)
        return when (val http = executeRequest(buildActionUrl(endpointUrl, "change_password"), "POST", apiToken, sessionToken, payload)) {
            is HttpResult.Body -> SyncJsonCodec.decodeChangePasswordResponse(http.body)
            is HttpResult.Failure -> AuthChangePasswordResult.Error(http.message)
        }
    }

    suspend fun ping(endpointUrl: String, apiToken: String): SyncPingResult {
        val validationError = validateConfig(endpointUrl, apiToken)
        if (validationError != null) return SyncPingResult.Error(validationError)

        return when (val http = executeRequest(buildActionUrl(endpointUrl, "ping"), "GET", apiToken, null, null)) {
            is HttpResult.Body -> SyncJsonCodec.decodePingResponse(http.body)
            is HttpResult.Failure -> SyncPingResult.Error(http.message)
        }
    }

    suspend fun pushSnapshot(
        endpointUrl: String,
        apiToken: String,
        sessionToken: String,
        snapshot: HafalanSyncSnapshot
    ): SyncPushResult {
        val validationError = validateConfig(endpointUrl, apiToken)
        if (validationError != null) return SyncPushResult.Error(validationError)
        if (sessionToken.isBlank()) return SyncPushResult.Error("Silakan login terlebih dahulu.", isUnauthorized = true)

        val payload = SyncJsonCodec.encodeSnapshot(snapshot)
        return when (val http = executeRequest(buildActionUrl(endpointUrl, "push"), "POST", apiToken, sessionToken, payload)) {
            is HttpResult.Body -> SyncJsonCodec.decodePushResponse(http.body)
            is HttpResult.Failure -> SyncPushResult.Error(http.message, isUnauthorized = http.httpCode == 401)
        }
    }

    suspend fun pullSnapshot(
        endpointUrl: String,
        apiToken: String,
        sessionToken: String
    ): SyncPullResult {
        val validationError = validateConfig(endpointUrl, apiToken)
        if (validationError != null) return SyncPullResult.Error(validationError)
        if (sessionToken.isBlank()) return SyncPullResult.Error("Silakan login terlebih dahulu.", isUnauthorized = true)

        return when (val http = executeRequest(buildActionUrl(endpointUrl, "pull"), "GET", apiToken, sessionToken, null)) {
            is HttpResult.Body -> SyncJsonCodec.decodePullResponse(http.body)
            is HttpResult.Failure -> SyncPullResult.Error(http.message, isUnauthorized = http.httpCode == 401)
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
        data class Failure(val message: String, val httpCode: Int = 0) : HttpResult()
    }

    private suspend fun executeRequest(
        targetUrl: String,
        method: String,
        apiToken: String,
        sessionToken: String?,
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
                if (!sessionToken.isNullOrBlank()) {
                    setRequestProperty("X-Session-Token", sessionToken.trim())
                }
                setRequestProperty("User-Agent", "HafalanQuranMutun-Android/1.2")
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
                        message = serverError?.takeIf { it.isNotBlank() }
                            ?: "Server mengembalikan HTTP $code",
                        httpCode = code
                    )
                }
            } finally {
                conn.disconnect()
            }
        }.getOrElse { ex ->
            HttpResult.Failure(
                message = "Tidak dapat terhubung ke server: ${ex.localizedMessage ?: "Periksa koneksi internet Anda."}"
            )
        }
    }
}
