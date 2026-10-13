package com.v2ray.ang.core

import android.content.pm.PackageManager
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.V2rayConfig
import com.v2ray.ang.dto.CoreConfigContext
import com.v2ray.ang.handler.MmkvManager

/** Darfanet's opt-out routing for Iranian destinations and banking applications. */
object IranDirectRouting {
    const val IR_DOMAIN_RULE = "regexp:\\.ir$"
    const val IR_GEOIP_RULE = "geoip:ir"

    /**
     * Official package identifiers collected from published bank applications.
     * Missing packages are harmless: VpnService simply skips apps that are not installed.
     */
    val bankingPackages: Set<String> = setOf(
        "co.nilin.faraznative",                         // Iran Zamin
        "com.adpdigital.mbs.ayand",                    // Ayandeh
        "com.bki.mobilebanking",                       // Keshavarzi
        "com.citydi.hplus",                            // Shahr
        "com.farazpardazan.enbank",                    // Eghtesad Novin
        "com.isc.bsinew",                              // Saderat
        "com.parsmobapp",                              // Parsian
        "com.pmb.mobile",                              // Mellat
        "com.qmb.mobilebank",                          // Mehr Iran
        "com.refahbank.dpi.android",                   // Refah
        "com.samanpr.blu",                             // Blu
        "com.samanpr.mobillet",                        // Saman
        "com.tosan.dara.day",                          // Dey
        "com.tosan.dara.karafarin",                    // Karafarin
        "com.tosan.dara.maskan",                       // Maskan
        "com.tosan.dara.postbank",                     // Post Bank
        "com.tosan.dara.sarmayeh",                     // Sarmayeh
        "com.tosan.dara.sina",                         // Sina
        "com.tosan.dara.ttbank",                       // Tose'e Ta'avon
        "ir.bmi.bam.nativeweb",                        // Melli / Baam
        "ir.tejaratbank.tata.mobile.android.tejarat",  // Tejarat
        "mob.banking.android.pasargad",                // Pasargad
        "mob.banking.android.resalat",                 // Resalat
        "mob.banking.android.sepah",                   // Sepah
        "com.mydigipay.app.android",                   // Digipay
        "com.sibche.aspardproject.app"                 // Asan Pardakht
    )

    /** Package IDs selected by Darfanet for direct access on every installation. */
    val alwaysDirectPackages: Set<String> = bankingPackages + selectedDirectApps + setOf(
        "app.sepino",
        "cab.snapp.driver",
        "cab.snapp.passenger",
        "com.ada.mbank.bankette",
        "com.adpdigital.mbs.ayande",
        "com.bpm.mellatdynamicpin",
        "com.bpm.moba",
        "com.bpm.sign",
        "com.citydi.hplus",
        "com.digikala",
        "com.farsitel.bazaar",
        "com.gostaresh.mobilebank.boilerplate",
        "com.jabamaguest",
        "com.otp.bki",
        "com.refahbank.dpi.android",
        "com.sadadpsp.eva",
        "com.samanpr.blu",
        "com.sheypoor.mobile",
        "com.sibche.aspardproject.app",
        "com.tamin.taminhamrah",
        "digital.neobank",
        "ir.bmi.bam.nativeweb",
        "ir.divar",
        "ir.hafhashtad.android780",
        "ir.mobillet.app",
        "ir.partsoftware.cup",
        "ir.sep.sesoot",
        "ir.stts.bjt",
        "ir.zypod.app",
        "net.iranet.isc.sotp",
        "org.keshavarzi.signature.production",
        "org.rajman.neshan.traffic.tehran.navigator",
        "taxi.tap30.passenger",
        "www.taxiirn.ir.AAC_Customer_Taxi_All"
    )

