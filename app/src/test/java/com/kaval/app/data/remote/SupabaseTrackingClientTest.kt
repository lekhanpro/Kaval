package com.kaval.app.data.remote

import android.content.Context
import android.content.SharedPreferences
import com.kaval.app.domain.model.KavalLocation
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Instant

/** Runs against an in-memory stand-in for Supabase. No test touches the network. */
@OptIn(ExperimentalCoroutinesApi::class)
class SupabaseTrackingClientTest {

    private class Request(val method: String, val path: String, val accessToken: String, val body: String)

    private val requests = mutableListOf<Request>()
    private val rows = mutableMapOf<String, JSONObject>()
    private var signups = 0
    private var beforeRequest: suspend (Request) -> Unit = {}

    private val transport = SupabaseTransport { method, path, accessToken, body, _ ->
        val request = Request(method, path, accessToken, body)
        requests += request
        beforeRequest(request)
        when {
            path == "/auth/v1/signup" -> authSession("user-${++signups}")
            path.startsWith("/auth/v1/token") -> authSession("user-$signups")
            path.startsWith("/rest/v1/journey_sessions?on_conflict=session_token") -> {
                val row = JSONArray(body).getJSONObject(0)
                rows[row.getString("session_token")] = row
                ""
            }
            method == "PATCH" -> {
                val token = Regex("session_token=eq\\.(\\w+)").find(path)!!.groupValues[1]
                val user = Regex("user_id=eq\\.([\\w-]+)").find(path)!!.groupValues[1]
                val row = rows[token]?.takeIf { it.getString("user_id") == user }
                val change = JSONObject(body)
                row?.let { change.keys().forEach { key -> it.put(key, change.get(key)) } }
                if (row == null) "[]" else "[{}]"
            }
            else -> ""
        }
    }
    private val preferences = InMemoryPreferences()
    private val store = SupabaseSessionStore(
        mockk<Context> { every { getSharedPreferences(any(), any()) } returns preferences.mock }
    )
    private val client = SupabaseTrackingClient(store, transport)

    private fun location(timestampMillis: Long) = KavalLocation(12.5, 77.5, 9.6f, timestampMillis, "test", "link")

    @Test
    fun oldFixIsSentWithTheTimeItWasTaken() = runTest {
        val takenAt = System.currentTimeMillis() - 3_600_000L

        client.startEmergencySession("abc", "Test User", location(takenAt)).getOrThrow()
        assertEquals(Instant.ofEpochMilli(takenAt).toString(), rows.getValue("abc").getString("last_updated_at"))

        client.updateLocation("abc", location(takenAt + 1_000L)).getOrThrow()
        assertEquals(Instant.ofEpochMilli(takenAt + 1_000L).toString(), rows.getValue("abc").getString("last_updated_at"))
    }

    @Test
    fun retryAfterLostResponseKeepsTheSameSession() = runTest {
        beforeRequest = { if (it.path.contains("on_conflict=session_token")) throw IOException("timeout") }
        assertTrue(client.startEmergencySession("abc", "Test User", null).isFailure)

        beforeRequest = {}
        assertTrue(client.startEmergencySession("abc", "Test User", null).isSuccess)
        assertEquals(setOf("abc"), rows.keys)
        assertFalse("No fix must not be sent as a fix", rows.getValue("abc").has("last_lat"))
    }

    @Test
    fun updateThatMatchesNoRowIsNotReportedAsSuccess() = runTest {
        assertTrue(client.updateLocation("missing", location(System.currentTimeMillis())).isFailure)
    }

    @Test
    fun networkFailureDuringTokenRefreshKeepsTheIdentityThatOwnsTheSession() = runTest {
        client.startEmergencySession("abc", "Test User", null).getOrThrow()
        expireAccessToken()

        beforeRequest = { throw IOException("offline") }
        assertTrue(client.updateLocation("abc", location(System.currentTimeMillis())).isFailure)
        beforeRequest = {}

        client.updateLocation("abc", location(System.currentTimeMillis())).getOrThrow()
        assertEquals(1, signups)
    }

