package com.kaval.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.kaval.app.presentation.KavalApp

class MainActivity : ComponentActivity() {
    private val openEmergencyIncidentId = mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openEmergencyIncidentId.value = requestedEmergencyIncidentId(intent)
        enableEdgeToEdge()
        setContent {
            KavalApp(
                openEmergencyIncidentId = openEmergencyIncidentId.value,
                onEmergencyIntentConsumed = { openEmergencyIncidentId.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openEmergencyIncidentId.value = requestedEmergencyIncidentId(intent)
    }

    private fun requestedEmergencyIncidentId(intent: Intent?): Long? {
        if (intent?.getBooleanExtra(EXTRA_OPEN_EMERGENCY, false) != true) return null
        return intent.getLongExtra(EXTRA_INCIDENT_ID, -1L).takeIf { it > 0L }
    }

    companion object {
        const val EXTRA_OPEN_EMERGENCY = "open_emergency"
        const val EXTRA_INCIDENT_ID = "incident_id"
    }
}