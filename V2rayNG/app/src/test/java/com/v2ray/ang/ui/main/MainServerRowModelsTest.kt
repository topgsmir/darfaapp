package com.v2ray.ang.ui.main

import org.junit.Assert.assertEquals
import org.junit.Test

class MainServerRowModelsTest {

    @Test
    fun extractsCountryFlagFromRemarks() {
        assertEquals("🇮🇷", extractCountryFlag("Darfanet 🇮🇷 Tehran"))
        assertEquals("🇩🇪", extractCountryFlag("🇩🇪 Frankfurt"))
    }

    @Test
    fun returnsEmptyWhenRemarksHaveNoCountryFlag() {
        assertEquals("", extractCountryFlag("Darfanet Tehran"))
        assertEquals("", extractCountryFlag("⭐ Premium"))
    }
}
