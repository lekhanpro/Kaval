package com.kaval.app.data.remote

import android.content.Context
import com.kaval.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI

data class RouteEtaResult(
    val distanceKm: Double,
    val etaMinutes: Int,
    val source: String,
    val approximate: Boolean
)

class RouteEtaClient(context: Context) {
    private val store = SupabaseSessionStore(context.applicationContext)
    private val authMutex = Mutex()

    val isConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    suspend fun fetchEta(
        destinationName: String,
        startLatitude: Double,
        startLongitude: Double,
        endLatitude: Double,
        endLongitude: Double
    ): Result<RouteEtaResult> = runCatching {
        require(isConfigured) { "Route ETA backend is not configured." }
        val session = authenticatedSession()
        val body = JSONObject()
            .put("destinationName", destinationName.ifBlank { "Selected destination" })
            .put("startLat", startLatitude)
            .put("startLng", startLongitude)
            .put("endLat", endLatitude)
            .put("endLng", endLongitude)
            .put("mode", "driving-car")
        val response = request(body.toString(), session.accessToken)
        val json = JSONObject(response)
        RouteEtaResult(
            distanceKm = json.getDouble("distanceKm"),
            etaMinutes = json.getInt("etaMinutes"),
            source = json.optString("source", "route service"),
            approximate = json.optBoolean("approximate", false)
        )
    }

    private suspend fun authenticatedSession(): SupabaseAuthSession = authMutex.withLock {
        val current = store.readAuthSession()
        if (current != null && current.expiresAtMillis > System.currentTimeMillis() + 60_000L) {
            return@withLock current
        }

        if (current != null) {
            runCatching { refreshSession(current.refreshToken) }
                .onSuccess {
                    store.saveAuthSession(it)
                    return@withLock it
                }
                .onFailure { store.clearAuthSession() }
        }

        createAnonymousSession().also(store::saveAuthSession)
    }

    private suspend fun createAnonymousSession(): SupabaseAuthSession {
        val response = supabaseAuthRequest(
            path = "/auth/v1/signup",
            body = "{}"
        )
        return response.toAuthSession()
    }

    private suspend fun refreshSession(refreshToken: String): SupabaseAuthSession {
        val response = supabaseAuthRequest(
            path = "/auth/v1/token?grant_type=refresh_token",
            body = JSONObject().put("refresh_token", refreshToken).toString()
        )
        return response.toAuthSession()
    }

    private suspend fun supabaseAuthRequest(path: String, body: String): String = withContext(Dispatchers.IO) {
        val connection = URI("${BuildConfig.SUPABASE_URL.trimEnd('/')}$path")
            .toURL()
            .openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
            connection.setRequestProperty("Authorization", "Bearer ${BuildConfig.SUPABASE_ANON_KEY}")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.doOutput = true
            connection.outputStream.bufferedWriter().use { it.write(body) }

            val status = connection.responseCode
            val responseBody = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()
                ?.use { it.readText() }
                .orEmpty()
            if (status !in 200..299) {
                throw IOException("Supabase auth failed ($status): ${responseBody.take(180)}")
            }
            responseBody
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun request(body: String, accessToken: String): String = withContext(Dispatchers.IO) {
        val connection = URI("${BuildConfig.SUPABASE_URL.trimEnd('/')}/functions/v1/route-eta")
            .toURL()
            .openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
            connection.setRequestProperty("Authorization", "Bearer $accessToken")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.doOutput = true
            connection.outputStream.bufferedWriter().use { it.write(body) }

            val status = connection.responseCode
            val responseBody = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()
                ?.use { it.readText() }
                .orEmpty()
            if (status !in 200..299) {
                throw IOException("Route ETA failed ($status): ${responseBody.take(180)}")
            }
            responseBody
        } finally {
            connection.disconnect()
        }
    }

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
}
