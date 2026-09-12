package com.v2ray.ang.handler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SelectedProfileResolverTest {

    @Test
    fun `keeps selected profile when its payload exists`() {
        val profiles = mapOf("selected" to "selected-profile", "fallback" to "fallback-profile")

        val result = SelectedProfileResolver.resolve(
            selectedGuid = "selected",
            candidateGuids = profiles.keys,
            decode = profiles::get,
        )

        assertEquals("selected" to "selected-profile", result)
    }

    @Test
    fun `uses first decodable profile when selection is stale`() {
        val profiles = mapOf("valid" to "valid-profile")

        val result = SelectedProfileResolver.resolve(
            selectedGuid = "stale",
            candidateGuids = listOf("stale", "missing", "valid"),
            decode = profiles::get,
        )

        assertEquals("valid" to "valid-profile", result)
    }

    @Test
    fun `returns null when no profile payload exists`() {
        val result = SelectedProfileResolver.resolve<String>(
            selectedGuid = "stale",
            candidateGuids = listOf("stale", "missing"),
            decode = { null },
        )

        assertNull(result)
    }
}