    @Test
    fun rejectedRefreshTokenCreatesANewIdentity() = runTest {
        client.startEmergencySession("abc", "Test User", null).getOrThrow()
        expireAccessToken()
        beforeRequest = { if (it.path.startsWith("/auth/v1/token")) throw SupabaseHttpException(400, "refresh_token_not_found") }

        client.startEmergencySession("def", "Test User", null).getOrThrow()

        assertEquals(2, signups)
    }

    @Test
    fun endingOfflineIsFinishedLaterAndNeverForgotten() = runTest {
        client.startEmergencySession("abc", "Test User", null).getOrThrow()

        beforeRequest = { throw IOException("offline") }
        assertTrue(client.completeActiveSession().isFailure)
        assertNull("An ended session must not be linked in later messages", client.activeTrackingToken())
        assertEquals("emergency", rows.getValue("abc").getString("status"))

        beforeRequest = {}
        SupabaseTrackingClient(store, transport).endPendingSessions().getOrThrow()
        assertEquals("completed", rows.getValue("abc").getString("status"))

        val requestsSoFar = requests.size
        client.endPendingSessions().getOrThrow()
        assertEquals(requestsSoFar, requests.size)
    }

    @Test
    fun endingASessionThatNeverReachedTheServerDoesNotBlockOthers() = runTest {
        beforeRequest = { if (it.path.contains("on_conflict=session_token")) throw IOException("offline") }
        client.startEmergencySession("abc", "Test User", null)
        beforeRequest = {}

        client.completeActiveSession().getOrThrow()

        assertEquals(emptySet<String>(), store.endedTrackingTokens())
    }

    @Test
    fun endingWhileTheStartIsInFlightStillEndsTheSession() = runTest {
        val network = CompletableDeferred<Unit>()
        beforeRequest = { if (it.path.contains("on_conflict=session_token")) network.await() }
        val start = launch { client.startEmergencySession("abc", "Test User", null) }
        runCurrent()

        val end = launch { client.completeActiveSession().getOrThrow() }
        runCurrent()
        start.cancel()
        network.complete(Unit)
        end.join()

        assertEquals("completed", rows.getValue("abc").getString("status"))
        assertNull(client.activeTrackingToken())
    }

    @Test
    fun lateCleanupOfAnEarlierEmergencyKeepsTheNewSession() = runTest {
        client.startEmergencySession("old", "Test User", null).getOrThrow()
        client.startEmergencySession("new", "Test User", null).getOrThrow()

        client.completeSession("old").getOrThrow()

        assertEquals("completed", rows.getValue("old").getString("status"))
        assertEquals("emergency", rows.getValue("new").getString("status"))
        assertEquals("new", client.activeTrackingToken())
    }

    private fun authSession(userId: String) = JSONObject()
        .put("user", JSONObject().put("id", userId))
        .put("access_token", "access")
        .put("refresh_token", "refresh")
        .put("expires_in", 3600)
        .toString()

    private fun expireAccessToken() {
        store.saveAuthSession(store.readAuthSession()!!.copy(expiresAtMillis = 0L))
    }

    private class InMemoryPreferences {
        private val values = mutableMapOf<String, Any?>()
        private val editor = mockk<SharedPreferences.Editor>(relaxed = true).also { editor ->
            every { editor.putString(any(), any()) } answers { values[firstArg()] = secondArg<String?>(); editor }
            every { editor.putLong(any(), any()) } answers { values[firstArg()] = secondArg<Long>(); editor }
            every { editor.putStringSet(any(), any()) } answers { values[firstArg()] = secondArg<Set<String>?>(); editor }
            every { editor.remove(any()) } answers { values.remove(firstArg()); editor }
        }

        val mock = mockk<SharedPreferences> {
            every { getString(any(), any()) } answers { values[firstArg()] as String? ?: secondArg() }
            every { getLong(any(), any()) } answers { values[firstArg()] as Long? ?: secondArg() }
            @Suppress("UNCHECKED_CAST")
            every { getStringSet(any(), any()) } answers { values[firstArg()] as Set<String>? ?: secondArg() }
            every { edit() } returns editor
        }
    }
}
