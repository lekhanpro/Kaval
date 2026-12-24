package com.kaval.app.data.sms

/** `sentStatus` values stored in `sms_deliveries`. */
object SmsSentStatus {
    const val SENT = "SENT"
    const val FAILED = "FAILED"
}

/** `deliveryStatus` values stored in `sms_deliveries`. */
object SmsDeliveryStatus {
    const val DELIVERED = "DELIVERED"
    const val NOT_DELIVERED = "NOT_DELIVERED"
    const val UNKNOWN = "DELIVERY_UNKNOWN"
}

/**
 * What a carrier status report proves about one SMS part.
 *
 * Android fires the delivery intent with RESULT_OK for every report, including
 * "expired" and "rejected"; the outcome is only in the report's TP-Status
 * (3GPP TS 23.040, 9.2.3.15).
 *
 * @param tpStatus the TP-Status, or null when no readable GSM report came with
 *   the intent.
 * @return the status to store, or null while the carrier is still trying.
 */
fun smsDeliveryStatus(tpStatus: Int?): String? = when (tpStatus) {
    null -> SmsDeliveryStatus.UNKNOWN
    0 -> SmsDeliveryStatus.DELIVERED
    in 0x20..0x3F -> null
    in 0x40..0x7F -> SmsDeliveryStatus.NOT_DELIVERED
    else -> SmsDeliveryStatus.UNKNOWN
}
