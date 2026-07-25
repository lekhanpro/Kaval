package com.kaval.app.domain.model

/**
 * Stage 9 discreet and silent-passive output policy.
 *
 * Decides *which output channels are permitted* for the current interaction
 * mode, so "no voice, alarm, flash, or unexpected sound in discreet/silent
 * mode" is a single testable rule instead of a property scattered across
 * composables.
 *
 * Holds no Android dependencies and reads no clock: it is a pure projection of
 * [EmergencySessionState], so a recreated screen derives the identical policy
 * from the restored state.
 *
 * Enforcing the policy is the caller's job — the UI asks [permits] before it
 * renders anything that would speak, sound, flash, or vibrate.
 */
data class EmergencyOutputPolicy(
    val voiceAllowed: Boolean,
    val alarmAllowed: Boolean,
    val notificationSoundAllowed: Boolean,
    val vibrationAllowed: Boolean,
    val screenFlashAllowed: Boolean,
    val nonessentialQuestionsAllowed: Boolean,
    val verboseAccessibilityAllowed: Boolean
) {
    fun permits(channel: OutputChannel): Boolean = when (channel) {
        OutputChannel.VOICE -> voiceAllowed
        OutputChannel.ALARM_SOUND -> alarmAllowed
        OutputChannel.NOTIFICATION_SOUND -> notificationSoundAllowed
        OutputChannel.VIBRATION -> vibrationAllowed
        OutputChannel.SCREEN_FLASH -> screenFlashAllowed
    }

    /** Every channel this policy forbids. Useful for asserting silence wholesale. */
    val silencedChannels: Set<OutputChannel>
        get() = OutputChannel.entries.filterNot(::permits).toSet()

    /** True when no channel can produce anything the user or a bystander perceives. */
    val isFullySilent: Boolean
        get() = silencedChannels.size == OutputChannel.entries.size

    companion object {
        /**
         * Projects the policy for [session].
         *
         * [voiceAllowed] deliberately reads `session.voiceOutputAllowed` rather
         * than re-deriving `interactionMode == FULL`. The reducer already owns
         * that decision (it clears the flag on "cannot respond safely" and on
         * inactivity timeout), and a second independent derivation here could
         * drift from it. Use [isVoiceFlagConsistent] to detect drift.
         */
        fun forSession(session: EmergencySessionState): EmergencyOutputPolicy {
            val mode = session.interactionMode
            val audible = mode == InteractionMode.FULL
            return EmergencyOutputPolicy(
                voiceAllowed = session.voiceOutputAllowed,
                alarmAllowed = audible,
                notificationSoundAllowed = audible,
                // AUTO_PROTECTION runs before the user has answered, so UNKNOWN
                // keeps the trigger's existing haptic feedback; every mode the
                // user has actually chosen or timed out into is silent.
                vibrationAllowed = audible || mode == InteractionMode.UNKNOWN,
                screenFlashAllowed = audible,
                nonessentialQuestionsAllowed = mode != InteractionMode.SILENT_PASSIVE &&
                    mode != InteractionMode.UNRESPONSIVE,
                verboseAccessibilityAllowed = mode == InteractionMode.FULL ||
                    mode == InteractionMode.UNKNOWN
            )
        }

        /**
         * True when the reducer's `voiceOutputAllowed` flag still agrees with
         * the interaction mode. Only FULL may speak; every other mode must be
         * silent. A false result means the reducer and this policy have drifted
         * and the session should be treated as silent.
         */
        fun isVoiceFlagConsistent(session: EmergencySessionState): Boolean =
            session.voiceOutputAllowed == (session.interactionMode == InteractionMode.FULL)
    }
}

/** A channel through which the app could produce perceptible output. */
enum class OutputChannel {
    VOICE,
    ALARM_SOUND,
    NOTIFICATION_SOUND,
    VIBRATION,
    SCREEN_FLASH
}
