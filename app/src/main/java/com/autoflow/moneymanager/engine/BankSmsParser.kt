package com.autoflow.moneymanager.engine

import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.engine.sms.ParsedSms
import com.autoflow.moneymanager.engine.sms.SmsParser

/**
 * High precision Regex parser for Indian and Global Bank SMS / UPI debit alerts.
 * Supports: HDFC, SBI, ICICI, Axis, Kotak, Amex, Paytm, PhonePe, Google Pay, UPI QR codes.
 *
 * Extracts:
 * - Amount (Double)
 * - Type (DEBIT vs CREDIT)
 * - Merchant / VPA (e.g. "Natural Ice Cream", "baskin_robbins@okhdfcbank", "Swiggy", "Amazon")
 * - Account / Card last 4 digits (e.g. "XX1234")
 * - Timestamp
 */
object BankSmsParser {

    data class BankParsedResult(
        val amount: Double,
        val type: TransactionType,
        val merchant: String,
        val accountLast4: String?,
        val accountSuffix: String?,
        val timestamp: Long,
        val bankName: String? = null,
        val balance: Double? = null,
        val rawBody: String = "",
        val sender: String = ""
    )

    /**
     * Parses incoming SMS message into a structured bank transaction result.
     */
    fun parse(
        smsBody: String,
        sender: String = "",
        timestamp: Long = System.currentTimeMillis()
    ): ParsedSms? {
        return SmsParser.parse(smsBody, sender, timestamp)
    }

    /**
     * Extended parser returning [BankParsedResult] with standardized last 4 digits ("XX1234").
     */
    fun parseDetailed(
        smsBody: String,
        sender: String = "",
        timestamp: Long = System.currentTimeMillis()
    ): BankParsedResult? {
        val parsed = SmsParser.parse(smsBody, sender, timestamp) ?: return null
        val last4 = parsed.accountSuffix?.let { "XX$it" }
        return BankParsedResult(
            amount = parsed.amount,
            type = parsed.type,
            merchant = parsed.merchant,
            accountLast4 = last4,
            accountSuffix = parsed.accountSuffix,
            timestamp = parsed.timestamp,
            bankName = parsed.accountName,
            balance = parsed.balance,
            rawBody = parsed.rawBody,
            sender = parsed.sender
        )
    }
}
