package com.autoflow.moneymanager.data.local.entity

enum class TransactionType {
    EXPENSE,
    INCOME,
    TRANSFER
}

enum class AccountType(val defaultGroupName: String, val isLiability: Boolean = false) {
    CASH("Cash"),
    BANK("Accounts"),
    CARD("Card", isLiability = true),
    DEBIT("Debit Card"),
    WALLET("Top-Up/Prepaid"),
    LIABILITY("Loan", isLiability = true)
}
