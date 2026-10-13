package com.v2ray.ang.handler

import com.google.gson.Gson
import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.dto.SubscriptionUpdateResult
import androidx.work.ListenableWorker
import androidx.work.ExistingPeriodicWorkPolicy
import kotlinx.coroutines.CancellationException
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class SubscriptionRefreshTest {
    @Test fun appStartupKeepsCadenceAndOnlyExplicitRescheduleReplacesWork() {
        assertEquals(ExistingPeriodicWorkPolicy.UPDATE, SubscriptionUpdater.schedulingPolicy(false))
        assertEquals(ExistingPeriodicWorkPolicy.REPLACE, SubscriptionUpdater.schedulingPolicy(true))
    }

    @Test fun unreadableSubscriptionRetriesWithFailureDetail() {
        val error = IOException("storage")
        val errors = mutableListOf<Exception>()
        assertEquals(ListenableWorker.Result.retry(), SubscriptionUpdater.refreshSubscription(
            "sub", { throw error },
            { fail("Must not download"); SubscriptionUpdateResult() },
            { fail("Must not notify") }, { errors += it }
        ))
        assertEquals(listOf(error), errors)
    }

    @Test fun periodicRefreshDownloadsBeforeAcknowledgingAndNotifiesByGuid() {
        val events = mutableListOf<String>()
        val result = SubscriptionUpdater.refreshSubscription(
            "sub",
            { SubscriptionItem(remarks = "Subscription", url = "https://dl2.darfanet.com/sub") },
            { cache ->
                assertEquals("sub", cache.guid)
                events += "download"
                SubscriptionUpdateResult(configCount = 3, successCount = 1)
            },
            { guid -> events += "updated:$guid" },
            { fail("Unexpected failure") }
        )
        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(listOf("download", "updated:sub"), events)
    }

    @Test fun failedEmptyAndPartiallyFailedDownloadsRetryWithoutSuccessNotification() {
        listOf(
            SubscriptionUpdateResult(failureCount = 1),
            SubscriptionUpdateResult(),
            SubscriptionUpdateResult(successCount = 1, failureCount = 1)
        ).forEach { downloadResult ->
            assertEquals(ListenableWorker.Result.retry(), SubscriptionUpdater.refreshSubscription(
                "sub",
                { SubscriptionItem(url = "https://dl2.darfanet.com/sub") },
                { downloadResult },
                { fail("Failed download must not announce success") },
                { fail("No exception expected") }
            ))
        }
    }

    @Test fun missingDisabledAndLocalGroupsDoNotDownloadOrNotify() {
        listOf(
            null to SubscriptionItem(url = "https://dl2.darfanet.com/sub"),
            "" to SubscriptionItem(url = "https://dl2.darfanet.com/sub"),
            " " to SubscriptionItem(url = "https://dl2.darfanet.com/sub"),
            "deleted" to null,
            "disabled" to SubscriptionItem(url = "https://dl2.darfanet.com/sub", enabled = false),
            "local" to SubscriptionItem(url = " ")
        ).forEach { (id, item) ->
            assertEquals(ListenableWorker.Result.success(), SubscriptionUpdater.refreshSubscription(
                id, { item },
                { fail("Must not download"); SubscriptionUpdateResult() },
                { fail("Must not notify") },
                { fail("No exception expected") }
            ))
        }
    }

    @Test fun downloadExceptionRetriesButCompletedDownloadDoesNotRetryOnNotificationFailure() {
        val error = IOException("offline")
        val errors = mutableListOf<Exception>()
        assertEquals(ListenableWorker.Result.retry(), SubscriptionUpdater.refreshSubscription(
            "sub", { SubscriptionItem(url = "https://dl2.darfanet.com/sub") },
            { throw error }, { fail("Must not notify") }, { errors += it }
        ))
        assertEquals(ListenableWorker.Result.success(), SubscriptionUpdater.refreshSubscription(
            "sub", { SubscriptionItem(url = "https://dl2.darfanet.com/sub") },
            { SubscriptionUpdateResult(successCount = 1) },
            { throw error }, { errors += it }
        ))
        assertEquals(listOf(error, error), errors)
    }

    @Test fun skippedDownloadReturnsSuccessWithoutNotifying() {
        assertEquals(ListenableWorker.Result.success(), SubscriptionUpdater.refreshSubscription(
            "sub", { SubscriptionItem(url = "https://dl2.darfanet.com/sub") },
            { SubscriptionUpdateResult(skipCount = 1) }, { fail("Must not notify") },
            { fail("No exception expected") }
        ))
    }

    @Test(expected = CancellationException::class)
    fun periodicRefreshRetainsWorkerCancellation() {
        SubscriptionUpdater.refreshSubscription(
            "sub", { SubscriptionItem(url = "https://dl2.darfanet.com/sub") },
            { throw CancellationException("stopped") }, {},
            { fail("Cancellation is not a download failure") }
        )
    }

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
