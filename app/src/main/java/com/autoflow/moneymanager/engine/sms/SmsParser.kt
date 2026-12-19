package com.autoflow.moneymanager.engine.sms

import com.autoflow.moneymanager.data.local.entity.TransactionType
import java.util.regex.Pattern

object SmsParser {

    private val OTP_PATTERN = Pattern.compile(
        "\\b(?:is your otp|otp is|otp for|one[-\\s]?time[-\\s]?password|verification code|secret code|(?<!link\\s)valid for\\s+\\d+\\s*(?:mins?|minutes?|secs?|seconds?))\\b",
        Pattern.CASE_INSENSITIVE
    )

    private val SECURITY_FOOTER_PATTERN = Regex(
        "(?:do not|never)\\s+share\\b[^.]*\\.?$",
        RegexOption.IGNORE_CASE
    )

    private val STRICT_PROMO_PATTERN = Pattern.compile(
        "\\b(pre-?approved|eligible for|apply now|use coupon|credit limit increased|click here to avail)\\b",
        Pattern.CASE_INSENSITIVE
    )

    private val SOFT_PROMO_PATTERN = Pattern.compile(
        "\\b(cashback up to|emi starting|loan of|congratulations)\\b",
        Pattern.CASE_INSENSITIVE
    )

    private val NON_COMPLETED_TX_PATTERN = Pattern.compile(
        "\\b(?:failed|declined|unsuccessful|rejected|due\\s+on|bill\\b[^.]{0,60}\\bis\\s+due|scheduled|will\\s+be\\s+(?:auto[-\\s]?)?(?:debited|deducted|refunded)|ignore\\s+if\\s+already\\s+paid)\\b",
        Pattern.CASE_INSENSITIVE
    )

    private val COMPLETED_TX_WITH_CURRENCY_PATTERN = Pattern.compile(
        "\\b(debited|credited|spent|paid|withdrawn|sent|received|refunded)\\b.*(?:Rs\\.?|INR|₹)\\s*[0-9,]+|(?:Rs\\.?|INR|₹)\\s*[0-9,]+.*\\b(debited|credited|spent|paid|withdrawn|sent|received|refunded)\\b",
        Pattern.CASE_INSENSITIVE
    )

    private val CARD_INDICATOR_PATTERN = Pattern.compile(
        "\\b(credit\\s*card|debit\\s*card|card\\s*(?:xx|no|ending|used|\\*+|[0-9]{4}))\\b",
        Pattern.CASE_INSENSITIVE
    )

    private val FINANCIAL_INDICATOR_PATTERN = Pattern.compile(
        "\\b(debited|debit|credited|credit|spent|paid|used|withdrawn|withdrawal|sent|received|transferred|transfer|refunded|refund|deposit|deposited)\\b",
        Pattern.CASE_INSENSITIVE
    )

    private val BALANCE_PREFIX_PATTERN = Regex(
        "(?:\\b(?:avl|avail(?:able)?|bal(?:ance)?|limit)\\s*(?:bal(?:ance)?|limit)?\\s*(?:is|:)?\\s*)$",
        RegexOption.IGNORE_CASE
    )

    // Match amount patterns: prioritize verb+amount before bare standalone currency fallback
    private val AMOUNT_PATTERNS = listOf(
        // e.g., "Rs. 450.00 debited" or "INR 899 spent" or "₹1,200.00 paid"
        Pattern.compile(
            "(?:Rs\\.?|INR|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)\\s*(?:debited|credited|spent|paid|used|withdrawn|sent|received|refunded|transferred)",
            Pattern.CASE_INSENSITIVE
        ),
        // e.g., "debited with INR 2,500.00", "used for INR 1,299.00", "credited for Rs. 75,000"
        Pattern.compile(
            "(?:debited|debit|credited|credit|spent|paid|used|withdrawn|sent|received|refunded|refund|deposit|transferred|transfer|towards|for)\\s+(?:for|with|of|by)?\\s*(?:Rs\\.?|INR|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
            Pattern.CASE_INSENSITIVE
        ),
        // Verb + bare amount without currency symbol (e.g. "Debit of 500.00", "debited by 320.0"), preferred over standalone currency fallback
        Pattern.compile(
            "(?<!\\b(?:bal|balance|limit|available|avl)\\s)(?:debited|debit|credited|credit|spent|paid|withdrawn|refunded|refund)\\s+(?:by|of|with)\\s+([0-9,]+\\.[0-9]{1,2}|[0-9]{1,6}(?:,[0-9]{2,3})+)(?!(?:st|nd|rd|th)\\b)",
            Pattern.CASE_INSENSITIVE
        ),
        // e.g., "Alert: INR 899.00 spent" or standalone currency amount (exclude balance/limit amounts)
        Pattern.compile(
            "(?<!(?:bal|balance|limit|available|avl)[:\\s]{1,3})(?:Rs\\.?|INR|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
            Pattern.CASE_INSENSITIVE
        )
    )

