package com.autoflow.moneymanager.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val type: AccountType,
    val balance: Double = 0.0,
    val currency: String = "₹",
    val accountNumberSuffix: String? = null,
    val isDefault: Boolean = false,
    val orderSeq: Int = 0,
    val groupName: String = type.defaultGroupName,
    val initialAmount: Double = 0.0,
    val includeInTotals: Boolean = true,
    val isHidden: Boolean = false,
    val ignoreAutoSms: Boolean = false,
    val settlementDay: Int? = null,
    val paymentDay: Int? = null,
    val linkedPaymentAccountId: Long? = null,
    val description: String = ""
)
