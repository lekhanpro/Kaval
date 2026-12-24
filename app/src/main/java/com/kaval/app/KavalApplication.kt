package com.kaval.app

import android.app.Application
import com.kaval.app.BuildConfig
import com.kaval.app.data.datastore.KavalPreferences
import com.kaval.app.data.local.database.KavalDatabase
import com.kaval.app.data.location.LocationTracker
import com.kaval.app.data.maintenance.LogCleanupScheduler
import com.kaval.app.data.repository.KavalRepository
import com.kaval.app.data.remote.SupabaseTrackingClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import org.maplibre.android.WellKnownTileServer

class KavalApplication : Application() {
    /** For writes that must outlive the screen or service that asked for them. */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val database by lazy { KavalDatabase.create(this) }
    val preferences by lazy { KavalPreferences(this) }
    val locationTracker by lazy { LocationTracker(this) }
    val trackingClient by lazy { SupabaseTrackingClient(this) }
    val repository by lazy {
        KavalRepository(
            contactDao = database.trustedContactDao(),
            incidentDao = database.incidentDao(),
            preferences = preferences
        )
    }

    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this, BuildConfig.MAPTILER_KEY, WellKnownTileServer.MapTiler)
        LogCleanupScheduler.schedule(this)
        applicationScope.launch { trackingClient.endPendingSessions() }
    }
}