    // Balance pattern: "Avl Bal: INR 12,450.00", "Available balance: Rs 45,000.00", "Bal: INR 10,000"
    private val BALANCE_PATTERN = Pattern.compile(
        "(?:avail(?:able)?\\s*(?:bal(?:ance)?|limit)?|bal(?:ance)?)\\s*(?:is|:)?\\s*(?:Rs\\.?|INR|₹)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
        Pattern.CASE_INSENSITIVE
    )

    // Account / Card Suffix pattern: XX1234, XXXXX12345, **5678, ending 9876, a/c 43210
    private val ACCOUNT_SUFFIX_PATTERNS = listOf(
        Pattern.compile(
            "(?:a\\/c|acct|account|card)\\s*(?:no\\.?)?\\s*(?:ending\\s*(?:in|with)?)?[xX*\\s]{0,16}?([0-9]{3,5})\\b",
            Pattern.CASE_INSENSITIVE
        ),
        Pattern.compile(
            "\\b(?:ending|ending\\s*in|ending\\s*with)\\s*([0-9]{3,5})\\b",
            Pattern.CASE_INSENSITIVE
        ),
        Pattern.compile(
            "[xX*]{2,}([0-9]{3,5})\\b"
        ),
        Pattern.compile(
            "\\b(?:card|a\\/c|acct|account)\\s+([0-9]{3,5})\\b",
            Pattern.CASE_INSENSITIVE
        )
    )

    // Bank Name pattern
    private val BANK_NAME_PATTERN = Pattern.compile(
        "\\b(IDFC\\s*FIRST|IDFC|HDFC|ICICI|SBI|AXIS|KOTAK|PNB|CITI|BOB|YES\\s*BANK|INDUSIND|RBL|AU\\s*BANK|FEDERAL|HSBC|AMEX|PAYTM|PHONEPE|CANARA|UNION\\s*BANK)\\b",
        Pattern.CASE_INSENSITIVE
    )

    // VPA Handle Bank pattern
    private val VPA_BANK_PATTERN = Pattern.compile(
        "@ok(hdfc|icici|axis|sbi)bank|@(okhdfcbank|okicici|okaxis|oksbi|paytm|ybl|ibl|axl|idfcbank)",
        Pattern.CASE_INSENSITIVE
    )

    // Merchant extraction patterns
    private val MERCHANT_PATTERNS = listOf(
        // e.g. "; SHARMA KIRANA credited." in SBI/Axis UPI SMS
        Pattern.compile(
            ";\\s*([A-Za-z0-9&'._\\s-]+?)\\s+credited\\b",
            Pattern.CASE_INSENSITIVE
        ),
        // e.g. "at AMAZON on 24-OCT" or "at ZOMATO"
        Pattern.compile(
            "\\bat\\s+([A-Za-z0-9&'._\\s-]+?)(?:\\s+(?:on|via|using|avl|avail|bal|ref|rs\\.?|inr|₹|\\.|,)|$)",
            Pattern.CASE_INSENSITIVE
        ),
        // e.g. "trf to Rahul Sharma Refno" / "transfer to Swiggy" / "to VPA naturalicecream@okhdfcbank"
        Pattern.compile(
            "\\b(?:trf\\s+to|transfer\\s+to|paid\\s+to|to)\\s+(?:vpa\\s+)?(?!(?:your\\s+)?(?:a\\/c|acct|account|card)\\b)([A-Za-z0-9&'._@\\s-]+?)(?:\\s+(?:on|via|using|avl|avail|bal|ref|refno|upi|rs\\.?|inr|₹|\\.|,)|$)",
            Pattern.CASE_INSENSITIVE
        ),
        // e.g. "refund of Rs 499.00 from Amazon Pay has been credited"
        Pattern.compile(
            "\\bfrom\\s+([A-Za-z0-9&'._@\\s-]+?)(?:\\s+(?:has|is|on|via|using|avl|avail|bal|ref|\\.|,)|$)",
            Pattern.CASE_INSENSITIVE
        ),
        // e.g. "Info: BIL*Zomato" or "Info: Swiggy"
        Pattern.compile(
            "\\binfo:\\s*([A-Za-z0-9&'._*\\s-]+?)(?:\\s+(?:on|via|avl|avail|bal|ref|\\.|,)|$)",
            Pattern.CASE_INSENSITIVE
        ),
        // e.g. "for Swiggy Instamart on 24-10" (skip "for Rs 2,000.00" / "for INR 500")
        Pattern.compile(
            "\\bfor\\s+(?!(?:rs\\.?|inr|₹)\\b)([A-Za-z0-9&'._\\s-]+?)(?:\\s+(?:on|via|using|avl|avail|bal|ref|rs\\.?|inr|₹|\\.|,)|$)",
            Pattern.CASE_INSENSITIVE
        ),
        // e.g. "towards Reliance Fresh on 24-Oct"
        Pattern.compile(
            "\\btowards\\s+([A-Za-z0-9&'._\\s-]+?)(?:\\s+(?:on|via|avl|avail|bal|ref|rs\\.?|inr|₹|\\.|,)|$)",
            Pattern.CASE_INSENSITIVE
        )
    )

