package com.autoflow.moneymanager.engine.sms

import com.autoflow.moneymanager.data.local.entity.TransactionType
import org.junit.Assert.*
import org.junit.Test

class SmsParserTest {

    @Test
    fun testHdfcUpiDebit() {
        val sms = "Rs. 450.00 debited from A/c XX1234 on 24-Oct-26 by UPI to Swiggy UPI Ref 123456. Avail Bal: Rs 15,200.00"
        val parsed = SmsParser.parse(sms, "VK-HDFCBK")

        assertNotNull(parsed)
        assertEquals(450.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("1234", parsed.accountSuffix)
        assertEquals("HDFC", parsed.accountName)
        assertEquals("Swiggy", parsed.merchant)
        assertEquals(15200.0, parsed.balance!!, 0.001)
    }

    @Test
    fun testIciciCreditCardSpend() {
        val sms = "Spent Rs. 3,450.00 on your ICICI Bank Credit Card ending 9876 at AMAZON on 24-OCT-26. Avail Limit: Rs 95,000"
        val parsed = SmsParser.parse(sms, "IM-ICICIB")

        assertNotNull(parsed)
        assertEquals(3450.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("9876", parsed.accountSuffix)
        assertEquals("ICICI", parsed.accountName)
        assertEquals("Amazon", parsed.merchant)
    }

    @Test
    fun testSbiSalaryCredit() {
        val sms = "Account XX5678 credited with INR 75,000.00 on 24-Oct-26 towards SALARY. Bal Rs 1,12,000"
        val parsed = SmsParser.parse(sms, "AD-SBINB")

        assertNotNull(parsed)
        assertEquals(75000.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.INCOME, parsed.type)
        assertEquals("5678", parsed.accountSuffix)
        assertEquals("SBI", parsed.accountName)
        assertEquals("Salary", parsed.merchant)
        assertEquals(112000.0, parsed.balance!!, 0.001)
    }

    @Test
    fun testHdfcCardNetflix() {
        val sms = "Alert: INR 899.00 spent on HDFC Bank Card ending 1234 at NETFLIX. Bal: INR 12,000"
        val parsed = SmsParser.parse(sms, "HDFCBK")

        assertNotNull(parsed)
        assertEquals(899.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("1234", parsed.accountSuffix)
        assertEquals("Netflix", parsed.merchant)
    }

    @Test
    fun testUberRideDebit() {
        val sms = "INR 350.00 debited from HDFC Bank A/c 1234 on 24-OCT-26 to UBER. Bal: INR 14,850"
        val parsed = SmsParser.parse(sms, "HDFCBK")

        assertNotNull(parsed)
        assertEquals(350.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("1234", parsed.accountSuffix)
        assertEquals("Uber", parsed.merchant)
    }

    @Test
    fun testBlinkitGroceriesPaid() {
        val sms = "Paid Rs. 680.00 to Blinkit using UPI from Bank A/c 1234 ref 998877"
        val parsed = SmsParser.parse(sms, "AXISBK")

        assertNotNull(parsed)
        assertEquals(680.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("1234", parsed.accountSuffix)
        assertEquals("Blinkit", parsed.merchant)
    }

    @Test
    fun testOtpMessageIsIgnored() {
        val otpSms = "Your OTP for login to netbanking is 849201. Do not share this OTP with anyone."
        val parsed = SmsParser.parse(otpSms, "HDFCBK")
        assertNull("OTP message must not be parsed as transaction", parsed)
    }

    @Test
    fun testNonFinancialMessageIsIgnored() {
        val spamSms = "Get flat 50% discount on your next pizza order today! Use coupon PIZZA50 now."
        val parsed = SmsParser.parse(spamSms, "DOMINOS")
        assertNull("Marketing spam message must not be parsed as transaction", parsed)
    }

    @Test
    fun testAtmCashWithdrawal() {
        val sms = "Your A/c XX1234 is debited for Rs 2,000.00 on 24-Oct-26 by ATM WDL. Avail Bal: Rs 8,000.00"
        val parsed = SmsParser.parse(sms, "HDFCBK")

        assertNotNull(parsed)
        assertEquals(2000.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("1234", parsed.accountSuffix)
    }

    @Test
    fun testRefundIncome() {
        val sms = "INR 1,200.00 refunded to your Account XX1234 for cancelled order on 24-Oct-26"
        val parsed = SmsParser.parse(sms, "HDFCBK")

        assertNotNull(parsed)
        assertEquals(1200.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.INCOME, parsed.type)
        assertEquals("1234", parsed.accountSuffix)
    }

    @Test
    fun testIdfcFirstCreditCardSms() {
        val sms = "INR 1,450.00 spent on IDFC FIRST Credit Card XX4321 at BLINKIT on 28-Nov-26"
        val parsed = SmsParser.parse(sms, "IDFCBK")

        assertNotNull(parsed)
        assertEquals(1450.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("4321", parsed.accountSuffix)
        assertEquals(true, parsed.isCard)
    }

    @Test
    fun testSbiTrfToMerchant() {
        val sms = "Dear SBI User, your A/c X1234-debited by Rs.250.0 on 28Nov26 trf to ZOMATO Refno 632819"
        val parsed = SmsParser.parse(sms, "SBIINB")

        assertNotNull(parsed)
        assertEquals(250.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("1234", parsed.accountSuffix)
        assertEquals(true, parsed.merchant?.contains("ZOMATO", ignoreCase = true) == true)
    }

    @Test
    fun testUpiSemicolonCreditedMerchant() {
        val sms = "Sent Rs.320.00 from HDFC Bank A/C *9876 on 28/11/26; SHARMA KIRANA credited. Ref 12345"
        val parsed = SmsParser.parse(sms, "HDFCBK")

        assertNotNull(parsed)
        assertEquals(320.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals(true, parsed.merchant?.contains("SHARMA KIRANA", ignoreCase = true) == true)
    }

    @Test
    fun testPromoSpamRejected() {
        val sms = "Congrats! Pre-approved loan up to Rs. 5,00,000 offered now. Apply today to win cashback!"
        val parsed = SmsParser.parse(sms, "PROMO")

        assertNull(parsed)
    }

    @Test
    fun testDebitSmsWithSecurityFooterIsParsed() {
        val sms = "INR 650.00 debited from HDFC Bank A/c XX1234 at ZOMATO on 18-Dec-26. Never share OTP or PIN with anyone."
        val parsed = SmsParser.parse(sms, "VK-HDFCBK")

        assertNotNull("Real debit SMS with safety footer must not be dropped", parsed)
        assertEquals(650.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
        assertEquals("Zomato", parsed.merchant)
    }

    @Test
    fun testSpendSmsWithEmiFooterIsParsed() {
        val sms = "Spent Rs. 2,500.00 on ICICI Credit Card XX4001 at AMAZON. Convert to EMI starting Rs. 220/month."
        val parsed = SmsParser.parse(sms, "VM-ICICIB")

        assertNotNull("Spend alert with EMI footer must still be parsed", parsed)
        assertEquals(2500.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
    }

    @Test
    fun testMerchantDoesNotCaptureCurrencyOrAccountPlaceholder() {
        val atmSms = "Your A/c XX1234 is debited for Rs 2,000.00 on 24-Oct-26 by ATM WDL. Avail Bal: Rs 8,000.00"
        val atmParsed = SmsParser.parse(atmSms, "HDFCBK")!!
        assertFalse("Merchant must not be 'Rs 2'", atmParsed.merchant.startsWith("Rs ", ignoreCase = true))

        val refundSms = "INR 1,200.00 refunded to your Account XX1234 for cancelled order on 24-Oct-26"
        val refundParsed = SmsParser.parse(refundSms, "HDFCBK")!!
        assertFalse("Merchant must not be 'Your Account ...'", refundParsed.merchant.contains("Your Account", ignoreCase = true))
    }

    @Test
    fun testAmountPrefersCurrencyOverBareNumbers() {
        val sms = "Your Card 4567 was used for 2nd time today. Spent INR 799.00 at SWIGGY."
        val parsed = SmsParser.parse(sms, "HDFCBK")

        assertNotNull(parsed)
        assertEquals(799.0, parsed!!.amount, 0.001)
    }

    @Test
    fun testBalanceNotCapturedWhenDebitAmountOmitsCurrency() {
        val sms = "Debit of 500.00 from A/c XX1234. Avl Bal: Rs 15,200.00"
        val parsed = SmsParser.parse(sms, "HDFCBK")

        assertNotNull(parsed)
        assertEquals(500.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
    }

    @Test
    fun testTransactionTypeWordBoundariesAndPriorities() {
        val merchantCredited = SmsParser.parse(
            "Rs. 500.00 debited from A/c XX1234. Merchant A/c has been credited.",
            "HDFCBK"
        )
        assertNotNull(merchantCredited)
        assertEquals(TransactionType.EXPENSE, merchantCredited!!.type)

        val nonRefundable = SmsParser.parse(
            "Paid Rs. 1,200.00 for non-refundable booking on Card XX1234.",
            "HDFCBK"
        )
        assertNotNull(nonRefundable)
        assertEquals(TransactionType.EXPENSE, nonRefundable!!.type)

        val prepaidRefund = SmsParser.parse(
            "Rs. 500.00 received for prepaid order cancellation.",
            "HDFCBK"
        )
        assertNotNull(prepaidRefund)
        assertEquals(TransactionType.INCOME, prepaidRefund!!.type)
    }

    @Test
    fun testDisputeLinkValidForHoursNotDroppedAsOtp() {
        val sms = "INR 499.00 debited from A/c XX1234 at ZOMATO. Raise dispute via link valid for 24 hrs."
        val parsed = SmsParser.parse(sms, "HDFCBK")

        assertNotNull(parsed)
        assertEquals(499.0, parsed!!.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, parsed.type)
    }

    @Test
    fun testNoRefundAllowedAndUserAccountCreditedPriority() {
        val noRefund = SmsParser.parse(
            "Rs. 1,299.00 debited from A/c XX1234 at BookMyShow. No refund allowed.",
            "HDFCBK"
        )
        assertNotNull(noRefund)
        assertEquals(TransactionType.EXPENSE, noRefund!!.type)

        val creditedSentBy = SmsParser.parse(
            "Rs. 5,000.00 credited to your A/c XX1234. Sent by Rahul Sharma via UPI.",
            "HDFCBK"
        )
        assertNotNull(creditedSentBy)
        assertEquals(TransactionType.INCOME, creditedSentBy!!.type)
    }

    @Test
    fun testFailedAndBillDueSmsRejected() {
        assertNull(SmsParser.parse("Your credit card bill of Rs. 12,340.00 is due on 25-Oct. Ignore if already paid.", "HDFCBK"))
        assertNull(SmsParser.parse("Payment of Rs. 500.00 to Zomato FAILED. Amount will be refunded in 3 days.", "HDFCBK"))
    }

    @Test
    fun testAccountSuffixRegexDoesNotHangOnBacktrackingInput() {
        val sms = "Rs. 100.00 debited from a/c " + "x ".repeat(50) + "ref 99"
        val start = System.nanoTime()
        SmsParser.parse(sms, "HDFCBK")
        val elapsedMs = (System.nanoTime() - start) / 1_000_000L
        assertEquals("Parser must stay linear without ReDoS", true, elapsedMs < 500L)
    }

    @Test
    fun testPaytmAndWordBoundaryMerchantPreservation() {
        val paytm = SmsParser.parse("Rs. 250.00 debited from A/c XX1234 to Paytm on 18-Dec-26.", "HDFCBK")
        assertNotNull(paytm)
        assertEquals("Paytm", paytm!!.merchant)

        val razorpay = SmsParser.parse("Rs. 900.00 debited from A/c XX1234 at Razorpay on 18-Dec-26.", "HDFCBK")
        assertNotNull(razorpay)
        assertEquals(true, razorpay!!.merchant.contains("Razorpay", ignoreCase = true))
    }
}
