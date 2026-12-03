package com.autoflow.moneymanager.engine.upi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class UpiNoteBufferTest {

    @Before
    fun setup() {
        UpiNoteBuffer.clearAll()
    }

    @Test
    fun testExactAmountMatchConsumesNoteOnce() {
        val now = 1_000_000L
        UpiNoteBuffer.recordNote("Evening snacks", amount = 150.0, packageName = "com.phonepe.app", nowMs = now)
        UpiNoteBuffer.recordNote("Cab ride", amount = 320.0, packageName = "com.dreamplug.androidapp", nowMs = now + 1000)

        val matched = UpiNoteBuffer.consumeMatch(amount = 150.0, nowMs = now + 5_000L)
        assertNotNull(matched)
        assertEquals("Evening snacks", matched!!.note)

        // Already consumed -> second call returns null
        assertNull(UpiNoteBuffer.consumeMatch(amount = 150.0, nowMs = now + 6_000L))
    }

    @Test
    fun testDraftOverwriteWhileTypingKeepsFinalNote() {
        val now = 2_000_000L
        UpiNoteBuffer.recordNote("Ch", amount = 85.0, packageName = "net.one97.paytm", nowMs = now)
        UpiNoteBuffer.recordNote("Chai point", amount = 85.0, packageName = "net.one97.paytm", nowMs = now + 2_000L)

        val matched = UpiNoteBuffer.consumeMatch(amount = 85.0, nowMs = now + 10_000L)
        assertNotNull(matched)
        assertEquals("Chai point", matched!!.note)
    }

    @Test
    fun testFiltersOutPasswordsAmountsVpasAndSearch() {
        assertTrue(UpiNoteBuffer.shouldIgnoreField("1234", "Enter PIN", "pin_input", isPassword = false))
        assertTrue(UpiNoteBuffer.shouldIgnoreField("secret", "", "password", isPassword = true))
        assertTrue(UpiNoteBuffer.shouldIgnoreField("250.00", "Enter amount", "amount", isPassword = false))
        assertTrue(UpiNoteBuffer.shouldIgnoreField("ramesh@okhdfc", "UPI ID", "vpa_box", isPassword = false))
        assertTrue(UpiNoteBuffer.shouldIgnoreField("9876543210", "Mobile number", "phone", isPassword = false))
        assertFalse(UpiNoteBuffer.shouldIgnoreField("Office lunch", "Add a note", "note_et", isPassword = false))
    }

    @Test
    fun testExtractsRupeeAmountExcludingPhoneNumbers() {
        val texts = listOf("Pay Ramesh +91 9876543210", "₹ 1,240.50", "Proceed to Pay")
        assertEquals(1240.50, UpiNoteBuffer.extractBestAmount(texts)!!, 0.001)
    }

    @Test
    fun testAllowedPackageChecksBuiltInAndCustomApps() {
        assertTrue(UpiAppCatalog.isPackageAllowed("com.dreamplug.androidapp", emptySet()))
        assertTrue(UpiAppCatalog.isPackageAllowed("in.gokiwi.kiwitpap", emptySet()))
        assertTrue(UpiAppCatalog.isPackageAllowed("co.popclub.app", emptySet()))
        assertTrue(UpiAppCatalog.isPackageAllowed("com.csam.icici.bank.imobile", emptySet()))
        assertTrue(UpiAppCatalog.isPackageAllowed("com.idfcfirstbank.optimus", emptySet()))
        assertFalse(UpiAppCatalog.isPackageAllowed("com.whatsapp", emptySet()))
        assertTrue(UpiAppCatalog.isPackageAllowed("com.whatsapp", setOf("com.whatsapp")))
    }
}
