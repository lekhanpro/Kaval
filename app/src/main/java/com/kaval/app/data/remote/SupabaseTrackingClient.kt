package com.kaval.app.data.remote

import android.content.Context
import com.kaval.app.BuildConfig
import com.kaval.app.domain.model.KavalLocation
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.SecureRandom
import java.time.Instant

internal class TrackingSessionNotFoundException : IOException("Tracking session not found")

class SupabaseTrackingClient internal constructor(
    private val store: SupabaseSessionStore,
    private val transport: SupabaseTransport
) {
    constructor(context: Context) : this(
        SupabaseSessionStore(context.applicationContext),
        HttpSupabaseTransport
    )

    private val auth = SupabaseAuth(store, transport)
    private val sessionMutex = Mutex()

    val isBackendConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() &&
            BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    val isGuardianWebConfigured: Boolean
        get() = BuildConfig.GUARDIAN_WEB_BASE_URL.isNotBlank()

    fun newTrackingToken(): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun trackingUrl(token: String): String? {
        if (!isGuardianWebConfigured) return null
        return "${BuildConfig.GUARDIAN_WEB_BASE_URL.trimEnd('/')}/track/$token"
    }

    /**
     * Creates the row the guardian link reads. Safe to repeat: a retry after a
     * lost response updates the same row instead of failing on its token.
     */
    suspend fun startEmergencySession(
        token: String,
        displayName: String,
        location: KavalLocation?
    ): Result<Unit> = runCatching {
        sessionMutex.withLock {
            withContext(NonCancellable) {
                // Recorded first: the row can exist even when the response is
                // lost, and completeActiveSession has to know about it.
                store.activeTrackingToken()?.takeIf { it != token }?.let(store::addEndedTrackingToken)
                store.setActiveTrackingToken(token)

                val session = auth.authenticatedSession()
                upsertProfile(session, displayName)

                val row = JSONObject()
                    .put("user_id", session.userId)
                    .put("destination_name", "Emergency location sharing")
                    .put("status", "emergency")
                    .put("session_token", token)
                if (location != null) row.putLocation(location)
                transport.send(
                    method = "POST",
                    path = "/rest/v1/journey_sessions?on_conflict=session_token",
                    accessToken = session.accessToken,
                    body = JSONArray().put(row).toString(),
                    prefer = "resolution=merge-duplicates,return=minimal"
                )
            }
        }
    }

    suspend fun updateLocation(token: String, location: KavalLocation): Result<Unit> = runCatching {
        patchSession(token, JSONObject().putLocation(location))
    }

    /**
     * Ends the active session. The token stops being the active one at once;
     * if the server cannot be reached it is kept for [endPendingSessions].
     */
    suspend fun completeActiveSession(): Result<Unit> = completeSession(store.activeTrackingToken())

    /** Ends only the session of [token], so that a newer emergency keeps its own. */
    suspend fun completeSession(token: String?): Result<Unit> = runCatching {
        // Recorded before waiting for a request in flight, so that ending SOS
        // is not forgotten if the app is closed meanwhile.
        if (token != null) {
            store.addEndedTrackingToken(token)
            if (store.activeTrackingToken() == token) store.setActiveTrackingToken(null)
        }
        sessionMutex.withLock { endSessions() }
    }

    /** Retries sessions that were ended while the phone was offline. */
    suspend fun endPendingSessions(): Result<Unit> = runCatching {
        if (store.endedTrackingTokens().isNotEmpty()) sessionMutex.withLock { endSessions() }
    }

    fun activeTrackingToken(): String? = store.activeTrackingToken()

    private suspend fun endSessions() {
        for (token in store.endedTrackingTokens()) {
            try {
                patchSession(
                    token,
                    JSONObject()
                        .put("status", "completed")
                        .put("expires_at", Instant.now().toString())
                )
            } catch (_: TrackingSessionNotFoundException) {
                // It never reached the server, so there is nothing to end.
            }
            store.removeEndedTrackingToken(token)
        }
    }

    private suspend fun patchSession(token: String, body: JSONObject) {
        val session = auth.authenticatedSession()
        val updated = transport.send(
            method = "PATCH",
            path = "/rest/v1/journey_sessions?session_token=eq.$token&user_id=eq.${session.userId}&select=status",
            accessToken = session.accessToken,
            body = body.toString(),
            prefer = "return=representation"
        )
        // Supabase answers 200 with an empty list when no row matched. The
        // guardian's page did not change, so that is not a success.
        if (JSONArray(updated).length() == 0) throw TrackingSessionNotFoundException()
    }

    /** Sends when the fix was taken, so an old fix is never shown as current. */
    private fun JSONObject.putLocation(location: KavalLocation): JSONObject = this
        .put("last_lat", location.latitude)
        .put("last_lng", location.longitude)
        .put("last_accuracy_meters", location.accuracyMeters?.toInt() ?: JSONObject.NULL)
        .put(
            "last_updated_at",
            Instant.ofEpochMilli(location.timestampMillis.coerceAtMost(System.currentTimeMillis())).toString()
        )

    private suspend fun upsertProfile(session: SupabaseAuthSession, displayName: String) {
        val body = JSONArray().put(
            JSONObject()
                .put("id", session.userId)
                .put("display_name", displayName.ifBlank { "Kaval User" })
        )
        transport.send(
            method = "POST",
            path = "/rest/v1/users?on_conflict=id",
            accessToken = session.accessToken,
            body = body.toString(),
            prefer = "resolution=merge-duplicates,return=minimal"
        )
    }
}
