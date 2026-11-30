package com.autoflow.moneymanager.ui.model

import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.data.local.entity.BudgetEntity
import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.TransactionEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.local.entity.TransactionWithDetails

enum class BottomNavTab(val label: String) {
    TRANS("Trans."),
    STATS("Stats"),
    ACCOUNTS("Accounts"),
    MORE("More")
}

enum class TransSubTab(val label: String) {
    DAILY("Daily"),
    CALENDAR("Calendar"),
    MONTHLY("Monthly"),
    TOTAL("Total"),
    NOTE("Note")
}

enum class StatsPeriodMode(val label: String) {
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    ANNUALLY("Annually")
}

data class PeriodSummary(
    val income: Double = 0.0,
    val expense: Double = 0.0,
    val total: Double = 0.0
)

data class DayTransactionGroup(
    val dayKey: String,
    val dayNumber: String,
    val dayOfWeekShort: String, // Mon, Tue, Wed...
    val dayOfWeekInt: Int,      // Calendar.SUNDAY etc.
    val yearMonthText: String,  // 11.2026
    val dayTimestamp: Long,
    val totalIncome: Double,
    val totalExpense: Double,
    val transactions: List<TransactionWithDetails>
)

data class CalendarDayCell(
    val dayOfMonth: Int,
    val monthIndex: Int, // 0..11
    val year: Int,
    val isCurrentMonth: Boolean,
    val isFirstOfMonth: Boolean,
    val isToday: Boolean,
    val dayOfWeek: Int,
    val income: Double,
    val expense: Double,
    val transactions: List<TransactionWithDetails>
)

data class WeeklyBreakdownRow(
    val label: String, // e.g., "11.01 ~ 11.07"
    val income: Double,
    val expense: Double,
    val transactions: List<TransactionWithDetails>
)

data class MonthlyBreakdownRow(
    val year: Int,
    val monthIndex: Int, // 0..11
    val monthLabel: String, // Nov, Oct...
    val dateRangeLabel: String, // 11.01 ~ 11.30
    val income: Double,
    val expense: Double,
    val weeks: List<WeeklyBreakdownRow>
)

data class CategoryBreakdown(
    val category: CategoryEntity,
    val amount: Double,
    val percentage: Double, // 0..100
    val transactionCount: Int,
    val transactions: List<TransactionWithDetails>
)

data class AccountGroupSummary(
    val groupName: String,
    val netTotal: Double,
    val accounts: List<AccountEntity>
)

data class BudgetProgressItem(
    val budget: BudgetEntity,
    val label: String,
    val spent: Double,
    val remaining: Double,
    val progressFraction: Float
)

data class TotalOverviewData(
    val periodRangeLabel: String,
    val prevMonthExpensePct: Int,
    val cashAccountsExpense: Double,
    val cardExpense: Double,
    val transferCashAccounts: Double,
    val overallBudget: BudgetProgressItem?,
    val categoryBudgets: List<BudgetProgressItem>
)

data class TransactionFilter(
    val accountIds: Set<Long> = emptySet(),
    val categoryIds: Set<Long> = emptySet(),
    val tags: Set<String> = emptySet(),
    val type: TransactionType? = null
) {
    val isActive: Boolean
        get() = accountIds.isNotEmpty() || categoryIds.isNotEmpty() || tags.isNotEmpty() || type != null
}
