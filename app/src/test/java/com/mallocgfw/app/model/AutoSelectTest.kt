package com.mallocgfw.app.model

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AutoSelectTest {
    @Before
    fun english() {
        AppTextLanguage.current = TextLanguage.English
    }

    private fun node(id: String, name: String, latency: Int = 0, group: String = "g", bps: Long = 0, favorite: Boolean = false) = ServerNode(
        id = id, groupId = group, name = name, code = id, subscription = "s", region = "", latencyMs = latency,
        protocol = "VLESS", security = "tls", transport = "tcp", description = "", address = "$id.example.com", port = "443",
        flow = "", stable = latency > 0, favorite = favorite, rawUri = "",
        downloadBps = bps, downloadTestedAtMs = if (bps != 0L) NOW else 0L,
    )

    private val all: (ServerNode) -> Boolean = { true }

    @Test
    fun regionsComeFromFlagsNamesAndCodes() {
        assertEquals("JP", NodeRegions.detect("🇯🇵 东京 01")?.code)
        assertEquals("HK", NodeRegions.detect("香港 IEPL 02")?.code)
        assertEquals("US", NodeRegions.detect("US-LosAngeles-3")?.code)
        assertEquals("SG", NodeRegions.detect("sg01 | 1x")?.code)
        assertEquals("GB", NodeRegions.detect("🇬🇧 London")?.code)
        // Relays name the entry city too: the exit wins over mainland China.
        assertEquals("HK", NodeRegions.detect("上海 → 香港 IPLC")?.code)
        assertEquals("CN", NodeRegions.detect("上海电信")?.code)
        // Words that merely contain a code or a short word are not countries.
        assertNull(NodeRegions.detect("Plus Premium"))
        assertNull(NodeRegions.detect("NO.1 Fast"))
        assertEquals("🇯🇵", NodeRegions.flagOf("JP"))
    }

    @Test
    fun poolDropsInfoEntriesRatesAndKeywords() {
        val nodes = listOf(
            node("a", "🇯🇵 Tokyo 01"),
            node("b", "剩余流量：100 GB"),
            node("c", "🇯🇵 Tokyo x3"),
            node("d", "🇯🇵 Tokyo Game"),
            node("e", "🇭🇰 HK IEPL", favorite = true),
            node("f", "🇯🇵 Osaka", group = "other"),
        )
        val settings = AutoSelectSettings(skipInfoNodes = true, skipHighRate = true, excludeKeywords = "game")
        assertEquals(listOf("a", "e", "f"), AutoSelectEngine.pool(nodes, settings, all).map { it.id })
        assertEquals(listOf("e"), AutoSelectEngine.pool(nodes, settings.copy(favoritesOnly = true), all).map { it.id })
        assertEquals(listOf("e"), AutoSelectEngine.pool(nodes, settings.copy(includeKeywords = "IEPL 专线"), all).map { it.id })
        assertEquals(listOf("f"), AutoSelectEngine.pool(nodes, settings.copy(groupIds = listOf("other")), all).map { it.id })
        assertEquals(3.0, AutoSelectEngine.rateOf("Tokyo x3")!!, 0.0)
        assertEquals(1.5, AutoSelectEngine.rateOf("倍率:1.5 新加坡")!!, 0.0)
        assertEquals(2.0, AutoSelectEngine.rateOf("美国 2倍")!!, 0.0)
        assertNull(AutoSelectEngine.rateOf("Hysteria2 Tokyo"))
    }

    @Test
    fun exclusionsSayWhyNodesAreLeftOut() {
        val nodes = listOf(
            node("a", "🇯🇵 Tokyo 01", favorite = true),
            node("b", "🇭🇰 HK 01"),
            node("c", "剩余流量：100 GB"),
            node("d", "🇺🇸 US Game"),
        )
        val settings = AutoSelectSettings(favoritesOnly = true, excludeKeywords = "game")
        assertEquals(
            mapOf(AutoSelectEngine.Exclusion.Favorite to 3),
            AutoSelectEngine.exclusions(nodes, settings, all),
        )
        assertEquals(
            mapOf(AutoSelectEngine.Exclusion.Exclude to 1, AutoSelectEngine.Exclusion.Info to 1),
            AutoSelectEngine.exclusions(nodes, settings.copy(favoritesOnly = false), all),
        )
        assertTrue(NodeRegions.all.any { it.code == "HK" })
    }

    @Test
    fun preferredCountriesAreTriedInOrder() {
        val nodes = listOf(node("jp1", "🇯🇵 A"), node("jp2", "🇯🇵 B"), node("hk", "🇭🇰 C"), node("us", "🇺🇸 D"))
        val settings = AutoSelectSettings(regionMode = AutoRegionMode.Preferred, regions = listOf("JP", "HK"))
        val pool = AutoSelectEngine.pool(nodes, settings, all)
        val fine = AutoSelectEngine.Measurements(mapOf("jp1" to 300, "jp2" to 200, "hk" to 50, "us" to 10))
        assertEquals(listOf("jp2", "jp1"), AutoSelectEngine.rank(pool, settings, fine, NOW).map { it.node.id })
        // Japan all down: Hong Kong, never the US.
        val jpDown = AutoSelectEngine.Measurements(mapOf("jp1" to null, "jp2" to null, "hk" to 50, "us" to 10))
        assertEquals(listOf("hk"), AutoSelectEngine.rank(pool, settings, jpDown, NOW).map { it.node.id })
        val allDown = AutoSelectEngine.Measurements(mapOf("jp1" to null, "jp2" to null, "hk" to null, "us" to 10))
        assertTrue(AutoSelectEngine.rank(pool, settings, allDown, NOW).isEmpty())
        assertEquals(listOf("us"), AutoSelectEngine.rank(pool, settings.copy(leaveRegionWhenAllDown = true), allDown, NOW).map { it.node.id })
    }

    @Test
    fun keepCurrentCountryStaysInIt() {
        val nodes = listOf(node("jp1", "🇯🇵 A"), node("jp2", "🇯🇵 B"), node("us", "🇺🇸 D"))
        val settings = AutoSelectSettings(regionMode = AutoRegionMode.KeepCurrent, lockedRegion = "JP")
        val pool = AutoSelectEngine.pool(nodes, settings, all)
        val m = AutoSelectEngine.Measurements(mapOf("jp1" to null, "jp2" to 400, "us" to 20))
        val decision = AutoSelectEngine.decide(nodes[0], pool, AutoSelectEngine.rank(pool, settings, m, NOW), settings, m, initial = false, nowMs = NOW, lastSwitchAtMs = 0)
        assertEquals("jp2", (decision as AutoSelectEngine.Decision.Switch).target.id)
        assertTrue(decision.failover)
    }

    @Test
    fun switchPoliciesAndThresholds() {
        val cur = node("cur", "🇯🇵 A")
        val fast = node("fast", "🇯🇵 B")
        val pool = listOf(cur, fast)
        fun decide(settings: AutoSelectSettings, curMs: Int?, fastMs: Int, initial: Boolean = false, lastSwitch: Long = 0): AutoSelectEngine.Decision {
            val m = AutoSelectEngine.Measurements(mapOf("cur" to curMs, "fast" to fastMs))
            return AutoSelectEngine.decide(cur, pool, AutoSelectEngine.rank(pool, settings, m, NOW), settings, m, initial, NOW, lastSwitch)
        }
        val better = AutoSelectSettings(policy = AutoSwitchPolicy.WhenBetter, latencyToleranceMs = 100)
        assertTrue(decide(better, 300, 150) is AutoSelectEngine.Decision.Switch)
        // Within the threshold: stay.
        assertTrue(decide(better, 200, 150) is AutoSelectEngine.Decision.Stay)
        // Too soon after the last switch.
        assertTrue(decide(better, 300, 150, lastSwitch = NOW - 60_000L) is AutoSelectEngine.Decision.Stay)
        // Only on failure: a faster node is no reason, a failed check is.
        val onFailure = AutoSelectSettings(policy = AutoSwitchPolicy.OnFailure)
        assertTrue(decide(onFailure, 900, 50) is AutoSelectEngine.Decision.Stay)
        assertTrue(decide(onFailure, null, 50) is AutoSelectEngine.Decision.Switch)
        // Once per connection: the first look may improve, later ones may not.
        val onConnect = AutoSelectSettings(policy = AutoSwitchPolicy.OnConnect)
        assertTrue(decide(onConnect, 300, 50, initial = true) is AutoSelectEngine.Decision.Switch)
        assertTrue(decide(onConnect, 300, 50, initial = false) is AutoSelectEngine.Decision.Stay)
    }

    @Test
    fun downloadCriterionComparesSpeeds() {
        val cur = node("cur", "🇯🇵 A", bps = 2_000_000)
        val faster = node("faster", "🇯🇵 B", bps = 5_000_000)
        val slight = node("slight", "🇯🇵 C", bps = 2_200_000)
        val untested = node("untested", "🇯🇵 D")
        val settings = AutoSelectSettings(criterion = AutoSelectCriterion.Download, speedTolerancePercent = 30)
        val m = AutoSelectEngine.Measurements(mapOf("cur" to 300, "faster" to 400, "slight" to 100, "untested" to 10))
        val ranked = AutoSelectEngine.rank(listOf(cur, faster, slight, untested), settings, m, NOW)
        // Tested nodes first by speed; the untested one after, despite its latency.
        assertEquals(listOf("faster", "slight", "cur", "untested"), ranked.map { it.node.id })
        val decision = AutoSelectEngine.decide(cur, listOf(cur, faster, slight, untested), ranked, settings, m, false, NOW, 0)
        assertEquals("faster", (decision as AutoSelectEngine.Decision.Switch).target.id)
        // Only slightly faster: below the 30% threshold.
        val close = AutoSelectEngine.rank(listOf(cur, slight), settings, m, NOW)
        assertTrue(AutoSelectEngine.decide(cur, listOf(cur, slight), close, settings, m, false, NOW, 0) is AutoSelectEngine.Decision.Stay)
    }

    @Test
    fun outOfRangeNodeIsLeft() {
        val cur = node("cur", "🇺🇸 A", latency = 50)
        val jp = node("jp", "🇯🇵 B")
        val settings = AutoSelectSettings(policy = AutoSwitchPolicy.OnFailure, regionMode = AutoRegionMode.Preferred, regions = listOf("JP"))
        val pool = AutoSelectEngine.pool(listOf(cur, jp), settings, all)
        val m = AutoSelectEngine.Measurements(mapOf("cur" to 50, "jp" to 200))
        val decision = AutoSelectEngine.decide(cur, pool, AutoSelectEngine.rank(pool, settings, m, NOW), settings, m, false, NOW, 0)
        assertEquals("jp", (decision as AutoSelectEngine.Decision.Switch).target.id)
    }

    @Test
    fun beforeConnectUsesSavedResultsOnly() {
        val cur = node("cur", "🇯🇵 A", latency = 500).copy(latencyTestedAtMs = NOW)
        val fast = node("fast", "🇯🇵 B", latency = 60).copy(latencyTestedAtMs = NOW)
        val stale = node("stale", "🇯🇵 C", latency = 5).copy(latencyTestedAtMs = NOW - 3_600_000L)
        val settings = AutoSelectSettings(enabled = true)
        assertEquals("fast", AutoSelectEngine.pickBeforeConnect(cur, listOf(cur, fast, stale), settings, all, NOW, freshMs = 600_000L)?.id)
        // Nothing fresh: keep the selected node.
        assertNull(AutoSelectEngine.pickBeforeConnect(cur, listOf(cur.copy(latencyTestedAtMs = 0), stale), settings, all, NOW, freshMs = 600_000L))
    }

    @Test
    fun settingsSurviveJsonAndFixBadValues() {
        val settings = AutoSelectSettings(
            enabled = true, groupIds = listOf("a"), regionMode = AutoRegionMode.Preferred, regions = listOf("jp", "HK"),
            criterion = AutoSelectCriterion.Balanced, policy = AutoSwitchPolicy.OnConnect, checkIntervalMinutes = 30,
        ).normalized()
        assertEquals(settings, AutoSelectSettings.fromJson(JSONObject(settings.toJson().toString())))
        assertEquals(listOf("JP", "HK"), settings.regions)
        val bad = AutoSelectSettings.fromJson(JSONObject().put("checkIntervalMinutes", 7).put("criterion", "Nope"))
        assertEquals(10, bad.checkIntervalMinutes)
        assertEquals(AutoSelectCriterion.Latency, bad.criterion)
        assertFalse(bad.enabled)
    }

    @Test
    fun speedTestServersBuildUrls() {
        assertEquals("https://speed.cloudflare.com/__down?bytes=1024", SpeedTestServers.url(SpeedTestServers.CLOUDFLARE, 1024))
        assertEquals("https://example.com/big.bin", SpeedTestServers.url(" https://example.com/big.bin ", 1))
        assertNull(SpeedTestServers.url("ftp://example.com/x", 1))
    }

    private companion object {
        const val NOW = 1_800_000_000_000L
    }
}
