package com.kaval.app.data.datastore

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kaval.app.domain.model.AppearanceSettings
import com.kaval.app.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kavalDataStore by preferencesDataStore("kaval_preferences")

class KavalPreferences(private val context: Context) {
    val demoMode: Flow<Boolean> = context.kavalDataStore.data.map { it[Keys.demoMode] ?: true }
    val audioEvidenceEnabled: Flow<Boolean> = context.kavalDataStore.data.map {
        it[Keys.audioEvidenceEnabled] ?: true
    }
    val liveLinkSharingEnabled: Flow<Boolean> = context.kavalDataStore.data.map {
        it[Keys.liveLinkSharingEnabled] ?: true
    }
    val logRetentionDays: Flow<Int> = context.kavalDataStore.data.map { it[Keys.logRetentionDays] ?: 28 }

    val profile: Flow<UserProfile> = context.kavalDataStore.data.map {
        UserProfile(
            name = it[Keys.name] ?: "Kaval User",
            phoneNumber = it[Keys.phone] ?: "",
            emergencyNote = it[Keys.emergencyNote]
                ?: "I may be in danger. Please check on me immediately.",
            bloodGroup = it[Keys.bloodGroup],
            allergies = it[Keys.allergies],
            medicalConditions = it[Keys.medicalConditions],
            currentMedication = it[Keys.currentMedication],
            medicalNote = it[Keys.medicalNote],
            doctorContact = it[Keys.doctorContact],
            diabetesOrOtherCondition = it[Keys.diabetesOrOtherCondition]
        )
    }

    val appearance: Flow<AppearanceSettings> = context.kavalDataStore.data.map {
        val savedVisualStyle = when (it[Keys.visualStyle]) {
            "Calm Blue", "Deep Violet", "Forest Green" -> "Calm Tone Theme"
            "Rose Safety" -> "Warm Safety Theme"
            "Minimal Mono" -> "Minimalist Theme"
            "High Contrast" -> "High-Contrast Emergency Theme"
            else -> it[Keys.visualStyle] ?: "Calm Tone Theme"
        }
        AppearanceSettings(
            themeMode = it[Keys.themeMode] ?: "System Default",
            visualStyle = savedVisualStyle,
            sosButtonStyle = it[Keys.sosButtonStyle] ?: "Comfortable",
            colorIntensity = it[Keys.colorIntensity] ?: "Balanced",
            motionLevel = it[Keys.motionLevel] ?: "Standard Motion",
            textSize = it[Keys.textSize] ?: "Standard"
        )
    }

    suspend fun setDemoMode(enabled: Boolean) {
        context.kavalDataStore.edit { it[Keys.demoMode] = enabled }
    }

    suspend fun setAudioEvidenceEnabled(enabled: Boolean) {
        context.kavalDataStore.edit { it[Keys.audioEvidenceEnabled] = enabled }
    }

    suspend fun setLiveLinkSharingEnabled(enabled: Boolean) {
        context.kavalDataStore.edit { it[Keys.liveLinkSharingEnabled] = enabled }
    }

    suspend fun setLogRetentionDays(days: Int) {
        context.kavalDataStore.edit { it[Keys.logRetentionDays] = if (days == 90) 90 else 28 }
    }

    suspend fun saveProfile(profile: UserProfile) {
        context.kavalDataStore.edit {
            it[Keys.name] = profile.name
            it[Keys.phone] = profile.phoneNumber
            it[Keys.emergencyNote] = profile.emergencyNote
            it[Keys.bloodGroup] = profile.bloodGroup.orEmpty()
            it[Keys.allergies] = profile.allergies.orEmpty()
            it[Keys.medicalConditions] = profile.medicalConditions.orEmpty()
            it[Keys.currentMedication] = profile.currentMedication.orEmpty()
            it[Keys.medicalNote] = profile.medicalNote.orEmpty()
            it[Keys.doctorContact] = profile.doctorContact.orEmpty()
            it[Keys.diabetesOrOtherCondition] = profile.diabetesOrOtherCondition.orEmpty()
        }
    }

    suspend fun saveAppearance(settings: AppearanceSettings) {
        context.kavalDataStore.edit {
            it[Keys.themeMode] = settings.themeMode
            it[Keys.visualStyle] = settings.visualStyle
            it[Keys.sosButtonStyle] = settings.sosButtonStyle
            it[Keys.colorIntensity] = settings.colorIntensity
            it[Keys.motionLevel] = settings.motionLevel
            it[Keys.textSize] = settings.textSize
        }
    }

    private object Keys {
        val demoMode = booleanPreferencesKey("demo_mode")
        val audioEvidenceEnabled = booleanPreferencesKey("audio_evidence_enabled")
        val liveLinkSharingEnabled = booleanPreferencesKey("live_link_sharing_enabled")
        val logRetentionDays = intPreferencesKey("log_retention_days")
        val name = stringPreferencesKey("profile_name")
        val phone = stringPreferencesKey("profile_phone")
        val emergencyNote = stringPreferencesKey("profile_emergency_note")
        val bloodGroup = stringPreferencesKey("profile_blood_group")
        val allergies = stringPreferencesKey("profile_allergies")
        val medicalConditions = stringPreferencesKey("profile_medical_conditions")
        val currentMedication = stringPreferencesKey("profile_current_medication")
        val medicalNote = stringPreferencesKey("profile_medical_note")
        val doctorContact = stringPreferencesKey("profile_doctor_contact")
        val diabetesOrOtherCondition = stringPreferencesKey("profile_diabetes_or_other_condition")
        val themeMode = stringPreferencesKey("theme_mode")
        val visualStyle = stringPreferencesKey("visual_style")
        val sosButtonStyle = stringPreferencesKey("sos_button_style")
        val colorIntensity = stringPreferencesKey("color_intensity")
        val motionLevel = stringPreferencesKey("motion_level")
        val textSize = stringPreferencesKey("text_size")
    }
}
