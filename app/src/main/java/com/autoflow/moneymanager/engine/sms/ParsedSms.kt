package com.autoflow.moneymanager.engine.sms

import com.autoflow.moneymanager.data.local.entity.TransactionType

data class ParsedSms(
    val amount: Double,
    val type: TransactionType,
    val accountSuffix: String?,
    val accountName: String?,
    val merchant: String,
    val balance: Double? = null,
    val sender: String = "",
    val rawBody: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isCard: Boolean = false
)
