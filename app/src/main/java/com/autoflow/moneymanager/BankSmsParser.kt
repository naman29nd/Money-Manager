package com.autoflow.moneymanager

import com.autoflow.moneymanager.engine.sms.ParsedSms
import com.autoflow.moneymanager.engine.sms.SmsParser

/**
 * Bank SMS Parser for the Money Manager application.
 * Directly delegates to [SmsParser] for parsing transaction SMS messages from Indian banks,
 * credit cards, and UPI/wallet providers (HDFC, SBI, ICICI, Axis, Paytm, PhonePe, etc.).
 */
object BankSmsParser {

    /**
     * Parses an incoming bank/UPI/card SMS message.
     *
     * @param smsBody The full body text of the SMS.
     * @param sender Optional sender ID / address (e.g., "VM-HDFCBK", "AXISBK", "Paytm").
     * @param timestamp Optional epoch timestamp in milliseconds.
     * @return [ParsedSms] containing extracted transaction fields or `null` if not a transaction.
     */
    fun parse(
        smsBody: String,
        sender: String = "",
        timestamp: Long = System.currentTimeMillis()
    ): ParsedSms? {
        return SmsParser.parse(smsBody, sender, timestamp)
    }
}
