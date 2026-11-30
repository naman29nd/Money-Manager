package com.autoflow.moneymanager.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["accountId"]),
        Index(value = ["categoryId"]),
        Index(value = ["timestamp"]),
        Index(value = ["type"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val type: TransactionType,
    val amount: Double,
    val accountId: Long,
    val toAccountId: Long? = null,
    val categoryId: Long,
    val payee: String = "",
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val smsRaw: String? = null,
    val smsSender: String? = null,
    val isAutoDetected: Boolean = false,
    val isConfirmed: Boolean = true,
    val subcategoryName: String? = null,
    val feeAmount: Double = 0.0,
    val currencySymbol: String = "$",
    val description: String = "",
    val tags: String = "",
    val photoUri: String? = null,
    val repeatType: String = "NONE",
    val installmentMonths: Int = 1,
    val isBookmarked: Boolean = false
)
