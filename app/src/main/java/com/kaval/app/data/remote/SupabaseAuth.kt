package com.kaval.app.data.remote

import com.kaval.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI

/** The server answered, but not with success. Network failures stay plain [IOException]s. */
internal class SupabaseHttpException(
    val status: Int,
    val responseBody: String
) : IOException("Supabase request failed ($status): ${responseBody.take(240)}")

/** Sends one request and returns the response body, or throws. */
internal fun interface SupabaseTransport {
    suspend fun send(method: String, path: String, accessToken: String, body: String, prefer: String?): String
}

internal object HttpSupabaseTransport : SupabaseTransport {
    override suspend fun send(
        method: String,
        path: String,
        accessToken: String,
        body: String,
        prefer: String?
    ): String = withContext(Dispatchers.IO) {
        val connection = URI("${BuildConfig.SUPABASE_URL.trimEnd('/')}$path")
            .toURL()
            .openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
            connection.setRequestProperty("Authorization", "Bearer $accessToken")
            connection.setRequestProperty("Content-Type", "application/json")
            prefer?.let { connection.setRequestProperty("Prefer", it) }
            connection.doOutput = true
            connection.outputStream.bufferedWriter().use { it.write(body) }

            val status = connection.responseCode
            val responseBody = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()
                ?.use { it.readText() }
                .orEmpty()
            if (status !in 200..299) throw SupabaseHttpException(status, responseBody)
            responseBody
        } finally {
            connection.disconnect()
        }
    }
}

/**
 * The anonymous Supabase identity of this installation.
 *
 * Tracking rows belong to this identity, so losing it in the middle of an
 * emergency would orphan the row the guardian is watching. It is replaced only
 * when the server rejects the refresh token, never because the network failed.
 */
internal class SupabaseAuth(
    private val store: SupabaseSessionStore,
    private val transport: SupabaseTransport
) {
    suspend fun authenticatedSession(): SupabaseAuthSession = mutex.withLock {
        val current = store.readAuthSession()
        if (current != null && current.expiresAtMillis > System.currentTimeMillis() + 60_000L) {
            return@withLock current
        }
        // Once a refresh is sent the old token is spent, so a cancelled caller
        // must not stop the new one from being stored.
        withContext(NonCancellable) { renewSession(current) }
    }

    private suspend fun renewSession(current: SupabaseAuthSession?): SupabaseAuthSession {
        if (current != null) {
            try {
                return refreshSession(current.refreshToken).also(store::saveAuthSession)
            } catch (error: SupabaseHttpException) {
                if (error.status !in REJECTED_REFRESH_STATUSES) throw error
                store.clearAuthSession()
            }
        }
        return createAnonymousSession().also(store::saveAuthSession)
    }

    private suspend fun createAnonymousSession(): SupabaseAuthSession = transport.send(
        method = "POST",
        path = "/auth/v1/signup",
        accessToken = BuildConfig.SUPABASE_ANON_KEY,
        body = "{}",
        prefer = null
    ).toAuthSession()

    private suspend fun refreshSession(refreshToken: String): SupabaseAuthSession = transport.send(
        method = "POST",
        path = "/auth/v1/token?grant_type=refresh_token",
        accessToken = BuildConfig.SUPABASE_ANON_KEY,
        body = JSONObject().put("refresh_token", refreshToken).toString(),
        prefer = null
    ).toAuthSession()

    private fun String.toAuthSession(): SupabaseAuthSession {
        val json = JSONObject(this)
        val user = json.getJSONObject("user")
        val expiresInSeconds = json.optLong("expires_in", 3600L)
        return SupabaseAuthSession(
            userId = user.getString("id"),
            accessToken = json.getString("access_token"),
            refreshToken = json.getString("refresh_token"),
            expiresAtMillis = System.currentTimeMillis() + expiresInSeconds * 1_000L
        )
    }

    private companion object {
        val REJECTED_REFRESH_STATUSES = setOf(400, 401, 403)

        // Shared by every client: refresh tokens are single-use, so two clients
        // refreshing at once would invalidate each other's session.
        val mutex = Mutex()
    }
}
