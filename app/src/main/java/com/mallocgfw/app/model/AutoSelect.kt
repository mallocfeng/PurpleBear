package com.mallocgfw.app.model

import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/** What "best" means for automatic node selection. */
enum class AutoSelectCriterion {
    /** Lowest latency. */
    Latency,
    /** Fastest download (download tests use data). */
    Download,
    /** Download speed weighed against latency. */
    Balanced,
}

/** When automatic selection moves to another node. */
enum class AutoSwitchPolicy {
    /** Only when the current node stops working: the exit IP changes least. */
    OnFailure,
    /** Also when another node is clearly better (by the tolerance below). */
    WhenBetter,
    /** Pick the best node when connecting; afterwards only when it fails. */
    OnConnect,
}

/** Which countries automatic selection may use. */
enum class AutoRegionMode {
    Any,
    /** [AutoSelectSettings.regions], in order: the first with a working node wins. */
    Preferred,
    /** The country of the node in use when this was chosen ([AutoSelectSettings.lockedRegion]). */
    KeepCurrent,
}

data class AutoSelectSettings(
    val enabled: Boolean = false,
    /** Groups to choose from; empty means all. */
    val groupIds: List<String> = emptyList(),
    val regionMode: AutoRegionMode = AutoRegionMode.Any,
    /** Region codes (NodeRegions) in order of preference, for [AutoRegionMode.Preferred]. */
    val regions: List<String> = emptyList(),
    /** For [AutoRegionMode.KeepCurrent]: the country locked onto. */
    val lockedRegion: String = "",
    /** When no node in the chosen countries works, use one elsewhere rather than stay. */
    val leaveRegionWhenAllDown: Boolean = false,
    val favoritesOnly: Boolean = false,
    /** Keywords a node's name must contain one of (blank: any). */
    val includeKeywords: String = "",
    /** Keywords that rule a node out. */
    val excludeKeywords: String = "",
    /** Skip "nodes" that only carry the provider's notices (traffic left, expiry, website). */
    val skipInfoNodes: Boolean = true,
    /** Skip nodes whose name says they count traffic at more than 1×. */
    val skipHighRate: Boolean = false,
    val criterion: AutoSelectCriterion = AutoSelectCriterion.Latency,
    val policy: AutoSwitchPolicy = AutoSwitchPolicy.WhenBetter,
    /** WhenBetter + latency: switch only to a node at least this much faster. */
    val latencyToleranceMs: Int = 100,
    /** WhenBetter + download / balanced: switch only to a node at least this much better (%). */
    val speedTolerancePercent: Int = 30,
    val checkIntervalMinutes: Int = 10,
    /** WhenBetter: at least this long between two switches (0: no limit). Failures always switch. */
    val minSwitchIntervalMinutes: Int = 10,
    /** Download / balanced: re-run download tests after this many hours. */
    val speedRetestHours: Int = 6,
    /** Download / balanced: download-test only this many of the lowest-latency candidates. */
    val speedCandidates: Int = 5,
    /** Run download tests only on Wi-Fi or other unmetered networks. */
    val speedOnUnmeteredOnly: Boolean = true,
    val notifyOnSwitch: Boolean = true,
) {
    fun normalized(): AutoSelectSettings = copy(
        groupIds = groupIds.filter(String::isNotBlank).distinct(),
        regions = regions.map { it.uppercase(Locale.ROOT) }.filter(String::isNotBlank).distinct(),
        latencyToleranceMs = latencyToleranceMs.takeIf { it in LatencyToleranceOptions } ?: 100,
        speedTolerancePercent = speedTolerancePercent.takeIf { it in SpeedToleranceOptions } ?: 30,
        checkIntervalMinutes = checkIntervalMinutes.takeIf { it in CheckIntervalOptions } ?: 10,
        minSwitchIntervalMinutes = minSwitchIntervalMinutes.takeIf { it in MinSwitchIntervalOptions } ?: 10,
        speedRetestHours = speedRetestHours.takeIf { it in SpeedRetestOptions } ?: 6,
        speedCandidates = speedCandidates.takeIf { it in SpeedCandidateOptions } ?: 5,
    )

    val usesDownload: Boolean get() = criterion != AutoSelectCriterion.Latency

    fun toJson(): JSONObject = JSONObject()
        .put("enabled", enabled)
        .put("groupIds", JSONArray(groupIds))
        .put("regionMode", regionMode.name)
        .put("regions", JSONArray(regions))
        .put("lockedRegion", lockedRegion)
        .put("leaveRegionWhenAllDown", leaveRegionWhenAllDown)
        .put("favoritesOnly", favoritesOnly)
        .put("includeKeywords", includeKeywords)
        .put("excludeKeywords", excludeKeywords)
        .put("skipInfoNodes", skipInfoNodes)
        .put("skipHighRate", skipHighRate)
        .put("criterion", criterion.name)
        .put("policy", policy.name)
        .put("latencyToleranceMs", latencyToleranceMs)
        .put("speedTolerancePercent", speedTolerancePercent)
        .put("checkIntervalMinutes", checkIntervalMinutes)
        .put("minSwitchIntervalMinutes", minSwitchIntervalMinutes)
        .put("speedRetestHours", speedRetestHours)
        .put("speedCandidates", speedCandidates)
        .put("speedOnUnmeteredOnly", speedOnUnmeteredOnly)
        .put("notifyOnSwitch", notifyOnSwitch)

    companion object {
        val LatencyToleranceOptions = listOf(30, 50, 100, 200, 300)
        val SpeedToleranceOptions = listOf(10, 20, 30, 50, 100)
        val CheckIntervalOptions = listOf(3, 5, 10, 15, 30, 60)
        val MinSwitchIntervalOptions = listOf(0, 5, 10, 30, 60)
        val SpeedRetestOptions = listOf(1, 3, 6, 12, 24)
        val SpeedCandidateOptions = listOf(3, 5, 10)

        fun fromJson(json: JSONObject?): AutoSelectSettings {
            val defaults = AutoSelectSettings()
            if (json == null) return defaults
            fun strings(key: String) = json.optJSONArray(key)?.let { list -> List(list.length()) { list.optString(it) } }.orEmpty()
            fun <T : Enum<T>> enumOf(value: String, all: Array<T>, fallback: T) = all.firstOrNull { it.name == value } ?: fallback
            return AutoSelectSettings(
                enabled = json.optBoolean("enabled", defaults.enabled),
                groupIds = strings("groupIds"),
                regionMode = enumOf(json.optString("regionMode"), AutoRegionMode.values(), defaults.regionMode),
                regions = strings("regions"),
                lockedRegion = json.optString("lockedRegion", ""),
                leaveRegionWhenAllDown = json.optBoolean("leaveRegionWhenAllDown", defaults.leaveRegionWhenAllDown),
                favoritesOnly = json.optBoolean("favoritesOnly", defaults.favoritesOnly),
                includeKeywords = json.optString("includeKeywords", ""),
                excludeKeywords = json.optString("excludeKeywords", ""),
                skipInfoNodes = json.optBoolean("skipInfoNodes", defaults.skipInfoNodes),
                skipHighRate = json.optBoolean("skipHighRate", defaults.skipHighRate),
                criterion = enumOf(json.optString("criterion"), AutoSelectCriterion.values(), defaults.criterion),
                policy = enumOf(json.optString("policy"), AutoSwitchPolicy.values(), defaults.policy),
                latencyToleranceMs = json.optInt("latencyToleranceMs", defaults.latencyToleranceMs),
                speedTolerancePercent = json.optInt("speedTolerancePercent", defaults.speedTolerancePercent),
                checkIntervalMinutes = json.optInt("checkIntervalMinutes", defaults.checkIntervalMinutes),
                minSwitchIntervalMinutes = json.optInt("minSwitchIntervalMinutes", defaults.minSwitchIntervalMinutes),
                speedRetestHours = json.optInt("speedRetestHours", defaults.speedRetestHours),
                speedCandidates = json.optInt("speedCandidates", defaults.speedCandidates),
                speedOnUnmeteredOnly = json.optBoolean("speedOnUnmeteredOnly", defaults.speedOnUnmeteredOnly),
                notifyOnSwitch = json.optBoolean("notifyOnSwitch", defaults.notifyOnSwitch),
            ).normalized()
        }
    }
}

