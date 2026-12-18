package com.autoflow.moneymanager.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryManagerHelpersTest {

    @Test
    fun testTakeGraphemesPreservesCompoundEmojiAndBoundaries() {
        assertEquals("", takeGraphemes("", 2))
        assertEquals("", takeGraphemes("abc", 0))
        assertEquals("🍔", takeGraphemes("🍔", 2))
        assertEquals("🍔🍕", takeGraphemes("🍔🍕🎉", 2))
        assertEquals("🇮🇳🍔", takeGraphemes("🇮🇳🍔🎉", 2))
        assertEquals("👨‍👩‍👧‍👦🎉", takeGraphemes("👨‍👩‍👧‍👦🎉✨", 2))
        assertEquals("👍🏽❤️", takeGraphemes("👍🏽❤️✨", 2))
        assertEquals("ab", takeGraphemes("abcd", 2))
    }
}
