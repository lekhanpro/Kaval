package com.kaval.app.data.remote

import com.kaval.app.BuildConfig
import kotlinx.coroutines.Dispatchers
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

class RouteEtaClient {
    val isConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    suspend fun fetchEta(
        startLatitude: Double,
        startLongitude: Double,
        endLatitude: Double,
        endLongitude: Double
    ): Result<RouteEtaResult> = runCatching {
        require(isConfigured) { "Route ETA backend is not configured." }
        val body = JSONObject()
            .put("startLat", startLatitude)
            .put("startLng", startLongitude)
            .put("endLat", endLatitude)
            .put("endLng", endLongitude)
            .put("mode", "driving-car")
        val response = request(body.toString())
        val json = JSONObject(response)
        RouteEtaResult(
            distanceKm = json.getDouble("distanceKm"),
            etaMinutes = json.getInt("etaMinutes"),
            source = json.optString("source", "route service"),
            approximate = json.optBoolean("approximate", false)
        )
    }

    private suspend fun request(body: String): String = withContext(Dispatchers.IO) {
        val connection = URI("${BuildConfig.SUPABASE_URL.trimEnd('/')}/functions/v1/route-eta")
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
                throw IOException("Route ETA failed ($status): ${responseBody.take(180)}")
            }
            responseBody
        } finally {
            connection.disconnect()
        }
    }
}