    private val iranianBankLabelMarkers = listOf(
        "بانک ملی", "بانک ملت", "بانک صادرات", "بانک تجارت", "بانک سپه",
        "بانک پاسارگاد", "بانک پارسیان", "بانک سامان", "اقتصاد نوین", "بانک آینده",
        "بانک شهر", "بانک کشاورزی", "بانک مسکن", "بانک رفاه", "بانک رسالت",
        "پست بانک", "ایران زمین", "بانک سینا", "بانک دی", "بانک سرمایه",
        "بانک کارآفرین", "توسعه تعاون", "مهر ایران", "بانک خاورمیانه",
        "بانک گردشگری", "صنعت و معدن", "توسعه صادرات", "بانکداری ایرانی"
    )

    fun installedDirectPackages(packageManager: PackageManager): Set<String> =
        @Suppress("DEPRECATION")
        packageManager.getInstalledApplications(0)
            .asSequence()
            .filter { app ->
                app.packageName in alwaysDirectPackages ||
                    isIranianBankLabel(packageManager.getApplicationLabel(app).toString())
            }
            .mapTo(mutableSetOf()) { it.packageName }

    internal fun isIranianBankLabel(label: String): Boolean {
        val normalized = label.lowercase().replace('ي', 'ی').replace('ك', 'ک')
        return iranianBankLabelMarkers.any(normalized::contains)
    }

    fun isEnabled(): Boolean =
        MmkvManager.decodeSettingsBool(AppConfig.PREF_IRAN_DIRECT_ENABLED, true)

    internal fun useAutomaticExclusions(allowedApps: Set<String>, directApps: Set<String>): Boolean =
        allowedApps.isEmpty() && directApps.isNotEmpty()

    internal fun dnsRules(enabled: Boolean): List<CoreConfigContext.RoutingDomainRule> =
        if (enabled) listOf(
            CoreConfigContext.RoutingDomainRule(listOf(IR_DOMAIN_RULE), AppConfig.TAG_DIRECT)
        ) else emptyList()

    fun applyTo(routing: V2rayConfig.RoutingBean) {
        // Resolve at the Iran IP rule before a user's catch-all proxy rule can match.
        routing.domainStrategy = "IPOnDemand"
        routing.rules.addAll(
            0,
            listOf(
                V2rayConfig.RoutingBean.RulesBean(
                    domain = listOf(IR_DOMAIN_RULE),
                    outboundTag = AppConfig.TAG_DIRECT,
                    network = "tcp,udp"
                ),
                V2rayConfig.RoutingBean.RulesBean(
                    ip = listOf(IR_GEOIP_RULE),
                    outboundTag = AppConfig.TAG_DIRECT,
                    network = "tcp,udp"
                )
            )
        )
    }

    /** Apply the same high-priority rules to user supplied custom JSON profiles. */
    fun applyToCustomConfig(config: JsonObject) {
        val routing = config.get("routing")
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?: JsonObject().also { config.add("routing", it) }
        routing.addProperty("domainStrategy", "IPOnDemand")

        val oldRules = routing.get("rules")
            ?.takeIf { it.isJsonArray }
            ?.asJsonArray
            ?: JsonArray()
        val mergedRules = JsonArray().apply {
            add(jsonRule("domain", IR_DOMAIN_RULE))
            add(jsonRule("ip", IR_GEOIP_RULE))
            oldRules.forEach(::add)
        }
        routing.add("rules", mergedRules)

        val outbounds = config.get("outbounds")
            ?.takeIf { it.isJsonArray }
            ?.asJsonArray
            ?: JsonArray().also { config.add("outbounds", it) }
        val hasDirectOutbound = outbounds.any { element ->
            element.isJsonObject && element.asJsonObject.get("tag")?.asString == AppConfig.TAG_DIRECT
        }
        if (!hasDirectOutbound) {
            outbounds.add(JsonObject().apply {
                addProperty("tag", AppConfig.TAG_DIRECT)
                addProperty("protocol", AppConfig.PROTOCOL_FREEDOM)
                add("settings", JsonObject())
            })
        }
    }

    private fun jsonRule(field: String, value: String) = JsonObject().apply {
        addProperty("type", "field")
        add(field, JsonArray().apply { add(value) })
        addProperty("network", "tcp,udp")
        addProperty("outboundTag", AppConfig.TAG_DIRECT)
    }
}
