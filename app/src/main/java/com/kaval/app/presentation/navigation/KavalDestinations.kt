package com.kaval.app.presentation.navigation

object KavalRoutes {
    const val Home = "home"
    const val Map = "map"
    const val Helpline = "helpline"
    const val Contacts = "contacts"
    const val Activity = "activity"
    const val Settings = "settings"
    const val Profile = "profile"
    const val Appearance = "appearance"
    const val MedicalInfo = "medical_info"
    const val SosSettings = "sos_settings"
    const val GuardianSettings = "guardian_settings"
    const val SafetyPreferences = "safety_preferences"
    const val Permissions = "permissions"
    const val PrivacyData = "privacy_data"
    const val TestSos = "test_sos"
    const val About = "about"
    const val JourneySearch = "journey_search"
    const val FakeCall = "fake_call"
    const val Countdown = "countdown"
    const val EmergencyIncidentArg = "incidentId"
    const val EmergencyModePattern = "emergency_mode/{$EmergencyIncidentArg}"

    fun emergencyMode(incidentId: Long): String {
        require(incidentId > 0L) { "Emergency incident id must be positive" }
        return "emergency_mode/$incidentId"
    }
}