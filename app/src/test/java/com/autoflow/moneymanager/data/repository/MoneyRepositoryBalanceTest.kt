package com.autoflow.moneymanager.data.repository

import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.data.local.entity.AccountType
import com.autoflow.moneymanager.data.local.entity.TransactionEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyRepositoryBalanceTest {

    @Test
    fun `computeExpectedBalance sums initialAmount income expense transfers and skips unconfirmed`() {
        val bank = AccountEntity(
            id = 2L,
            name = "Accounts",
            type = AccountType.BANK,
            balance = -568.0, // stale drifted stored value
            initialAmount = 0.0
        )
        val cash = AccountEntity(
            id = 1L,
            name = "Cash",
            type = AccountType.CASH,
            balance = 999.0,
            initialAmount = 100.0
        )

        val txs = listOf(
            TransactionEntity(id = 1, type = TransactionType.INCOME, amount = 20000.0, accountId = 2L, categoryId = 1L, isConfirmed = true),
            TransactionEntity(id = 2, type = TransactionType.EXPENSE, amount = 21638.0, accountId = 2L, categoryId = 2L, isConfirmed = true),
            TransactionEntity(id = 3, type = TransactionType.EXPENSE, amount = 500.0, accountId = 2L, categoryId = 2L, isConfirmed = false),
            TransactionEntity(id = 4, type = TransactionType.TRANSFER, amount = 200.0, feeAmount = 10.0, accountId = 2L, toAccountId = 1L, categoryId = 2L, isConfirmed = true)
        )

        assertEquals(-1848.0, MoneyRepository.computeExpectedBalance(bank, txs), 0.001)
        assertEquals(300.0, MoneyRepository.computeExpectedBalance(cash, txs), 0.001)
    }

    @Test
    fun `computeExpectedBalance handles zero-initial ledger mismatch cleanly`() {
        val bank = AccountEntity(id = 2L, name = "Accounts", type = AccountType.BANK, balance = -568.0, initialAmount = 0.0)
        val txs = listOf(
            TransactionEntity(id = 1, type = TransactionType.INCOME, amount = 20000.0, accountId = 2L, categoryId = 1L, isConfirmed = true),
            TransactionEntity(id = 2, type = TransactionType.EXPENSE, amount = 20568.0, accountId = 2L, categoryId = 2L, isConfirmed = true),
            TransactionEntity(id = 3, type = TransactionType.EXPENSE, amount = 1070.0, accountId = 2L, categoryId = 2L, isConfirmed = true)
        )
        assertEquals(-1638.0, MoneyRepository.computeExpectedBalance(bank, txs), 0.001)
    }
}
