package com.autoflow.moneymanager.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val icon: String,
    val type: TransactionType,
    val parentId: Long? = null,
    val orderSeq: Int = 0,
    val colorHex: Long = 0xFFFF603B
)
