package com.v2ray.ang.handler

import com.google.gson.Gson
import com.v2ray.ang.dto.entities.SubscriptionItem
import org.junit.Assert.*
import org.junit.Test

class SubscriptionRefreshTest {
    @Test fun releasedSubscriptionsKeepTheirDataButAlwaysRefreshEveryFifteenMinutes() {
        val item = Gson().fromJson(
            """{"remarks":"old","url":"https://dl2.darfanet.com/sub","autoUpdate":false,"updateInterval":60,"lastUpdated":12345,"enabled":false,"requestHeaders":"X-Test: value"}""",
            SubscriptionItem::class.java
        )
        SubscriptionUpdater.enforceSchedule(item)
        assertTrue(item.autoUpdate)
        assertEquals(15L, item.updateInterval)
        assertEquals(12345L, item.lastUpdated)
        assertFalse(item.enabled)
        assertEquals("old", item.remarks)
        assertEquals("X-Test: value", item.requestHeaders)
    }

    @Test fun localGroupsAreNotTurnedIntoSubscriptions() {
        val item = SubscriptionItem(url = "", autoUpdate = false, updateInterval = 60)
        SubscriptionUpdater.enforceSchedule(item)
        assertFalse(item.autoUpdate)
        assertEquals(60L, item.updateInterval)
    }

    @Test fun delayHandlesNewOverdueFutureAndReplacementTimes() {
        assertEquals(0L, SubscriptionUpdater.initialDelayMillis(-1, 1_000_000, false))
        assertEquals(0L, SubscriptionUpdater.initialDelayMillis(1, 1_000_000, false))
        assertEquals(800_000L, SubscriptionUpdater.initialDelayMillis(100_000, 200_000, false))
        assertEquals(900_000L, SubscriptionUpdater.initialDelayMillis(1_000_000, 200_000, false))
        assertEquals(5_000L, SubscriptionUpdater.initialDelayMillis(-1, 1_000_000, true))
    }

    @Test fun downloadsUseDirectNetworkAndRetainCustomHeadersWithoutLocalProxy() {
        val item = SubscriptionItem(userAgent = "test", requestHeaders = "{\"X-Test\":\"value\"}")
        val request = AngConfigManager.subscriptionDownloadRequest("https://dl2.darfanet.com/sub", item)
        assertTrue(request.directNetwork)
        assertEquals(0, request.httpPort)
        assertNull(request.proxyUsername)
        assertNull(request.proxyPassword)
        assertEquals(item.userAgent, request.userAgent)
        assertEquals(item.requestHeaders, request.requestHeaders)
    }
}
