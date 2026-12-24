package com.kaval.app.data.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmsReportTest {

    @Test
    fun onlyACompletedReportMeansDelivered() {
        assertEquals(SmsDeliveryStatus.DELIVERED, smsDeliveryStatus(0x00))
        for (status in 0x01..0xFF) {
            assert(smsDeliveryStatus(status) != SmsDeliveryStatus.DELIVERED) { "TP-Status $status" }
        }
    }

    @Test
    fun carrierStillTryingChangesNothing() {
        assertNull(smsDeliveryStatus(0x20))
        assertNull(smsDeliveryStatus(0x3F))
    }

    @Test
    fun permanentFailuresAreNotDelivered() {
        assertEquals(SmsDeliveryStatus.NOT_DELIVERED, smsDeliveryStatus(0x40))
        assertEquals("expired", SmsDeliveryStatus.NOT_DELIVERED, smsDeliveryStatus(0x46))
    }

    @Test
    fun missingOrUnreadableReportIsUnknown() {
        assertEquals(SmsDeliveryStatus.UNKNOWN, smsDeliveryStatus(null))
        assertEquals("forwarded, delivery not confirmed", SmsDeliveryStatus.UNKNOWN, smsDeliveryStatus(0x01))
    }
}