/**
 * Automatic node selection, without any I/O: which nodes may be chosen, how
 * they rank, and whether to leave the current one. The VPN service measures
 * (AutoSelectRunner) and switches; this decides.
 */
object AutoSelectEngine {
    /** Names that carry the provider's notices rather than a server. */
    private val infoWords = listOf(
        "剩余", "流量", "到期", "过期", "有效期", "官网", "网址", "套餐", "重置", "续费", "更新订阅", "订阅链接", "客服", "频道", "群组", "公告", "通知",
        "expire", "traffic", "remaining", "website", "renew", "telegram", "官方群", "qq群", "tg群",
    )
    private val infoAddresses = setOf("127.0.0.1", "0.0.0.0", "localhost", "::1", "1.1.1.1", "8.8.8.8")
    private val rateRegexes = listOf(
        Regex("""倍率\s*[:：]?\s*(\d+(?:\.\d+)?)"""),
        Regex("""(?i)(?<![a-z])[x×✕*]\s*(\d+(?:\.\d+)?)(?![\d.])"""),
        Regex("""(?i)(?<![\d.])(\d+(?:\.\d+)?)\s*(?:x|×|倍)(?![a-z])"""),
    )

    fun isInfoNode(node: ServerNode): Boolean {
        val name = node.name.lowercase(Locale.ROOT)
        if (infoWords.any { it in name }) return true
        val address = node.address.trim().trim('[', ']').lowercase(Locale.ROOT)
        return address in infoAddresses || node.port.trim() in setOf("0", "1")
    }