    /**
     * Parses a bank/wallet SMS. Returns ParsedSms if a transaction is detected, or null.
     */
    fun parse(smsBody: String, sender: String = "", timestamp: Long = System.currentTimeMillis()): ParsedSms? {
        val cleanBody = smsBody.replace("\n", " ").trim()

        // 1. Skip non-financial SMS or OTP messages
        if (isOtpOrNonFinancial(cleanBody)) {
            return null
        }

        // 2. Identify transaction type
        val type = determineTransactionType(cleanBody) ?: return null

        // 3. Extract transaction amount
        val amount = extractAmount(cleanBody) ?: return null

        // 4. Extract account or card suffix (e.g. "1234")
        val accountSuffix = extractAccountSuffix(cleanBody)

        // 5. Extract bank name if present
        val bankName = extractBankName(cleanBody, sender)

        // 6. Extract merchant / payee name
        val rawMerchant = extractMerchant(cleanBody, sender)
        val cleanMerchant = sanitizeMerchant(rawMerchant, bankName)

        // 7. Extract remaining balance if available
        val balance = extractBalance(cleanBody)

        return ParsedSms(
            amount = amount,
            type = type,
            accountSuffix = accountSuffix,
            accountName = bankName,
            merchant = cleanMerchant,
            balance = balance,
            sender = sender,
            rawBody = smsBody,
            timestamp = timestamp,
            isCard = CARD_INDICATOR_PATTERN.matcher(cleanBody).find()
        )
    }

    private fun isOtpOrNonFinancial(text: String): Boolean {
        val withoutSafetyFooter = text.replace(SECURITY_FOOTER_PATTERN, "").trim()
        if (OTP_PATTERN.matcher(withoutSafetyFooter).find()) {
            return true
        }
        if (STRICT_PROMO_PATTERN.matcher(withoutSafetyFooter).find()) {
            return true
        }
        if (SOFT_PROMO_PATTERN.matcher(withoutSafetyFooter).find() &&
            !COMPLETED_TX_WITH_CURRENCY_PATTERN.matcher(withoutSafetyFooter).find()
        ) {
            return true
        }
        if (NON_COMPLETED_TX_PATTERN.matcher(withoutSafetyFooter).find()) {
            return true
        }
        return !FINANCIAL_INDICATOR_PATTERN.matcher(withoutSafetyFooter).find()
    }

    private fun determineTransactionType(text: String): TransactionType? {
        val lower = text.lowercase()
        val refundCheckText = lower
            .replace(Regex("\\bnon[-\\s]?refundable\\b"), "")
            .replace(Regex("\\bno\\s+refund(?:s)?(?:\\s+allowed)?\\b"), "")
        val hasRefund = Regex("\\brefund(?:ed|s)?\\b").containsMatchIn(refundCheckText)
        // Distinguish payee-credited suffix ("; SHARMA KIRANA credited", "merchant a/c has been credited") from user-account credits.
        val userAccountCredited = Regex(
            "\\b(?:your\\s+(?:a/c|acct|account|card)\\b[^;.]{0,40}\\b(?:is|has\\s+been)\\s+credited|has\\s+been\\s+credited\\s+(?:to|in)\\s+your\\b|credited\\s+(?:to|in)\\s+your\\b|\\bcredit\\s+of\\b)"
        ).containsMatchIn(lower)
        val hasExpenseVerb = Regex(
            "\\b(?:debited|debit\\s+of|spent|paid|has\\s+been\\s+used|was\\s+used|used\\s+for|withdrawn|sent|transferred\\s+to|transfer\\s+to|trf\\s+to|deducted)\\b"
        ).containsMatchIn(lower)
        val hasIncomeVerb = Regex(
            "\\b(?:credited|received|deposit|deposited)\\b"
        ).containsMatchIn(lower)

        return when {
            hasRefund -> TransactionType.INCOME
            userAccountCredited -> TransactionType.INCOME
            hasExpenseVerb -> TransactionType.EXPENSE
            hasIncomeVerb -> TransactionType.INCOME
            else -> null
        }
    }

