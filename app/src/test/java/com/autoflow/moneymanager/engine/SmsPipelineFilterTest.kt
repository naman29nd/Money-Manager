package com.autoflow.moneymanager.engine

import com.autoflow.moneymanager.data.local.AppSettings
import com.autoflow.moneymanager.data.local.IgnoredSmsSource
import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.data.local.entity.AccountType
import com.autoflow.moneymanager.engine.sms.SmsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsPipelineFilterTest {

    @Test
    fun `default AppSettings and AccountEntity currency use Indian Rupees`() {
        val defaults = AppSettings()
        assertEquals("₹", defaults.currencySymbol)
        assertEquals("INR", defaults.currencyIso)
        assertEquals("₹", AccountEntity(name = "Cash", type = AccountType.CASH).currency)
    }

    @Test
    fun `SmsParser extracts both 4 and 5 digit account or card suffixes`() {
        val sms5 = "INR 1,250.00 debited from A/c XXXXX45678 on 12-Dec-26 by UPI to Zepto."
        val parsed5 = SmsParser.parse(sms5, "VK-HDFCBK")
        assertNotNull(parsed5)
        assertEquals("45678", parsed5!!.accountSuffix)

        val card5 = "Spent Rs. 999 on your IDFC Credit Card ending 54321 at Swiggy."
        val parsedCard = SmsParser.parse(card5, "VM-IDFCFB")
        assertNotNull(parsedCard)
        assertEquals("54321", parsedCard!!.accountSuffix)
        assertTrue(parsedCard.isCard)
    }

    @Test
    fun `standalone ignored bank or card suffix mutes matching 4 or 5 digit SMS`() {
        val parsed = SmsParser.parse("Rs. 500 debited from A/c XXXXX45678 to Swiggy.", "VK-HDFCBK")!!
        val accounts = listOf(AccountEntity(id = 1, name = "HDFC Personal", type = AccountType.BANK, accountNumberSuffix = "1111"))
        val resolution = SmsPipelineProcessor.resolveAccountFromList(accounts, parsed)

        assertFalse(resolution.matchedExplicitly)
        val ignoredRules = listOf(IgnoredSmsSource(suffix = "45678", label = "Work HDFC", isCard = false))
        assertTrue(SmsPipelineProcessor.shouldIgnoreSmsSource(parsed, ignoredRules, resolution))

        val ignoredTail4 = listOf(IgnoredSmsSource(suffix = "5678", label = "Work Tail 4", isCard = false))
        assertTrue(SmsPipelineProcessor.shouldIgnoreSmsSource(parsed, ignoredTail4, resolution))

        val unrelatedRule = listOf(IgnoredSmsSource(suffix = "9999", label = "Other", isCard = true))
        assertFalse(SmsPipelineProcessor.shouldIgnoreSmsSource(parsed, unrelatedRule, resolution))
    }

    @Test
    fun `in-app account with ignoreAutoSms mutes only that account even at same bank`() {
        val personal = AccountEntity(id = 1, name = "HDFC Personal", type = AccountType.BANK, accountNumberSuffix = "1111", ignoreAutoSms = false)
        val work = AccountEntity(id = 2, name = "HDFC Work", type = AccountType.BANK, accountNumberSuffix = "2222", ignoreAutoSms = true)
        val accounts = listOf(personal, work)

        val workSms = SmsParser.parse("Rs. 800 debited from HDFC A/c XX2222 to Uber.", "VK-HDFCBK")!!
        val workRes = SmsPipelineProcessor.resolveAccountFromList(accounts, workSms)
        assertTrue(workRes.matchedExplicitly)
        assertEquals(work.id, workRes.account.id)
        assertTrue(SmsPipelineProcessor.shouldIgnoreSmsSource(workSms, emptyList(), workRes))

        val personalSms = SmsParser.parse("Rs. 150 debited from HDFC A/c XX1111 to Chai.", "VK-HDFCBK")!!
        val personalRes = SmsPipelineProcessor.resolveAccountFromList(accounts, personalSms)
        assertTrue(personalRes.matchedExplicitly)
        assertEquals(personal.id, personalRes.account.id)
        assertFalse(SmsPipelineProcessor.shouldIgnoreSmsSource(personalSms, emptyList(), personalRes))
    }
}