    /** The traffic multiplier a name states ("x2", "2倍", "倍率:1.5"), or null. */
    fun rateOf(name: String): Double? = rateRegexes.firstNotNullOfOrNull { regex ->
        regex.find(name)?.groupValues?.get(1)?.toDoubleOrNull()?.takeIf { it in 0.01..100.0 }
    }

    fun keywords(text: String): List<String> =
        text.split(Regex("[\\s,，;；|、]+")).map { it.trim().lowercase(Locale.ROOT) }.filter(String::isNotEmpty)

    /** Why a node is left out of the pool (the first rule it fails). */
    enum class Exclusion { Unusable, Group, Favorite, Include, Exclude, Info, HighRate }

    fun exclusion(node: ServerNode, settings: AutoSelectSettings, usable: (ServerNode) -> Boolean): Exclusion? =
        exclusion(node, settings, usable, keywords(settings.includeKeywords), keywords(settings.excludeKeywords))

    private fun exclusion(
        node: ServerNode,
        settings: AutoSelectSettings,
        usable: (ServerNode) -> Boolean,
        include: List<String>,
        exclude: List<String>,
    ): Exclusion? {
        val name = node.name.lowercase(Locale.ROOT)
        return when {
            settings.groupIds.isNotEmpty() && node.groupId !in settings.groupIds -> Exclusion.Group
            settings.favoritesOnly && !node.favorite -> Exclusion.Favorite
            include.isNotEmpty() && include.none { it in name } -> Exclusion.Include
            exclude.any { it in name } -> Exclusion.Exclude
            settings.skipInfoNodes && isInfoNode(node) -> Exclusion.Info
            settings.skipHighRate && (rateOf(node.name) ?: 1.0) > 1.0 -> Exclusion.HighRate
            node.hiddenUnsupported || !usable(node) -> Exclusion.Unusable
            else -> null
        }
    }

    /**
     * Nodes automatic selection may choose from, before looking at countries.
     * [usable] says whether a node can run and be checked at all.
     */
    fun pool(servers: List<ServerNode>, settings: AutoSelectSettings, usable: (ServerNode) -> Boolean): List<ServerNode> {
        val include = keywords(settings.includeKeywords)
        val exclude = keywords(settings.excludeKeywords)
        return servers.filter { exclusion(it, settings, usable, include, exclude) == null }
    }

    /** How many nodes each rule leaves out, for the screen. */
    fun exclusions(servers: List<ServerNode>, settings: AutoSelectSettings, usable: (ServerNode) -> Boolean): Map<Exclusion, Int> {
        val include = keywords(settings.includeKeywords)
        val exclude = keywords(settings.excludeKeywords)
        return servers.mapNotNull { exclusion(it, settings, usable, include, exclude) }.groupingBy { it }.eachCount()
    }

