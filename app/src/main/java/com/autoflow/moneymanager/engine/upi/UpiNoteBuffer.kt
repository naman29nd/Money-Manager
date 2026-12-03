package com.autoflow.moneymanager.engine.upi

import java.util.Locale
import java.util.regex.Pattern
import kotlin.math.abs

data class CapturedUpiNote(
    val amount: Double?,
    val note: String,
    val packageName: String,
    val capturedAtMs: Long
)

/**
 * Pure-memory, zero-persistence buffer pairing notes typed in UPI/banking apps
 * with incoming bank SMS alerts arriving shortly after payment.
 */
object UpiNoteBuffer {

    const val DEFAULT_TTL_MS = 180_000L // 3 minutes
    private const val UNMATCHED_AMOUNT_MAX_AGE_MS = 90_000L
    private const val DRAFT_UPDATE_WINDOW_MS = 20_000L
    private const val MAX_ENTRIES = 12

    private val entries = mutableListOf<CapturedUpiNote>()

    private val SENSITIVE_OR_NON_MEMO_HINTS = listOf(
        "pin", "mpin", "upi pin", "otp", "password", "passcode", "cvv",
        "expiry", "card number", "account number", "ifsc", "search",
        "find", "upi id", "vpa", "mobile", "phone", "aadhaar", "pan",
        "enter amount", "amount"
    )

    private val MEMO_HINTS = listOf(
        "add a note", "add note", "note", "message", "msg", "remark",
        "what is this for", "purpose", "comment", "memo", "reason",
        "description", "optional"
    )

    private val PAYMENT_CONTEXT_WORDS = listOf(
        "pay", "send", "transfer", "proceed", "confirm", "bank", "upi", "₹", "rs"
    )

    private val RUPEE_AMOUNT_PATTERN = Pattern.compile(
        "(?:₹|rs\\.?|inr)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
        Pattern.CASE_INSENSITIVE
    )

    private val BARE_AMOUNT_PATTERN = Pattern.compile(
        "^\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*$"
    )

    @Synchronized
    fun recordNote(
        note: String,
        amount: Double?,
        packageName: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val cleanNote = note.trim().replace(Regex("\\s+"), " ")
        if (cleanNote.length < 2 || cleanNote.length > 120) return
        pruneExpired(nowMs)

        // Update active draft for the same package while the user is actively typing
        val recentIdx = entries.indexOfLast {
            it.packageName == packageName &&
                (nowMs - it.capturedAtMs) <= DRAFT_UPDATE_WINDOW_MS &&
                (it.amount == amount || it.amount == null || amount == null)
        }
        if (recentIdx >= 0) {
            val prev = entries[recentIdx]
            entries[recentIdx] = CapturedUpiNote(
                amount = amount ?: prev.amount,
                note = cleanNote,
                packageName = packageName,
                capturedAtMs = nowMs
            )
            return
        }

        entries.add(CapturedUpiNote(amount = amount, note = cleanNote, packageName = packageName, capturedAtMs = nowMs))
        if (entries.size > MAX_ENTRIES) {
            entries.removeAt(0)
        }
    }

    @Synchronized
    fun clearDraftForPackage(packageName: String, nowMs: Long = System.currentTimeMillis()) {
        entries.removeAll {
            it.packageName == packageName && (nowMs - it.capturedAtMs) <= DRAFT_UPDATE_WINDOW_MS
        }
    }

    @Synchronized
    fun consumeMatch(
        amount: Double,
        nowMs: Long = System.currentTimeMillis(),
        maxAgeMs: Long = DEFAULT_TTL_MS
    ): CapturedUpiNote? {
        pruneExpired(nowMs, maxAgeMs)

        // 1. Exact/close amount match first (newest match wins)
        val exactIdx = entries.indexOfLast { entry ->
            entry.amount != null && abs(entry.amount - amount) < 0.5
        }
        if (exactIdx >= 0) {
            return entries.removeAt(exactIdx)
        }

        // 2. Fallback to recent note when the app's amount widget was unreadable (amount == null)
        val noAmtIdx = entries.indexOfLast { entry ->
            entry.amount == null && abs(nowMs - entry.capturedAtMs) <= UNMATCHED_AMOUNT_MAX_AGE_MS
        }
        if (noAmtIdx >= 0) {
            return entries.removeAt(noAmtIdx)
        }

        return null
    }

    @Synchronized
    fun clearAll() {
        entries.clear()
    }

    private fun pruneExpired(nowMs: Long, maxAgeMs: Long = DEFAULT_TTL_MS) {
        entries.removeAll { (nowMs - it.capturedAtMs) > maxAgeMs }
    }

    fun shouldIgnoreField(
        text: String,
        hint: String,
        viewId: String,
        isPassword: Boolean
    ): Boolean {
        if (isPassword) return true
        val trimmed = text.trim()
        if (trimmed.length < 2 || trimmed.length > 120) return true
        if (hint.isNotBlank() && trimmed.equals(hint.trim(), ignoreCase = true)) return true

        val meta = "${hint.lowercase(Locale.ENGLISH)} ${viewId.lowercase(Locale.ENGLISH)}"
        if (SENSITIVE_OR_NON_MEMO_HINTS.any { it in meta }) {
            // Allow if hint explicitly names note/message/remark even if viewId has something else
            val explicitMemo = MEMO_HINTS.any { it in hint.lowercase(Locale.ENGLISH) }
            if (!explicitMemo) return true
        }

        // Skip UPI handles / VPAs (no spaces + contains @)
        if ("@" in trimmed && " " !in trimmed) return true

        // Skip pure currency amounts or 10-digit mobile numbers
        val stripped = trimmed.replace(Regex("[₹RsINR.,\\s-]"), "")
        if (stripped.isNotEmpty() && stripped.all { it.isDigit() }) return true

        return false
    }

    fun isExplicitMemoField(hint: String, viewId: String): Boolean {
        val combined = "${hint.lowercase(Locale.ENGLISH)} ${viewId.lowercase(Locale.ENGLISH)}"
        return MEMO_HINTS.any { it in combined }
    }

    fun hasPaymentContext(screenTexts: List<String>): Boolean {
        val joined = screenTexts.joinToString(" ").lowercase(Locale.ENGLISH)
        return PAYMENT_CONTEXT_WORDS.any { it in joined }
    }

    fun extractBestAmount(texts: List<String>): Double? {
        // 1. Prefer explicitly currency-prefixed amounts (₹150 / Rs. 250)
        for (raw in texts) {
            val m = RUPEE_AMOUNT_PATTERN.matcher(raw)
            while (m.find()) {
                val parsed = m.group(1)?.replace(",", "")?.toDoubleOrNull()
                if (parsed != null && parsed > 0.0 && parsed < 1_000_000.0) {
                    return parsed
                }
            }
        }
        // 2. Fallback to standalone numeric field (ignoring phone numbers >= 10 digits)
        for (raw in texts) {
            val m = BARE_AMOUNT_PATTERN.matcher(raw)
            if (m.matches()) {
                val digitsOnly = raw.trim().replace(",", "").substringBefore(".")
                if (digitsOnly.length <= 6) {
                    val parsed = raw.trim().replace(",", "").toDoubleOrNull()
                    if (parsed != null && parsed > 0.0 && parsed < 1_000_000.0) {
                        return parsed
                    }
                }
            }
        }
        return null
    }
}
