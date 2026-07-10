package com.kaval.app.data.remote

import android.content.Context
import com.kaval.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI

data class RouteEtaResult(
    val distanceKm: Double,
    val etaMinutes: Int,
    val source: String,
    val approximate: Boolean,
    val routePoints: List<RoutePoint> = emptyList()
)

data class RoutePoint(
    val latitude: Double,
    val longitude: Double
)

data class DestinationSuggestion(
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val distanceKm: Double? = null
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
        val response = requestFunction("route-eta", body.toString(), session.accessToken)
        val json = JSONObject(response)
        RouteEtaResult(
            distanceKm = json.getDouble("distanceKm"),
            etaMinutes = json.getInt("etaMinutes"),
            source = json.optString("source", "route service"),
            approximate = json.optBoolean("approximate", false),
            routePoints = json.optJSONArray("routeCoordinates").toRoutePoints()
        )
    }

    suspend fun searchDestinations(
        query: String,
        nearLatitude: Double?,
        nearLongitude: Double?
    ): Result<List<DestinationSuggestion>> = runCatching {
        require(isConfigured) { "Destination search backend is not configured." }
        require(query.trim().length >= 3) { "Enter at least 3 characters to search." }
        val session = authenticatedSession()
        val body = JSONObject()
            .put("query", query.trim())
            .put("nearLat", nearLatitude ?: JSONObject.NULL)
            .put("nearLng", nearLongitude ?: JSONObject.NULL)
        val response = requestFunction("destination-search", body.toString(), session.accessToken)
        val suggestions = JSONObject(response).optJSONArray("suggestions") ?: JSONArray()
        List(suggestions.length()) { index ->
            val item = suggestions.getJSONObject(index)
            DestinationSuggestion(
                name = item.optString("name", "Selected destination"),
                address = item.optString("address", "Address unavailable"),
                latitude = item.getDouble("latitude"),
                longitude = item.getDouble("longitude"),
                distanceKm = if (item.isNull("distanceKm")) null else item.optDouble("distanceKm")
            )
        }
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

    private suspend fun requestFunction(functionName: String, body: String, accessToken: String): String = withContext(Dispatchers.IO) {
        val connection = URI("${BuildConfig.SUPABASE_URL.trimEnd('/')}/functions/v1/$functionName")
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
                val label = when (functionName) {
                    "destination-search" -> "Destination search"
                    "route-eta" -> "Route ETA"
                    else -> functionName
                }
                val deploymentHint = when {
                    status == 404 && functionName == "destination-search" ->
                        "Destination search backend is not deployed yet."
                    status == 404 && functionName == "route-eta" ->
                        "Route ETA backend is not deployed yet."
                    else -> "$label failed ($status): ${responseBody.take(180)}"
                }
                throw IOException(deploymentHint)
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

    private fun JSONArray?.toRoutePoints(): List<RoutePoint> {
        if (this == null) return emptyList()
        return List(length()) { index ->
            val item = getJSONObject(index)
            RoutePoint(
                latitude = item.getDouble("latitude"),
                longitude = item.getDouble("longitude")
            )
        }
    }
}