    /** The countries to try in order; empty means any. */
    fun regionOrder(settings: AutoSelectSettings): List<String> = when (settings.regionMode) {
        AutoRegionMode.Any -> emptyList()
        AutoRegionMode.Preferred -> settings.regions
        AutoRegionMode.KeepCurrent -> listOfNotNull(settings.lockedRegion.takeIf { it.isNotBlank() })
    }

    fun regionOf(node: ServerNode): String? = NodeRegions.detect(node)?.code

    /** What a round of checks found: a latency per node (null: it failed). Download results live on the nodes. */
    class Measurements(val latencyMs: Map<String, Int?>) {
        fun works(node: ServerNode) = latencyMs[node.id] != null
    }

    data class Ranked(val node: ServerNode, val latencyMs: Int, val downloadBps: Long?, val score: Double)

    /**
     * Working nodes of [pool], best first, from the first allowed country that
     * has one. [speedFreshMs]: download results older than this don't count.
     */
    fun rank(
        pool: List<ServerNode>,
        settings: AutoSelectSettings,
        measurements: Measurements,
        nowMs: Long,
        speedFreshMs: Long = settings.speedRetestHours * 2 * HOUR_MS,
    ): List<Ranked> {
        val working = pool.mapNotNull { node ->
            val latency = measurements.latencyMs[node.id] ?: return@mapNotNull null
            val speed = node.downloadBps.takeIf { it > 0 && nowMs - node.downloadTestedAtMs <= speedFreshMs }
            Ranked(node, latency, speed, score(settings.criterion, latency, speed))
        }
        val order = regionOrder(settings)
        val inRegion = if (order.isEmpty()) {
            working
        } else {
            order.firstNotNullOfOrNull { code -> working.filter { regionOf(it.node) == code }.takeIf { it.isNotEmpty() } }
                ?: if (settings.leaveRegionWhenAllDown) working else emptyList()
        }
        return inRegion.sortedWith(compareByDescending<Ranked> { it.score }.thenBy { it.latencyMs }.thenBy { it.node.name })
    }

    /**
     * Higher is better. Download and balanced rank every node that has a
     * download result above the ones without (those follow by latency).
     */
    fun score(criterion: AutoSelectCriterion, latencyMs: Int, downloadBps: Long?): Double {
        val latencyScore = 1_000.0 / (latencyMs.coerceAtLeast(1) + 50.0)
        return when (criterion) {
            AutoSelectCriterion.Latency -> latencyScore
            AutoSelectCriterion.Download -> downloadBps?.let { 1_000.0 + it / 1e6 } ?: latencyScore
            AutoSelectCriterion.Balanced -> downloadBps?.let { 1_000.0 + (it / 1e6) / (1.0 + latencyMs / 250.0) } ?: latencyScore
        }
    }

    sealed class Decision {
        data class Stay(val reason: String) : Decision()
        data class Switch(val target: ServerNode, val reason: String, val failover: Boolean) : Decision()
    }

