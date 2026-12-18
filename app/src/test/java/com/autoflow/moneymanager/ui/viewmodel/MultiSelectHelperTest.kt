package com.autoflow.moneymanager.ui.viewmodel

import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class MultiSelectHelperTest {

    @Test
    fun `toggleDateSelection selects all ids of a date when none or partial selected`() {
        val dateIds = listOf(10L, 11L, 12L)
        assertEquals(setOf(10L, 11L, 12L), MainViewModel.toggleDateSelection(emptySet(), dateIds))
        assertEquals(setOf(1L, 10L, 11L, 12L), MainViewModel.toggleDateSelection(setOf(1L, 10L), dateIds))
    }

    @Test
    fun `toggleDateSelection deselects only that date when all of its ids are already selected`() {
        val dateIds = listOf(10L, 11L, 12L)
        val current = setOf(1L, 10L, 11L, 12L)
        assertEquals(setOf(1L), MainViewModel.toggleDateSelection(current, dateIds))
    }

    @Test
    fun `toggleAllSelection selects all visible ids and clears when all selected`() {
        val allIds = listOf(1L, 2L, 3L, 4L)
        assertEquals(setOf(1L, 2L, 3L, 4L), MainViewModel.toggleAllSelection(emptySet(), allIds))
        assertEquals(setOf(1L, 2L, 3L, 4L), MainViewModel.toggleAllSelection(setOf(2L), allIds))
        assertEquals(emptySet<Long>(), MainViewModel.toggleAllSelection(setOf(1L, 2L, 3L, 4L), allIds))
        assertEquals(emptySet<Long>(), MainViewModel.toggleAllSelection(setOf(1L), emptyList()))
    }

    @Test
    fun `combineDateWithCurrentTime preserves target calendar date and current clock time`() {
        val targetDay = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 14, 2, 10, 0)
        }.timeInMillis
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 19, 17, 45, 30)
        }.timeInMillis

        val combined = Calendar.getInstance().apply {
            timeInMillis = MainViewModel.combineDateWithCurrentTime(targetDay, now)
        }
        assertEquals(2026, combined.get(Calendar.YEAR))
        assertEquals(Calendar.NOVEMBER, combined.get(Calendar.MONTH))
        assertEquals(14, combined.get(Calendar.DAY_OF_MONTH))
        assertEquals(17, combined.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, combined.get(Calendar.MINUTE))
    }

    @Test
    fun `computeEqualSplit splits paid total into exact personal and others shares`() {
        assertEquals(500.0 to 2000.0, MainViewModel.computeEqualSplit(2500.0, 5))
        val (mine3, others3) = MainViewModel.computeEqualSplit(1000.0, 3)
        assertEquals(333.33, mine3, 0.001)
        assertEquals(666.67, others3, 0.001)
        assertEquals(1000.0, mine3 + others3, 0.001)
    }

    @Test
    fun `computeReorderedCategories assigns contiguous 1-based orderSeq matching list position`() {
        val cats = listOf(
            CategoryEntity(id = 3, name = "Food", icon = "", type = TransactionType.EXPENSE, orderSeq = 9),
            CategoryEntity(id = 1, name = "Rent", icon = "", type = TransactionType.EXPENSE, orderSeq = 2),
            CategoryEntity(id = 2, name = "Travel", icon = "", type = TransactionType.EXPENSE, orderSeq = 5)
        )
        val reordered = MainViewModel.computeReorderedCategories(cats)
        assertEquals(listOf(1, 2, 3), reordered.map { it.orderSeq })
        assertEquals(listOf(3L, 1L, 2L), reordered.map { it.id })
    }
}
