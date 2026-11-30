package com.autoflow.moneymanager.ui.widget

import com.autoflow.moneymanager.data.local.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class WidgetDataHelperTest {

    @Test
    fun testDayWindowSpansFullCalendarDay() {
        val sampleCal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 28, 14, 35, 12)
            set(Calendar.MILLISECOND, 500)
        }
        val (start, end) = WidgetDateHelper.dayWindow(sampleCal.timeInMillis)

        val startCal = Calendar.getInstance().apply { timeInMillis = start }
        val endCal = Calendar.getInstance().apply { timeInMillis = end }

        assertEquals(2026, startCal.get(Calendar.YEAR))
        assertEquals(Calendar.NOVEMBER, startCal.get(Calendar.MONTH))
        assertEquals(28, startCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, startCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, startCal.get(Calendar.MINUTE))

        assertEquals(28, endCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(23, endCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(59, endCal.get(Calendar.MINUTE))
        assertTrue(end > start)
    }

    @Test
    fun testMonthWindowRespectsCustomStartDay() {
        val beforeStart = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 10, 10, 0, 0)
        }
        val (start, end) = WidgetDateHelper.monthWindow(beforeStart.timeInMillis, monthStartDay = 15)

        val startCal = Calendar.getInstance().apply { timeInMillis = start }
        val endCal = Calendar.getInstance().apply { timeInMillis = end }

        // Nov 10 with cycle start 15 falls inside Oct 15 .. Nov 14 cycle
        assertEquals(Calendar.OCTOBER, startCal.get(Calendar.MONTH))
        assertEquals(15, startCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(Calendar.NOVEMBER, endCal.get(Calendar.MONTH))
        assertEquals(14, endCal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun testFormatWidgetAmountRespectsHideBalances() {
        val settings = AppSettings(currencySymbol = "₹", decimalPlaces = 2, currencyPositionLeft = true)
        assertEquals("₹ 1,250.50", WidgetDateHelper.formatWidgetAmount(1250.5, settings, hideBalances = false))
        assertEquals("₹ ••••", WidgetDateHelper.formatWidgetAmount(1250.5, settings, hideBalances = true))
    }
}
