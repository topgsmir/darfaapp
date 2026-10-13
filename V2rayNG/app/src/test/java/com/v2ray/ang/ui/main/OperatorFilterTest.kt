package com.v2ray.ang.ui.main

import org.junit.Assert.*
import org.junit.Test

class OperatorFilterTest {
    @Test fun initialStateShowsAllAndEnablesIranDirect() {
        assertEquals(OperatorFilter.ALL, MainUiState().operatorFilter)
        assertTrue(MainUiState().iranDirectEnabled)
    }

    @Test fun matchesOnlyTheRequestedMarker() {
        assertTrue(OperatorFilter.MCI.matches("🇳🇱 (m6)هلند_همراه_اول"))
        assertTrue(OperatorFilter.MCI.matches("همراه  اول"))
        assertTrue(OperatorFilter.IRANCELL.matches("ترکیه_ايرانسل"))
        assertTrue(OperatorFilter.ALL_OPERATORS.matches("نروژ_همه_اپراتورها"))
        assertFalse(OperatorFilter.ALL_OPERATORS.matches("ترکیه_ایرانسل"))
        assertFalse(OperatorFilter.MCI.matches("ترکیه_ایرانسل"))
        assertFalse(OperatorFilter.IRANCELL.matches("نروژ_همه_اپراتورها"))
    }

    @Test fun emptyAndUnknownRemarksAreSafe() {
        assertTrue(OperatorFilter.ALL.matches(""))
        assertTrue(OperatorFilter.ALL.matches("unknown"))
        OperatorFilter.entries.filter { it != OperatorFilter.ALL }.forEach {
            assertFalse(it.matches(""))
            assertFalse(it.matches("unknown"))
        }
    }
}
