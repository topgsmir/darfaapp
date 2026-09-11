package com.v2ray.ang.handler

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionUrlPolicyTest {

    @Test
    fun acceptsRequiredHostCaseInsensitively() {
        assertTrue(SubscriptionUrlPolicy.isAllowed("https://DL2.DARFANET.COM/sub#name", false))
    }

    @Test
    fun acceptsRequiredHostWithTrailingDot() {
        assertTrue(SubscriptionUrlPolicy.isAllowed("https://dl2.darfanet.com./sub", false))
    }

    @Test
    fun rejectsHostThatOnlyContainsRequiredHostText() {
        assertFalse(SubscriptionUrlPolicy.isAllowed("https://dl2.darfanet.com.evil.example/sub", false))
        assertFalse(SubscriptionUrlPolicy.isAllowed("https://evil.example/dl2.darfanet.com", false))
    }

    @Test
    fun rejectsMalformedOrEmptyUrls() {
        assertFalse(SubscriptionUrlPolicy.isAllowed("not a url", false))
        assertFalse(SubscriptionUrlPolicy.isAllowed("", false))
    }

    @Test
    fun ignoreRestrictionAllowsAnyInput() {
        assertTrue(SubscriptionUrlPolicy.isAllowed("https://example.com/sub", true))
    }
}
