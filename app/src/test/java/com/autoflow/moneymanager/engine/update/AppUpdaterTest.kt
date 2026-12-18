package com.autoflow.moneymanager.engine.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun testVersionComparison() {
        assertTrue(AppUpdater.isNewerVersion("v1.0.1", "1.0.0"))
        assertTrue(AppUpdater.isNewerVersion("v1.1.0", "1.0.9"))
        assertTrue(AppUpdater.isNewerVersion("2.0.0", "1.9.9"))
        assertFalse(AppUpdater.isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(AppUpdater.isNewerVersion("1.0.0", "1.0.1"))
    }

    @Test
    fun testParseReleaseJsonExtractsApkAsset() {
        val sampleJson = """
            {
              "tag_name": "v1.0.2",
              "name": "Money Manager v1.0.2",
              "body": "- Home screen widgets\n- In-app updater",
              "html_url": "https://github.com/naman29nd/Money-Manager/releases/tag/v1.0.2",
              "published_at": "2026-11-28T14:00:00Z",
              "assets": [
                {
                  "name": "notes.txt",
                  "size": 120,
                  "browser_download_url": "https://example.com/notes.txt"
                },
                {
                  "name": "MoneyManager.apk",
                  "size": 11534336,
                  "browser_download_url": "https://github.com/naman29nd/Money-Manager/releases/download/v1.0.2/MoneyManager.apk"
                }
              ]
            }
        """.trimIndent()

        val info = AppUpdater.parseReleaseJson(sampleJson)
        assertEquals("v1.0.2", info.tagName)
        assertEquals("1.0.2", info.versionName)
        assertEquals("MoneyManager.apk", info.apkFileName)
        assertEquals(11534336L, info.apkSizeBytes)
        assertTrue(info.apkUrl!!.endsWith("MoneyManager.apk"))
    }

    @Test
    fun testParseReleaseNotesExtractsCleanHighlightsAndCompleteLog() {
        val raw = """
            ### Changes in v1.0.5
            - **Ignore SMS alerts once or forever:** Tap `Ignore` for `Ignore once` vs always.
            - **Hide work bank accounts & cards:** Filter by last 4-5 digits in `AccountsScreen`.
            ### Technical Details
            - Added `AccountEntity.ignoreAutoSms` with Room `MIGRATION_4_5`.
        """.trimIndent()

        val parsed = AppUpdater.parseReleaseNotesDisplay(raw)
        assertEquals(
            listOf(
                "Ignore SMS alerts once or forever",
                "Hide work bank accounts & cards"
            ),
            parsed.highlights
        )
        assertTrue(parsed.completeLogLines.any { it.second && it.first == "Technical Details" })
        assertTrue(parsed.completeLogLines.any { !it.second && it.first.contains("MIGRATION_4_5") })
        assertFalse(parsed.highlights.any { it.contains("**") || it.contains("`") || it.contains("###") })
    }

    @Test(expected = IllegalArgumentException::class)
    fun testParseMalformedJsonThrowsInsteadOfHanging() {
        AppUpdater.parseReleaseJson("{ broken html portal }")
    }
}
