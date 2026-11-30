package com.autoflow.moneymanager.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "merchant_rules",
    indices = [
        Index(value = ["merchantPattern"], unique = true)
    ]
)
data class MerchantRuleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val merchantPattern: String, // lowercase normalized keyword, e.g. "swiggy"
    val categoryId: Long,
    val defaultAccountId: Long? = null,
    val hitCount: Int = 1,
    val confidence: Float = 1.0f,
    val lastLearnedTimestamp: Long = System.currentTimeMillis(),
    val isIgnored: Boolean = false,
    val defaultNote: String = "",
    val subcategoryName: String? = null,
    val lastAmount: Double? = null
)