    private fun extractAmount(text: String): Double? {
        for (pattern in AMOUNT_PATTERNS) {
            val matcher = pattern.matcher(text)
            while (matcher.find()) {
                val prefix = text.substring(0, matcher.start())
                if (BALANCE_PREFIX_PATTERN.containsMatchIn(prefix)) {
                    continue
                }
                val amtStr = matcher.group(1)?.replace(",", "") ?: continue
                val parsed = amtStr.toDoubleOrNull()
                if (parsed != null && parsed > 0.0) {
                    return parsed
                }
            }
        }
        return null
    }

    private fun extractBalance(text: String): Double? {
        val matcher = BALANCE_PATTERN.matcher(text)
        if (matcher.find()) {
            val balStr = matcher.group(1)?.replace(",", "") ?: return null
            return balStr.toDoubleOrNull()
        }
        return null
    }

    private fun extractAccountSuffix(text: String): String? {
        for (pattern in ACCOUNT_SUFFIX_PATTERNS) {
            val matcher = pattern.matcher(text)
            if (matcher.find()) {
                return matcher.group(1)
            }
        }
        return null
    }

    private fun extractBankName(text: String, sender: String): String? {
        val matcher = BANK_NAME_PATTERN.matcher(text)
        if (matcher.find()) {
            return matcher.group(1)?.uppercase()
        }

        // Check VPA handles like @okhdfcbank
        val vpaMatcher = VPA_BANK_PATTERN.matcher(text)
        if (vpaMatcher.find()) {
            val matched = (vpaMatcher.group(1) ?: vpaMatcher.group(2))?.uppercase() ?: ""
            when {
                matched.contains("HDFC") -> return "HDFC"
                matched.contains("ICICI") -> return "ICICI"
                matched.contains("AXIS") -> return "AXIS"
                matched.contains("SBI") -> return "SBI"
                matched.contains("PAYTM") -> return "PAYTM"
            }
        }

        val senderUpper = sender.uppercase()
        return when {
            senderUpper.contains("HDFC") -> "HDFC"
            senderUpper.contains("ICICI") -> "ICICI"
            senderUpper.contains("SBI") -> "SBI"
            senderUpper.contains("AXIS") -> "AXIS"
            senderUpper.contains("KOTAK") -> "KOTAK"
            senderUpper.contains("PAYTM") -> "PAYTM"
            senderUpper.contains("PHONEPE") -> "PHONEPE"
            else -> null
        }
    }

    private fun extractMerchant(text: String, sender: String): String {
        for (pattern in MERCHANT_PATTERNS) {
            val matcher = pattern.matcher(text)
            if (matcher.find()) {
                val matched = matcher.group(1)?.trim()
                if (!matched.isNullOrBlank()) {
                    return matched
                }
            }
        }

        // Fallback: Check if sender identifies merchant (e.g. "SWIGGY", "ZOMATO", "AMAZON")
        val senderClean = sender.replace(Regex("^[A-Za-z]{2}-"), "").trim()
        if (senderClean.length in 3..20 && !senderClean.contains("BANK", ignoreCase = true)) {
            return senderClean
        }

        return "Unknown Merchant"
    }

    private fun sanitizeMerchant(rawMerchant: String, bankName: String?): String {
        var clean = rawMerchant

        // Remove prefixes like "BIL*", "VPA ", "UPI/"
        clean = clean.replace(Regex("^(BIL\\*|VPA\\s+|UPI\\/|POS\\s+)", RegexOption.IGNORE_CASE), "")

        // Remove UPI VPA handle suffix (e.g. "naturalicecream@okhdfcbank" -> "naturalicecream")
        if (clean.contains("@")) {
            clean = clean.substringBefore("@")
        }

        // Remove trailing noise: "ref no", "pvt ltd", "ltd", "inc", "llp", "ending", "upi ref"
        clean = clean.replace(
            Regex(
                "\\b(?:pvt\\s*ltd|ltd|limited|inc|llp)\\b\\.?$|\\b(?:ref\\s*no|upi\\s*ref|ref|ending)\\b.*$",
                RegexOption.IGNORE_CASE
            ),
            ""
        )

        // Remove punctuation and clean leading/trailing dots/commas/symbols
        clean = clean.replace(Regex("[*#_]"), " ")
            .replace(Regex("^[.,;:\\-\\s]+|[.,;:\\-\\s]+$"), "")
            .trim()

        // If it equals or matches the bank name (excluding wallet merchants Paytm/PhonePe), use fallback
        val isWalletMerchant = clean.equals("PAYTM", ignoreCase = true) || clean.equals("PHONEPE", ignoreCase = true)
        if (clean.isBlank() || (bankName != null && !isWalletMerchant && clean.equals(bankName, ignoreCase = true))) {
            return "Bank Transaction"
        }

        // Title case capitalize and strip punctuation
        return clean.split(" ")
            .map { it.trim('.', ',', ':', ';', '-', '*', '#') }
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.lowercase().replaceFirstChar { it.uppercase() }
            }
            .trim('.', ',', ':', ';', '-', ' ')
            .take(30)
    }
}
