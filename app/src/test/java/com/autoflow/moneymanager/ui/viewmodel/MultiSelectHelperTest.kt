package com.autoflow.moneymanager.ui.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Test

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
}
