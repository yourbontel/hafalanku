package com.hafalan.quranmutun.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLayoutTest {

    @Test
    fun `classifies phone, medium tablet, and expanded tablet widths`() {
        val phone = classifyScreenWidth(412)
        assertEquals(ScreenLayoutClass.COMPACT, phone)
        assertFalse(phone.useNavigationRail)
        assertFalse(phone.useTwoPaneLayout)

        val mediumTablet = classifyScreenWidth(640)
        assertEquals(ScreenLayoutClass.MEDIUM, mediumTablet)
        assertTrue(mediumTablet.useNavigationRail)
        assertFalse(mediumTablet.useTwoPaneLayout)

        val expandedTablet = classifyScreenWidth(840)
        assertEquals(ScreenLayoutClass.EXPANDED, expandedTablet)
        assertTrue(expandedTablet.useNavigationRail)
        assertTrue(expandedTablet.useTwoPaneLayout)
    }
}
