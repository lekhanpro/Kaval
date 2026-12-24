package com.kaval.app.data.remote

import android.content.Context
import com.kaval.app.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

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
    private val auth = SupabaseAuth(SupabaseSessionStore(context.applicationContext), HttpSupabaseTransport)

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
        val session = auth.authenticatedSession()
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
        val session = auth.authenticatedSession()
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

    private suspend fun requestFunction(functionName: String, body: String, accessToken: String): String = try {
        HttpSupabaseTransport.send("POST", "/functions/v1/$functionName", accessToken, body, prefer = null)
    } catch (error: SupabaseHttpException) {
        val label = when (functionName) {
            "destination-search" -> "Destination search"
            "route-eta" -> "Route ETA"
            else -> functionName
        }
        throw IOException(
            if (error.status == 404) {
                "$label backend is not deployed yet."
            } else {
                "$label failed (${error.status}): ${error.responseBody.take(180)}"
            }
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
