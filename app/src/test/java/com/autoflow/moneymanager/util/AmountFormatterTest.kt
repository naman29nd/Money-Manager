package com.autoflow.moneymanager.util

import com.autoflow.moneymanager.data.local.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class AmountFormatterTest {

    @Test
    fun testFormatPlainAmountRespectsCurrencyGrouping() {
        assertEquals("20,000.00", AmountFormatter.formatPlainAmount(20000.0, 2, "INR"))
        assertEquals("2,00,000.00", AmountFormatter.formatPlainAmount(200000.0, 2, "INR"))
        assertEquals("1,25,00,000.00", AmountFormatter.formatPlainAmount(12500000.0, 2, "INR"))

        assertEquals("20,000.00", AmountFormatter.formatPlainAmount(20000.0, 2, "USD"))
        assertEquals("200,000.00", AmountFormatter.formatPlainAmount(200000.0, 2, "USD"))
    }

    @Test
    fun testFormatMoneyRespectsSettingsCurrency() {
        val inr = AppSettings(currencySymbol = "₹", currencyIso = "INR", decimalPlaces = 2, currencyPositionLeft = true)
        val usd = AppSettings(currencySymbol = "$", currencyIso = "USD", decimalPlaces = 2, currencyPositionLeft = true)

        assertEquals("₹ 20,000.00", AmountFormatter.formatMoney(20000.0, inr))
        assertEquals("₹ 2,00,000.00", AmountFormatter.formatMoney(200000.0, inr))
        assertEquals("$ 200,000.00", AmountFormatter.formatMoney(200000.0, usd))
    }

    @Test
    fun testFormatExpressionWithCommasPreservesDecimalsAndOperators() {
        assertEquals("20,000", AmountFormatter.formatExpressionWithCommas("20000", "INR"))
        assertEquals("2,00,000.5", AmountFormatter.formatExpressionWithCommas("200000.5", "INR"))
        assertEquals("20,000.", AmountFormatter.formatExpressionWithCommas("20000.", "INR"))
        assertEquals(".1234", AmountFormatter.formatExpressionWithCommas(".1234", "INR"))
        assertEquals("20,000+1,50,000", AmountFormatter.formatExpressionWithCommas("20000+150000", "INR"))
        assertEquals("200,000+5,000", AmountFormatter.formatExpressionWithCommas("200000+5000", "USD"))
    }

    @Test
    fun testFormatMoneySuppressesNegativeZero() {
        val inr = AppSettings(currencySymbol = "₹", currencyIso = "INR", decimalPlaces = 2, currencyPositionLeft = true)
        val suffix = AppSettings(currencySymbol = "₹", currencyIso = "INR", decimalPlaces = 2, currencyPositionLeft = false)

        assertEquals("₹ 0.00", AmountFormatter.formatMoney(-0.001, inr))
        assertEquals("₹ 0.00", AmountFormatter.formatMoney(-0.0, inr))
        assertEquals("0.00 ₹", AmountFormatter.formatMoney(-0.001, suffix))
        assertEquals("-₹ 20.00", AmountFormatter.formatMoney(-20.0, inr))
        assertEquals("-20.00 ₹", AmountFormatter.formatMoney(-20.0, suffix))
    }
}
