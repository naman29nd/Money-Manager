package com.autoflow.moneymanager.util

import com.autoflow.moneymanager.data.local.AppSettings
import java.util.Locale
import kotlin.math.abs

object AmountFormatter {
    fun isIndianGrouping(currencyIso: String): Boolean =
        currencyIso.equals("INR", ignoreCase = true)

    fun formatPlainAmount(
        amount: Double,
        decimals: Int = 2,
        currencyIso: String = "USD"
    ): String {
        val safeDecimals = decimals.coerceIn(0, 6)
        val formattedRaw = String.format(Locale.US, "%.${safeDecimals}f", abs(amount))
        val sign = if (amount < 0.0 && formattedRaw.any { it in '1'..'9' }) "-" else ""
        val dotIndex = formattedRaw.indexOf('.')
        val intPart = if (dotIndex >= 0) formattedRaw.substring(0, dotIndex) else formattedRaw
        val fracPart = if (dotIndex >= 0) formattedRaw.substring(dotIndex) else ""
        val groupedInt = formatIntDigitsWithCommas(intPart, useIndian = isIndianGrouping(currencyIso))
        return "$sign$groupedInt$fracPart"
    }

    fun formatPlainAmount(amount: Double, settings: AppSettings): String =
        formatPlainAmount(amount, settings.decimalPlaces, settings.currencyIso)

    fun formatMoney(amount: Double, settings: AppSettings): String {
        val plain = formatPlainAmount(abs(amount), settings.decimalPlaces, settings.currencyIso)
        val sign = if (amount < 0.0 && plain.any { it in '1'..'9' }) "-" else ""
        val sym = settings.currencySymbol
        return when {
            sym.isBlank() -> "$sign$plain"
            settings.currencyPositionLeft -> "$sign$sym $plain"
            else -> "$sign$plain $sym"
        }
    }

    fun formatIntDigitsWithCommas(digits: String, useIndian: Boolean): String {
        if (digits.length <= 3) return digits
        return if (!useIndian) {
            val sb = StringBuilder(digits.length + digits.length / 3)
            var count = 0
            for (i in digits.length - 1 downTo 0) {
                sb.append(digits[i])
                count++
                if (count % 3 == 0 && i > 0) sb.append(',')
            }
            sb.reverse().toString()
        } else {
            val len = digits.length
            val last3 = digits.substring(len - 3)
            val head = digits.substring(0, len - 3)
            val sb = StringBuilder(head.length + head.length / 2 + 4)
            var count = 0
            for (i in head.length - 1 downTo 0) {
                sb.append(head[i])
                count++
                if (count % 2 == 0 && i > 0) sb.append(',')
            }
            sb.reverse().append(',').append(last3).toString()
        }
    }

    /**
     * Formats numeric tokens in a typed number or math expression with commas according to currency
     * (e.g. INR -> "20,000", "2,00,000"; USD -> "20,000", "200,000"), leaving operators and
     * decimal parts (including trailing '.' or trailing zeros) untouched.
     */
    fun formatExpressionWithCommas(expr: String, currencyIso: String): String {
        if (expr.isEmpty()) return ""
        val useIndian = isIndianGrouping(currencyIso)
        val out = StringBuilder(expr.length + 8)
        var i = 0
        while (i < expr.length) {
            val c = expr[i]
            when {
                c.isDigit() -> {
                    val start = i
                    while (i < expr.length && expr[i].isDigit()) i++
                    out.append(formatIntDigitsWithCommas(expr.substring(start, i), useIndian))
                    if (i < expr.length && expr[i] == '.') {
                        out.append('.')
                        i++
                        while (i < expr.length && expr[i].isDigit()) {
                            out.append(expr[i])
                            i++
                        }
                    }
                }
                c == '.' -> {
                    out.append('.')
                    i++
                    while (i < expr.length && expr[i].isDigit()) {
                        out.append(expr[i])
                        i++
                    }
                }
                else -> {
                    out.append(c)
                    i++
                }
            }
        }
        return out.toString()
    }
}
