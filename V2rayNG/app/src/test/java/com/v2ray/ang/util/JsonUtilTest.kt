package com.v2ray.ang.util

import org.junit.Assert.assertTrue
import org.junit.Test

class JsonUtilTest {
    @Test
    fun literalNullRequestHeadersAreTreatedAsEmpty() {
        assertTrue(JsonUtil.parseHeadersToMap(null).isEmpty())
        assertTrue(JsonUtil.parseHeadersToMap("").isEmpty())
        assertTrue(JsonUtil.parseHeadersToMap("null").isEmpty())
        assertTrue(JsonUtil.parseHeadersToMap("  NULL  ").isEmpty())
    }
}
