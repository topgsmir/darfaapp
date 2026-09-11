package com.v2ray.ang.handler

import com.v2ray.ang.util.Utils
import java.net.URI

object SubscriptionUrlPolicy {
    const val REQUIRED_HOST = "dl2.darfanet.com"

    fun isAllowed(url: String, ignoreRestriction: Boolean): Boolean {
        if (ignoreRestriction) return true
        return runCatching {
            URI(Utils.fixIllegalUrl(url.trim())).host
                ?.trimEnd('.')
                ?.equals(REQUIRED_HOST, ignoreCase = true) == true
        }.getOrDefault(false)
    }
}