    /**
     * Whether to leave [current]. [initial]: the first look of a connection
     * (OnConnect may still switch then). [lastSwitchAtMs]: when automatic
     * selection last switched (0: never).
     */
    fun decide(
        current: ServerNode?,
        pool: List<ServerNode>,
        ranked: List<Ranked>,
        settings: AutoSelectSettings,
        measurements: Measurements,
        initial: Boolean,
        nowMs: Long,
        lastSwitchAtMs: Long,
    ): Decision {
        val best = ranked.firstOrNull()
            ?: return Decision.Stay(tr("没有可用的候选节点", "No candidate node works", "Нет рабочих узлов-кандидатов"))
        if (current == null) return Decision.Switch(best.node, tr("还没有选中节点", "No node selected yet", "Узел ещё не выбран"), failover = false)
        val currentRanked = ranked.firstOrNull { it.node.id == current.id }
        val currentInPool = pool.any { it.id == current.id }
        val currentFailed = current.id in measurements.latencyMs && measurements.latencyMs[current.id] == null
        if (best.node.id == current.id) return Decision.Stay(tr("当前节点已是最佳", "The current node is already the best", "Текущий узел уже лучший"))
        if (currentFailed) {
            return Decision.Switch(best.node, tr("当前节点检测失败", "The current node failed its check", "Текущий узел не прошёл проверку"), failover = true)
        }
        if (!currentInPool || currentRanked == null && current.id in measurements.latencyMs) {
            // Outside the chosen groups / countries / keywords, or in a country
            // the order skips now that a preferred one works again.
            return Decision.Switch(best.node, tr("当前节点不在自动选择范围内", "The current node is outside the auto-select range", "Текущий узел вне диапазона автовыбора"), failover = false)
        }
        val mayImprove = settings.policy == AutoSwitchPolicy.WhenBetter || (initial && settings.policy == AutoSwitchPolicy.OnConnect)
        if (!mayImprove) return Decision.Stay(tr("当前节点正常，只在失效时切换", "The current node works; switching only when it fails", "Текущий узел работает; переключение только при сбое"))
        currentRanked ?: return Decision.Stay(tr("当前节点还没有检测结果", "The current node has no result yet", "У текущего узла ещё нет результата"))
        if (!initial && settings.minSwitchIntervalMinutes > 0 && lastSwitchAtMs > 0 &&
            nowMs - lastSwitchAtMs < settings.minSwitchIntervalMinutes * MINUTE_MS
        ) {
            return Decision.Stay(tr("距离上次切换太近", "Too soon after the last switch", "Слишком мало времени с прошлого переключения"))
        }
        val better = when (settings.criterion) {
            AutoSelectCriterion.Latency -> best.latencyMs + settings.latencyToleranceMs <= currentRanked.latencyMs
            AutoSelectCriterion.Download, AutoSelectCriterion.Balanced -> {
                val bestSpeed = best.downloadBps
                val currentSpeed = currentRanked.downloadBps
                when {
                    bestSpeed != null && currentSpeed != null -> best.score - 1_000.0 >= (currentRanked.score - 1_000.0) * (1 + settings.speedTolerancePercent / 100.0)
                    // No download results to compare: fall back to latency.
                    bestSpeed == null && currentSpeed == null -> best.latencyMs + settings.latencyToleranceMs <= currentRanked.latencyMs
                    else -> bestSpeed != null
                }
            }
        }
        if (!better) return Decision.Stay(tr("没有明显更好的节点", "No clearly better node", "Нет заметно лучшего узла"))
        val reason = when (settings.criterion) {
            AutoSelectCriterion.Latency -> tr(
                "找到延迟更低的节点（${currentRanked.latencyMs} → ${best.latencyMs} ms）",
                "Found a node with lower latency (${currentRanked.latencyMs} → ${best.latencyMs} ms)",
                "Найден узел с меньшей задержкой (${currentRanked.latencyMs} → ${best.latencyMs} мс)",
            )
            else -> tr("找到下载更快的节点", "Found a faster node", "Найден более быстрый узел")
        }
        return Decision.Switch(best.node, reason, failover = false)
    }

    /**
     * Before connecting, from the results already saved on the nodes (no
     * checks): the node to connect to instead of [selected], or null to keep it.
     * [freshMs]: older latency results don't count.
     */
    fun pickBeforeConnect(
        selected: ServerNode?,
        servers: List<ServerNode>,
        settings: AutoSelectSettings,
        usable: (ServerNode) -> Boolean,
        nowMs: Long,
        freshMs: Long,
    ): ServerNode? {
        val pool = pool(servers, settings, usable)
        if (pool.isEmpty()) return null
        val cached = Measurements(
            pool.filter { it.latencyMs > 0 && it.stable && nowMs - it.latencyTestedAtMs <= freshMs }
                .associate { it.id to it.latencyMs },
        )
        val ranked = rank(pool, settings, cached, nowMs)
        val selectedInPool = selected != null && pool.any { it.id == selected.id }
        if (ranked.isEmpty()) {
            // Nothing measured lately: stay on the selected node if it may be
            // chosen at all, else the first allowed one; the first check soon
            // after connecting puts it right.
            if (selectedInPool) return null
            val order = regionOrder(settings)
            return order.firstNotNullOfOrNull { code -> pool.firstOrNull { regionOf(it) == code } } ?: pool.first()
        }
        val decision = decide(selected, pool, ranked, settings, cached, initial = true, nowMs = nowMs, lastSwitchAtMs = 0L)
        return (decision as? Decision.Switch)?.target
    }

    const val MINUTE_MS = 60_000L
    const val HOUR_MS = 60 * MINUTE_MS
}
