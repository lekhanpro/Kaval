package com.kaval.app.domain.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * The text guardians receive. Holds no Android dependencies, so what the app
 * claims in an emergency can be tested directly.
 */
object EmergencySms {
    private const val MAX_CUSTOM_MESSAGE_LENGTH = 120

    fun sosMessage(
        profile: UserProfile,
        location: KavalLocation?,
        trackingUrl: String?,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val profileName = profile.name.trim().ifBlank { "Kaval User" }
        val customMessage = profile.emergencyNote
            .lines()
            .joinToString(" ") { it.trim() }
            .replace(Regex(" +"), " ")
            .trim()
            .ifBlank { "I may be in danger. Please check on me immediately." }
            .take(MAX_CUSTOM_MESSAGE_LENGTH)
        val time = SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.getDefault())
            .apply { this.timeZone = timeZone }
            .format(Date(nowMillis))

        return buildList {
            add("SOS: $profileName needs help.")
            add(customMessage)
            add(locationLine(location, nowMillis) ?: "Location unavailable - GPS off or no signal")
            trackingUrl?.let { add("Live tracking: $it") }
            add("Time: $time")
            add("Sent via Kaval")
        }.joinToString("\n")
    }

    fun updateMessage(
        profile: UserProfile,
        update: String,
        location: KavalLocation?,
        trackingUrl: String?,
        nowMillis: Long
    ): String = buildList {
        add("Kaval emergency update: $update")
        add("User: ${profile.name.ifBlank { "Kaval User" }}")
        add(locationLine(location, nowMillis) ?: "Location: unavailable")
        trackingUrl?.let { add("Live: $it") }
    }.joinToString("\n")

    /** Names the age of a fix that is no longer fresh, so nobody rushes to where the user used to be. */
    fun locationLine(location: KavalLocation?, nowMillis: Long): String? {
        if (location == null) return null
        if (!isStale(location, nowMillis)) return "Location: ${location.mapsLink}"
        val minutes = TimeUnit.MILLISECONDS.toMinutes(nowMillis - location.timestampMillis)
        val age = when {
            minutes < 60 -> "$minutes min"
            minutes < 48 * 60 -> "${minutes / 60} h"
            else -> "${minutes / (24 * 60)} days"
        }
        return "Last known location ($age old): ${location.mapsLink}"
    }

    fun isStale(location: KavalLocation, nowMillis: Long): Boolean =
        nowMillis - location.timestampMillis > EvidencePolicy.Default.locationFreshnessThresholdMillis

    fun normalizePhoneNumber(raw: String): String? {
        val trimmed = raw.trim()
        val digits = trimmed.filter(Char::isDigit)
        return when {
            trimmed.startsWith("+") && digits.length in 8..15 -> "+$digits"
            digits.length == 10 -> "+91$digits"
            digits.length == 11 && digits.startsWith("0") -> "+91${digits.drop(1)}"
            digits.length == 12 && digits.startsWith("91") -> "+$digits"
            digits.length in 8..15 -> "+$digits"
            else -> null
        }
    }
}
