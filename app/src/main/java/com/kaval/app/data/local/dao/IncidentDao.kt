package com.kaval.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.kaval.app.data.local.entities.ActiveEmergencySessionEntity
import com.kaval.app.data.local.entities.IncidentEntity
import com.kaval.app.data.local.entities.IncidentWithContacts
import com.kaval.app.data.local.entities.SmsDeliveryEntity
import com.kaval.app.data.sms.SmsDeliveryStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface IncidentDao {
    @Transaction
    @Query("SELECT * FROM incident_log ORDER BY timestamp DESC")
    fun observeIncidents(): Flow<List<IncidentWithContacts>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(incident: IncidentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSmsDeliveries(statuses: List<SmsDeliveryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActiveEmergencySession(session: ActiveEmergencySessionEntity)

    @Query("SELECT * FROM active_emergency_sessions WHERE slotId = 1 AND lifecycle != 'CLOSED' LIMIT 1")
    suspend fun activeEmergencySession(): ActiveEmergencySessionEntity?

    @Query("DELETE FROM active_emergency_sessions WHERE slotId = 1")
    suspend fun clearActiveEmergencySession()

    /** Each row is one attempt, so a failed part is final: a later part cannot turn it into SENT. */
    @Query("""
        UPDATE sms_deliveries SET
            sentStatus = :status,
            sentAtEpochMillis = :timestamp,
            failureReason = :failureReason,
            resultCode = :resultCode
        WHERE incidentId = :incidentId AND contactId = :contactId AND messageType = :messageType
            AND sentStatus != 'FAILED'
    """)
    suspend fun updateSentStatus(
        incidentId: Long,
        contactId: Long,
        messageType: String,
        status: String,
        timestamp: Long,
        failureReason: String?,
        resultCode: Int
    )

    /** The message counts as delivered only once every part has its own confirmation. */
    @Query("""
        UPDATE sms_deliveries SET
            deliveredParts = deliveredParts | :partBit,
            deliveryStatus = CASE
                WHEN (deliveredParts | :partBit) = :allParts THEN 'DELIVERED'
                ELSE deliveryStatus
            END,
            deliveredAtEpochMillis = CASE
                WHEN (deliveredParts | :partBit) = :allParts THEN :timestamp
                ELSE deliveredAtEpochMillis
            END
        WHERE incidentId = :incidentId AND contactId = :contactId AND messageType = :messageType
            AND sentStatus != 'FAILED' AND deliveryStatus != 'NOT_DELIVERED'
    """)
    suspend fun markPartDelivered(
        incidentId: Long,
        contactId: Long,
        messageType: String,
        partBit: Long,
        allParts: Long,
        timestamp: Long
    )

    @Query("""
        UPDATE sms_deliveries SET
            deliveryStatus = :status,
            failureReason = CASE
                WHEN :status = 'NOT_DELIVERED' THEN 'The carrier reported that the message was not delivered'
                ELSE failureReason
            END
        WHERE incidentId = :incidentId AND contactId = :contactId AND messageType = :messageType
            AND sentStatus != 'FAILED' AND deliveryStatus NOT IN ('DELIVERED', 'NOT_DELIVERED')
    """)
    suspend fun markPartNotConfirmed(
        incidentId: Long,
        contactId: Long,
        messageType: String,
        status: String
    )

    @Query("UPDATE incident_log SET audioFilePath = :path WHERE id = :incidentId")
    suspend fun updateAudioFilePath(incidentId: Long, path: String?)

    @Query("""
        UPDATE incident_log SET
            sentCount = (SELECT COUNT(*) FROM sms_deliveries WHERE incidentId = :incidentId AND sentStatus = 'SENT'),
            deliveredCount = (SELECT COUNT(*) FROM sms_deliveries WHERE incidentId = :incidentId AND deliveryStatus = 'DELIVERED'),
            failedCount = (SELECT COUNT(*) FROM sms_deliveries WHERE incidentId = :incidentId AND sentStatus = 'FAILED'),
            contactsNotified = (SELECT COUNT(*) FROM sms_deliveries WHERE incidentId = :incidentId AND sentStatus = 'SENT'),
            smsStatus = CASE
                WHEN (SELECT COUNT(*) FROM sms_deliveries WHERE incidentId = :incidentId AND sentStatus = 'FAILED') = contactsAttempted THEN 'failed'
                WHEN (SELECT COUNT(*) FROM sms_deliveries WHERE incidentId = :incidentId AND deliveryStatus = 'DELIVERED') = contactsAttempted THEN 'delivered'
                WHEN (SELECT COUNT(*) FROM sms_deliveries WHERE incidentId = :incidentId AND sentStatus = 'SENT') > 0 THEN 'sent'
                ELSE 'queued'
            END
        WHERE id = :incidentId
    """)
    suspend fun refreshSummary(incidentId: Long)

    @Transaction
    suspend fun updateSentAndSummary(
        incidentId: Long,
        contactId: Long,
        messageType: String,
        status: String,
        failureReason: String?,
        resultCode: Int
    ) {
        updateSentStatus(incidentId, contactId, messageType, status, System.currentTimeMillis(), failureReason, resultCode)
        refreshSummary(incidentId)
    }

    @Transaction
    suspend fun updateDeliveryAndSummary(
        incidentId: Long,
        contactId: Long,
        messageType: String,
        status: String,
        partIndex: Int,
        partCount: Int
    ) {
        if (status == SmsDeliveryStatus.DELIVERED) {
            markPartDelivered(
                incidentId = incidentId,
                contactId = contactId,
                messageType = messageType,
                partBit = 1L shl partIndex,
                allParts = (1L shl partCount) - 1L,
                timestamp = System.currentTimeMillis()
            )
        } else {
            markPartNotConfirmed(incidentId, contactId, messageType, status)
        }
        refreshSummary(incidentId)
    }

    /** Called when the user ends SOS. Until then every record of the incident is kept from cleanup. */
    @Query("UPDATE incident_log SET status = 'Completed' WHERE status = 'Active'")
    suspend fun completeActiveIncidents()

    @Query("""
        UPDATE incident_log SET
            permissionStatus = 'granted',
            smsStatus = 'queued',
            errorReason = NULL
        WHERE id = :incidentId AND permissionStatus = 'denied'
    """)
    suspend fun markSmsPermissionGranted(incidentId: Long): Int

    /** Applies [transform] to the stored session, unless it has been closed or replaced meanwhile. */
    @Transaction
    suspend fun updateActiveEmergencySession(
        incidentId: Long,
        transform: (ActiveEmergencySessionEntity) -> ActiveEmergencySessionEntity?
    ): Boolean {
        val current = activeEmergencySession()?.takeIf { it.incidentId == incidentId } ?: return false
        transform(current)?.let { upsertActiveEmergencySession(it) }
        return true
    }

    @Query("DELETE FROM sms_deliveries WHERE incidentId IN (SELECT id FROM incident_log WHERE timestamp < :cutoff AND status != 'Active' AND audioFilePath IS NULL)")
    suspend fun deleteSmsDeliveriesBefore(cutoff: Long)

    @Query("DELETE FROM incident_log WHERE timestamp < :cutoff AND status != 'Active' AND audioFilePath IS NULL")
    suspend fun deleteCompletedIncidentsBefore(cutoff: Long)

    // An incident with a recording is kept, like in the scheduled cleanup:
    // deleting the row would strand the audio file where nobody can reach it.
    @Query("DELETE FROM sms_deliveries WHERE incidentId IN (SELECT id FROM incident_log WHERE status != 'Active' AND audioFilePath IS NULL)")
    suspend fun deleteSmsDeliveriesForInactiveIncidents()

    @Query("DELETE FROM incident_log WHERE status != 'Active' AND audioFilePath IS NULL")
    suspend fun deleteInactiveIncidents()

    @Transaction
    suspend fun deleteOldCompletedLogs(cutoff: Long) {
        deleteSmsDeliveriesBefore(cutoff)
        deleteCompletedIncidentsBefore(cutoff)
    }

    @Transaction
    suspend fun clearInactiveLogs() {
        deleteSmsDeliveriesForInactiveIncidents()
        deleteInactiveIncidents()
    }
}
