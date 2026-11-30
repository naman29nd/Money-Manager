package com.autoflow.moneymanager

import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.engine.sms.SmsParser as BankSmsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Comprehensive JUnit unit tests for [BankSmsParser].
 * Verifies parsing accuracy across major Indian banks (HDFC, SBI, ICICI, Axis),
 * UPI & QR payment providers (Paytm, PhonePe), and ensures robust handling
 * of edge cases such as refunds and non-transaction SMS (OTPs, promotional spam).
 */
class BankSmsParserTest {

    // ------------------------------------------------------------------------
    // 1. HDFC Bank Tests
    // ------------------------------------------------------------------------

    @Test
    fun testHdfcBankDebitSms() {
        // Test HDFC Bank debit SMS ("Rs 150.00 debited from a/c **1234 on 24-OCT-26 to VPA naturalicecream@okhdfcbank...")
        val sms = "Rs 150.00 debited from a/c **1234 on 24-OCT-26 to VPA naturalicecream@okhdfcbank ref 629812. Avl Bal Rs 24,500.00"
        val parsed = BankSmsParser.parse(sms, "VK-HDFCBK")

        assertNotNull("HDFC debit SMS should be parsed", parsed)
        assertEquals(150.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("1234", parsed.accountSuffix)
        assertEquals("HDFC", parsed.accountName)
        assertEquals("Naturalicecream", parsed.merchant)
        assertEquals(24500.0, parsed.balance!!, 0.001)
    }

    @Test
    fun testHdfcBankDebitStandardFormat() {
        val sms = "Rs. 450.00 debited from A/c XX1234 on 24-Oct-26 by UPI to Swiggy UPI Ref 123456. Avail Bal: Rs 15,200.00"
        val parsed = BankSmsParser.parse(sms, "HDFCBK")

        assertNotNull(parsed)
        assertEquals(450.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("1234", parsed.accountSuffix)
        assertEquals("HDFC", parsed.accountName)
        assertEquals("Swiggy", parsed.merchant)
        assertEquals(15200.0, parsed.balance!!, 0.001)
    }

    // ------------------------------------------------------------------------
    // 2. SBI UPI Tests
    // ------------------------------------------------------------------------

    @Test
    fun testSbiUpiDebitSms() {
        // Test SBI UPI debit SMS ("Dear UPI user A/C 9876 debited by 320.0 on 24Oct26 transfer to Swiggy Ref No...")
        val sms = "Dear UPI user A/C 9876 debited by 320.0 on 24Oct26 transfer to Swiggy Ref No 9876543210. Bal: 18450.50"
        val parsed = BankSmsParser.parse(sms, "AD-SBIUPI")

        assertNotNull("SBI UPI debit SMS should be parsed", parsed)
        assertEquals(320.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("9876", parsed.accountSuffix)
        assertEquals("SBI", parsed.accountName)
        assertEquals("Swiggy", parsed.merchant)
        assertEquals(18450.50, parsed.balance!!, 0.001)
    }

    @Test
    fun testSbiAccountCredit() {
        val sms = "Account XX5678 credited with INR 75,000.00 on 24-Oct-26 towards SALARY. Bal Rs 1,12,000"
        val parsed = BankSmsParser.parse(sms, "AD-SBINB")

        assertNotNull(parsed)
        assertEquals(75000.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.INCOME, parsed.type)
        assertEquals("5678", parsed.accountSuffix)
        assertEquals("SBI", parsed.accountName)
        assertEquals("Salary", parsed.merchant)
        assertEquals(112000.0, parsed.balance!!, 0.001)
    }

    // ------------------------------------------------------------------------
    // 3. ICICI Bank Card Swipe Tests
    // ------------------------------------------------------------------------

    @Test
    fun testIciciBankCardSwipe() {
        // Test ICICI Bank Card swipe ("Your ICICI Bank Credit Card XX4001 has been used for INR 1,299.00 at ZOMATO...")
        val sms = "Your ICICI Bank Credit Card XX4001 has been used for INR 1,299.00 at ZOMATO on 24-OCT-26. Available limit: INR 75,000.00"
        val parsed = BankSmsParser.parse(sms, "VM-ICICIB")

        assertNotNull("ICICI card swipe SMS should be parsed", parsed)
        assertEquals(1299.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("4001", parsed.accountSuffix)
        assertEquals("ICICI", parsed.accountName)
        assertEquals("Zomato", parsed.merchant)
        assertEquals(75000.0, parsed.balance!!, 0.001)
    }

    @Test
    fun testIciciCreditCardSpentFormat() {
        val sms = "Spent Rs. 3,450.00 on your ICICI Bank Credit Card ending 9876 at AMAZON on 24-OCT-26. Avail Limit: Rs 95,000"
        val parsed = BankSmsParser.parse(sms, "IM-ICICIB")

        assertNotNull(parsed)
        assertEquals(3450.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("9876", parsed.accountSuffix)
        assertEquals("ICICI", parsed.accountName)
        assertEquals("Amazon", parsed.merchant)
    }

    // ------------------------------------------------------------------------
    // 4. Axis Bank Tests
    // ------------------------------------------------------------------------

    @Test
    fun testAxisBankDebitAlert() {
        // Test Axis Bank debit alert
        val sms = "Alert: INR 540.00 debited from Axis Bank A/c no. XX7890 on 24-10-2026 14:30:00 at STARBUCKS. Avl Bal: INR 12,450.00"
        val parsed = BankSmsParser.parse(sms, "AXISBK")

        assertNotNull("Axis Bank debit alert should be parsed", parsed)
        assertEquals(540.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("7890", parsed.accountSuffix)
        assertEquals("AXIS", parsed.accountName)
        assertEquals("Starbucks", parsed.merchant)
        assertEquals(12450.0, parsed.balance!!, 0.001)
    }

    @Test
    fun testAxisBankTowardsMerchant() {
        val sms = "Axis Bank: Rs 2,500.00 debited from A/c XX3456 on 24-Oct-26 towards Reliance Fresh. Available balance: Rs 45,000.00"
        val parsed = BankSmsParser.parse(sms, "AXISBK")

        assertNotNull(parsed)
        assertEquals(2500.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("3456", parsed.accountSuffix)
        assertEquals("AXIS", parsed.accountName)
        assertEquals("Reliance Fresh", parsed.merchant)
        assertEquals(45000.0, parsed.balance!!, 0.001)
    }

    // ------------------------------------------------------------------------
    // 5. Paytm / PhonePe QR Code Payment Alerts
    // ------------------------------------------------------------------------

    @Test
    fun testPaytmQrCodePaymentAlert() {
        // Test Paytm QR code payment alert
        val sms = "Paid Rs. 250.00 to Sharma General Store using Paytm on 24 Oct. Txn ID: 981273. Avl Bal: Rs 1,450.00"
        val parsed = BankSmsParser.parse(sms, "PAYTM")

        assertNotNull("Paytm payment alert should be parsed", parsed)
        assertEquals(250.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("Sharma General Store", parsed.merchant)
        assertEquals("PAYTM", parsed.accountName)
        assertEquals(1450.0, parsed.balance!!, 0.001)
    }

    @Test
    fun testPaytmUpiFromBank() {
        val sms = "Paid successfully to Blue Tokai Coffee Roasters Rs 380 via Paytm UPI from HDFC Bank A/c XX5678 on 24-10-26"
        val parsed = BankSmsParser.parse(sms, "PAYTM")

        assertNotNull(parsed)
        assertEquals(380.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("5678", parsed.accountSuffix)
        assertEquals("Blue Tokai Coffee Roasters", parsed.merchant)
    }

    @Test
    fun testPhonePeQrCodePaymentAlert() {
        // Test PhonePe QR code payment alert
        val sms = "Paid Rs. 180 to Chai Point using PhonePe from HDFC Bank A/c **4321 on 24-Oct-26. Txn Ref: T261024"
        val parsed = BankSmsParser.parse(sms, "PhonePe")

        assertNotNull("PhonePe payment alert should be parsed", parsed)
        assertEquals(180.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("Chai Point", parsed.merchant)
        assertEquals("4321", parsed.accountSuffix)
    }

    // ------------------------------------------------------------------------
    // 6. Edge Cases: Refunds & Non-Transaction Messages
    // ------------------------------------------------------------------------

    @Test
    fun testRefundCreditAlert() {
        // Test refund: should be marked as INCOME
        val sms = "Dear Customer, refund of Rs 499.00 from Amazon Pay has been credited to your HDFC Bank A/C ending 1234 on 24-OCT. Avl Bal: Rs 15,200.00"
        val parsed = BankSmsParser.parse(sms, "VK-HDFCBK")

        assertNotNull("Refund SMS should be parsed", parsed)
        assertEquals(499.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.INCOME, parsed.type)
        assertEquals("1234", parsed.accountSuffix)
        assertEquals("Amazon Pay", parsed.merchant)
        assertEquals(15200.0, parsed.balance!!, 0.001)
    }

    @Test
    fun testOtpMessageReturnsNull() {
        // Non-transaction SMS with OTP should return null
        val sms = "458921 is your OTP for transaction of INR 1,299.00 on ICICI Bank Card XX4001 at ZOMATO. Do not share OTP with anyone."
        val parsed = BankSmsParser.parse(sms, "ICICIB")

        assertNull("Transaction OTP message must return null", parsed)
    }

    @Test
    fun testLoginOtpReturnsNull() {
        val sms = "829103 is your one time password (OTP) to authenticate netbanking login. Valid for 10 mins. Never share it."
        val parsed = BankSmsParser.parse(sms, "HDFCBK")

        assertNull("Login OTP message must return null", parsed)
    }

    @Test
    fun testBankStatementNotificationReturnsNull() {
        val sms = "Your SBI account statement for Oct 2026 is ready to download. Click https://sbi.co.in/stmt to view."
        val parsed = BankSmsParser.parse(sms, "SBINB")

        assertNull("Account statement notification must return null", parsed)
    }

    @Test
    fun testPromotionalLoanOfferReturnsNull() {
        val sms = "Congratulations! You are eligible for a pre-approved personal loan of Rs 5,00,000 from HDFC Bank. Apply now at hdfcbank.com"
        val parsed = BankSmsParser.parse(sms, "HDFCBK")

        assertNull("Marketing loan offer must return null", parsed)
    }
}
