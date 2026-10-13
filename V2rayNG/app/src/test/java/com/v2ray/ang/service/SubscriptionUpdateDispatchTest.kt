package com.v2ray.ang.service

import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.SubscriptionUpdateMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SubscriptionUpdateDispatchTest {
    @Test fun originalUpdateCommandPreservesForcedAndConfiguredDownloadBehavior() {
        listOf(false, true).forEach { forced ->
            listOf(false, true).forEach { configured ->
                val message = SubscriptionUpdateMessage(AppConfig.MSG_SUB_UPDATE_START, forced, listOf("sub"))
                assertEquals(forced || configured, subscriptionDownloadRequired(message, configured))
            }
        }
    }

    @Test fun postprocessingNeverDownloadsAgainEvenWhenAutoDownloadPreferenceIsEnabled() {
        listOf(false, true).forEach { forced ->
            listOf(false, true).forEach { configured ->
                val message = SubscriptionUpdateMessage(AppConfig.MSG_SUB_POSTPROCESS_START, forced, listOf("sub"))
                assertFalse(subscriptionDownloadRequired(message, configured))
            }
        }
    }
}
