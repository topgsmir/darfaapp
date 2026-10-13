package com.v2ray.ang.core

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.V2rayConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IranDirectRoutingTest {
    @Test
    fun iranDnsUsesDirectRouteOnlyWhileEnabled() {
        assertTrue(IranDirectRouting.dnsRules(false).isEmpty())
        val rules = IranDirectRouting.dnsRules(true)
        assertEquals(listOf(IranDirectRouting.IR_DOMAIN_RULE), rules.single().domain)
        assertEquals(AppConfig.TAG_DIRECT, rules.single().outboundTag)
    }
    @Test
    fun automaticBypassDoesNotTurnOtherTrafficIntoDirectTraffic() {
        assertTrue(IranDirectRouting.useAutomaticExclusions(emptySet(), setOf("app.sepino")))
        assertEquals(false, IranDirectRouting.useAutomaticExclusions(setOf("browser"), setOf("app.sepino")))
        assertEquals(false, IranDirectRouting.useAutomaticExclusions(emptySet(), emptySet()))
        assertEquals(false, IranDirectRouting.useAutomaticExclusions(setOf("browser"), emptySet()))
    }
    @Test
    fun extractedPackagesAreCompleteAndPreserveExistingDefaults() {
        assertEquals(89, selectedDirectApps.size)
        assertTrue(IranDirectRouting.alwaysDirectPackages.containsAll(selectedDirectApps))
        assertTrue("app.sepino" in selectedDirectApps)
        assertTrue("com.ada.mbank.mehr" in selectedDirectApps)
        assertTrue("ir.tejaratbank.totp.mobile.android" in selectedDirectApps)
        assertTrue("com.aparat.filimo" in selectedDirectApps)
        assertTrue("taxi.tap30.driver" in selectedDirectApps)
        assertTrue("com.tosan.dara.maskan" in IranDirectRouting.alwaysDirectPackages)
    }

    @Test
    fun `recognizes Iranian banking labels and ignores unrelated apps`() {
        assertTrue(IranDirectRouting.isIranianBankLabel("همراه بانک ملی ایران"))
        assertTrue(IranDirectRouting.isIranianBankLabel("موبایل بانک كشاورزی"))
        assertEquals(false, IranDirectRouting.isIranianBankLabel("فروشگاه اینترنتی"))
        assertEquals(false, IranDirectRouting.isIranianBankLabel("Foreign Mobile Bank"))
        assertTrue("cab.snapp.passenger" in IranDirectRouting.alwaysDirectPackages)
        assertTrue("com.digikala" in IranDirectRouting.alwaysDirectPackages)
        assertTrue("app.sepino" in IranDirectRouting.alwaysDirectPackages)
    }

    @Test
    fun `typed routing gets separate high priority Iran rules`() {
        assertEquals("regexp:\\.ir$", IranDirectRouting.IR_DOMAIN_RULE)
        val existing = V2rayConfig.RoutingBean.RulesBean(outboundTag = AppConfig.TAG_PROXY)
        val routing = V2rayConfig.RoutingBean("AsIs", rules = arrayListOf(existing))

        IranDirectRouting.applyTo(routing)

        assertEquals("IPOnDemand", routing.domainStrategy)
        assertEquals(listOf(IranDirectRouting.IR_DOMAIN_RULE), routing.rules[0].domain)
        assertEquals(listOf(IranDirectRouting.IR_GEOIP_RULE), routing.rules[1].ip)
        assertEquals(AppConfig.TAG_DIRECT, routing.rules[0].outboundTag)
        assertEquals(AppConfig.TAG_DIRECT, routing.rules[1].outboundTag)
        assertEquals(existing, routing.rules[2])
    }

    @Test
    fun `custom config preserves rules and adds freedom outbound`() {
        val existingRule = JsonObject().apply { addProperty("outboundTag", "proxy") }
        val config = JsonObject().apply {
            add("routing", JsonObject().apply {
                add("rules", JsonArray().apply { add(existingRule) })
            })
            add("outbounds", JsonArray())
        }

        IranDirectRouting.applyToCustomConfig(config)

        val routing = config.getAsJsonObject("routing")
        val rules = routing.getAsJsonArray("rules")
        assertEquals("IPOnDemand", routing.get("domainStrategy").asString)
        assertEquals(IranDirectRouting.IR_DOMAIN_RULE, rules[0].asJsonObject.getAsJsonArray("domain")[0].asString)
        assertEquals(IranDirectRouting.IR_GEOIP_RULE, rules[1].asJsonObject.getAsJsonArray("ip")[0].asString)
        assertEquals("proxy", rules[2].asJsonObject.get("outboundTag").asString)
        assertTrue(config.getAsJsonArray("outbounds").any {
            it.asJsonObject.get("tag")?.asString == AppConfig.TAG_DIRECT
        })
    }
}
