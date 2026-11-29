package com.mallocgfw.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mallocgfw.app.model.AppSettings
import com.mallocgfw.app.model.AutoRegionMode
import com.mallocgfw.app.model.AutoSelectCriterion
import com.mallocgfw.app.model.AutoSelectEngine
import com.mallocgfw.app.model.AutoSelectSettings
import com.mallocgfw.app.model.AutoSwitchPolicy
import com.mallocgfw.app.model.ConnectionStatus
import com.mallocgfw.app.model.ManualNodeFactory
import com.mallocgfw.app.model.NodeRegions
import com.mallocgfw.app.model.ServerGroup
import com.mallocgfw.app.model.ServerNode
import com.mallocgfw.app.ui.theme.Primary
import com.mallocgfw.app.ui.theme.SurfaceLow
import com.mallocgfw.app.ui.theme.TextPrimary
import com.mallocgfw.app.ui.theme.TextSecondary
import com.mallocgfw.app.xray.AutoSelectRunner
import com.mallocgfw.app.xray.NodeSpeedTester
import kotlinx.coroutines.delay

// ---- labels shared by the screen, the Nodes card and the dialogs ----

@Composable
internal fun criterionLabel(criterion: AutoSelectCriterion): String = when (criterion) {
    AutoSelectCriterion.Latency -> uiText("延迟最低", "Lowest latency", "Мин. задержка")
    AutoSelectCriterion.Download -> uiText("下载最快", "Fastest download", "Быстрая загрузка")
    AutoSelectCriterion.Balanced -> uiText("速度和延迟兼顾", "Speed and latency", "Скорость и задержка")
}

@Composable
internal fun policyLabel(policy: AutoSwitchPolicy): String = when (policy) {
    AutoSwitchPolicy.OnFailure -> uiText("失效时才换", "Only when it fails", "Только при сбое")
    AutoSwitchPolicy.WhenBetter -> uiText("有更好的就换", "When a better one appears", "Когда есть лучше")
    AutoSwitchPolicy.OnConnect -> uiText("连接时选一次", "Pick once per connection", "Один раз при подключении")
}

@Composable
internal fun regionSummary(settings: AutoSelectSettings): String = when (settings.regionMode) {
    AutoRegionMode.Any -> uiText("不限地区", "Any country", "Любая страна")
    AutoRegionMode.Preferred -> settings.regions.mapNotNull { NodeRegions.region(it) }
        .joinToString(" → ") { "${it.flag} ${it.displayName()}" }
        .ifBlank { uiText("未选择地区", "No country chosen", "Страна не выбрана") }
    AutoRegionMode.KeepCurrent -> settings.lockedRegion.takeIf { it.isNotBlank() }?.let(NodeRegions::region)
        ?.let { uiText("保持在 ${it.flag} ${it.displayName()}", "Stay in ${it.flag} ${it.displayName()}", "Оставаться: ${it.flag} ${it.displayName()}") }
        ?: uiText("保持当前节点的地区", "Stay in the current node's country", "Страна текущего узла")
}

/** "On · Japan · lowest latency", for the Nodes card. */
@Composable
internal fun autoSelectSummary(settings: AutoSelectSettings): String = if (!settings.enabled) {
    uiText("按延迟或下载速度自动挑选节点，可限定地区", "Picks a node by latency or download speed, optionally within one country", "Выбирает узел по задержке или скорости, можно в одной стране")
} else {
    listOf(regionSummary(settings), criterionLabel(settings.criterion), policyLabel(settings.policy)).joinToString(" · ")
}

@Composable
private fun agoText(atMs: Long, nowMs: Long): String {
    if (atMs <= 0L) return uiText("还没有检测", "Not checked yet", "Ещё не проверялось")
    val minutes = ((nowMs - atMs) / 60_000L).coerceAtLeast(0L)
    return when {
        minutes < 1 -> uiText("刚刚", "Just now", "Только что")
        minutes < 60 -> uiText("$minutes 分钟前", "$minutes min ago", "$minutes мин назад")
        else -> uiText("${minutes / 60} 小时前", "${minutes / 60} h ago", "${minutes / 60} ч назад")
    }
}

/**
 * The Nodes page entry, drawn like the Rules page rows (Per-app proxy…):
 * the state as text and an arrow, since the switch lives on its own page.
 */
@Composable
internal fun AutoSelectCard(
    settings: AutoSelectSettings,
    onOpen: () -> Unit,
) {
    GroupedCard {
        ListRow(
            title = uiText("自动选择节点", "Auto-select node", "Автовыбор узла"),
            value = if (settings.enabled) uiText("已启用", "On", "Вкл.") else uiText("关闭", "Off", "Выкл."),
            valueColor = if (settings.enabled) com.mallocgfw.app.ui.theme.Success else TextSecondary,
            icon = Icons.Rounded.AutoAwesome,
            onClick = onOpen,
        )
    }
}

@Composable
internal fun AutoSelectScreen(
    padding: PaddingValues,
    appSettings: AppSettings,
    servers: List<ServerNode>,
    groups: List<ServerGroup>,
    currentNode: ServerNode?,
    connectionStatus: ConnectionStatus,
    onBack: () -> Unit,
    onChange: (AutoSelectSettings) -> Unit,
    onToggle: () -> Unit,
    onCheckNow: () -> Unit,
    onOpenSpeedTestOptions: () -> Unit,
) {
    val settings = appSettings.autoSelect
    val status by AutoSelectRunner.status.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }
    LaunchedEffect(status.lastCheckAtMs) { now = System.currentTimeMillis() }

    var dialog by remember { mutableStateOf<String?>(null) }
    val runnable: (ServerNode) -> Boolean = remember { { node: ServerNode -> ManualNodeFactory.isRunnable(node) } }
    val pool = remember(servers, settings) { AutoSelectEngine.pool(servers, settings, runnable) }
    val visibleNodes = remember(servers) { servers.filterNot { it.hiddenUnsupported } }
    /** Nodes in range per country ("": not recognised). */
    val regionCounts = remember(pool) {
        pool.groupingBy { AutoSelectEngine.regionOf(it) ?: "" }.eachCount()
    }
    /** Every country any node is in, whatever the range: the ones offered first. */
    val allRegionCounts = remember(visibleNodes) {
        visibleNodes.mapNotNull { AutoSelectEngine.regionOf(it) }.groupingBy { it }.eachCount()
    }
    val exclusions = remember(visibleNodes, settings) { AutoSelectEngine.exclusions(visibleNodes, settings, runnable) }
    val inRegion = remember(pool, settings) {
        val order = AutoSelectEngine.regionOrder(settings)
        if (order.isEmpty()) pool.size else pool.count { AutoSelectEngine.regionOf(it) in order }
    }

    fun change(update: (AutoSelectSettings) -> AutoSelectSettings) = onChange(update(settings))

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = screenPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { AppTopBar(title = uiText("自动选择节点", "Auto-select node", "Автовыбор узла"), onBack = onBack) }
        item {
            Text(
                uiText(
                    "按你定的范围和规则自动挑选节点，节点变慢或失效时自动换。只在 VPN 连接时运行；开启后手动点选节点会关闭它。",
                    "Picks a node within the range and by the rules you set, and moves on when it slows down or fails. Runs while the VPN is connected; choosing a node by hand turns it off.",
                    "Выбирает узел в заданных рамках и по вашим правилам, меняет его при замедлении или сбое. Работает при подключённом VPN; ручной выбор узла выключает автовыбор.",
                ),
                color = TextSecondary,
                fontSize = TypeScale.Body,
                lineHeight = TypeScale.BodyLine,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        item {
            GroupedCard {
                ListRow(
                    title = uiText("自动选择节点", "Auto-select node", "Автовыбор узла"),
                    subtitle = if (settings.enabled) {
                        uiText("已开启 · 候选节点 $inRegion 个", "On · $inRegion candidates", "Включено · кандидатов: $inRegion")
                    } else {
                        uiText("未开启", "Off", "Выключено")
                    },
                    icon = Icons.Rounded.AutoAwesome,
                    trailing = { TogglePill(checked = settings.enabled, onClick = onToggle) },
                )
            }
        }
        if (settings.enabled) {
            item {
                AutoSelectStatusCard(
                    status = status,
                    currentNode = currentNode,
                    connected = connectionStatus == ConnectionStatus.Connected,
                    now = now,
                    onCheckNow = onCheckNow,
                )
            }
        }

        item {
            SettingsSection(uiText("选择范围", "Range", "Диапазон")) {
                ListRow(
                    title = uiText("节点分组", "Groups", "Группы"),
                    value = if (settings.groupIds.isEmpty()) uiText("全部", "All", "Все") else uiText("${settings.groupIds.size} 个分组", "${settings.groupIds.size} groups", "Групп: ${settings.groupIds.size}"),
                    icon = Icons.Rounded.Layers,
                    onClick = { dialog = "groups" },
                )
                GroupDivider(startIndent = 58.dp)
                ListRow(
                    title = uiText("地区", "Country", "Страна"),
                    subtitle = regionSummary(settings),
                    icon = Icons.Rounded.Public,
                    onClick = { dialog = "region" },
                )
                if (settings.regionMode != AutoRegionMode.Any) {
                    GroupDivider(startIndent = 58.dp)
                    ToggleListRow(
                        title = uiText("所选地区都不可用时换到其他地区", "Use other countries when these all fail", "Другие страны, если эти недоступны"),
                        subtitle = uiText("关闭时宁可留在原节点，也不会让出口 IP 跳到别的国家。", "Off: stays on the node rather than let the exit IP jump to another country.", "Выкл.: лучше остаться на узле, чем сменить страну выхода."),
                        icon = Icons.Rounded.SwapHoriz,
                        checked = settings.leaveRegionWhenAllDown,
                        onToggle = { change { it.copy(leaveRegionWhenAllDown = !it.leaveRegionWhenAllDown) } },
                    )
                }
                GroupDivider(startIndent = 58.dp)
                ToggleListRow(
                    title = uiText("只用收藏的节点", "Favourites only", "Только избранные"),
                    icon = Icons.Rounded.Star,
                    checked = settings.favoritesOnly,
                    onToggle = { change { it.copy(favoritesOnly = !it.favoritesOnly) } },
                )
                GroupDivider(startIndent = 58.dp)
                ListRow(
                    title = uiText("名称包含", "Name contains", "Имя содержит"),
                    value = settings.includeKeywords.ifBlank { uiText("不限", "Any", "Любое") },
                    icon = Icons.Rounded.TextFields,
                    onClick = { dialog = "include" },
                )
                GroupDivider(startIndent = 58.dp)
                ListRow(
                    title = uiText("名称排除", "Name excludes", "Имя исключает"),
                    value = settings.excludeKeywords.ifBlank { uiText("无", "None", "Нет") },
                    icon = Icons.Rounded.Block,
                    onClick = { dialog = "exclude" },
                )
                GroupDivider(startIndent = 58.dp)
                ToggleListRow(
                    title = uiText("跳过信息节点", "Skip info entries", "Пропускать служебные"),
                    subtitle = uiText("“剩余流量”“到期时间”“官网”这类不是真节点的条目。", "Entries like “traffic left”, “expires”, “website” that aren't servers.", "Записи вроде «остаток трафика», «срок», «сайт» — это не серверы."),
                    icon = Icons.Rounded.FilterAlt,
                    checked = settings.skipInfoNodes,
                    onToggle = { change { it.copy(skipInfoNodes = !it.skipInfoNodes) } },
                )
                GroupDivider(startIndent = 58.dp)
                ToggleListRow(
                    title = uiText("跳过高倍率节点", "Skip high-rate nodes", "Пропускать с повышенным тарифом"),
                    subtitle = uiText("名称里写着 ×2、2倍、倍率 1.5 等，按倍率扣流量的节点。", "Names with ×2, 2x, rate 1.5…: traffic counts extra.", "Имена с ×2, 2x, 1.5…: трафик считается по повышенному тарифу."),
                    icon = Icons.Rounded.DataUsage,
                    checked = settings.skipHighRate,
                    onToggle = { change { it.copy(skipHighRate = !it.skipHighRate) } },
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                poolSummary(inRegion, visibleNodes.size, exclusions, regionCounts),
                color = TextSecondary,
                fontSize = TypeScale.Meta,
                lineHeight = TypeScale.MetaLine,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }

        item {
            SettingsSection(uiText("怎么选", "How to choose", "Как выбирать")) {
                ListRow(
                    title = uiText("优先", "Prefer", "Приоритет"),
                    value = criterionLabel(settings.criterion),
                    icon = Icons.Rounded.Speed,
                    onClick = { dialog = "criterion" },
                )
                GroupDivider(startIndent = 58.dp)
                ListRow(
                    title = uiText("何时切换", "When to switch", "Когда переключать"),
                    value = policyLabel(settings.policy),
                    icon = Icons.Rounded.SwapHoriz,
                    onClick = { dialog = "policy" },
                )
                if (settings.policy != AutoSwitchPolicy.OnFailure) {
                    GroupDivider(startIndent = 58.dp)
                    ListRow(
                        title = uiText("切换门槛", "Switch threshold", "Порог переключения"),
                        value = thresholdLabel(settings),
                        icon = Icons.Rounded.Tune,
                        onClick = { dialog = "threshold" },
                    )
                }
                if (settings.policy == AutoSwitchPolicy.WhenBetter) {
                    GroupDivider(startIndent = 58.dp)
                    ListRow(
                        title = uiText("两次切换至少间隔", "Min. time between switches", "Мин. интервал переключений"),
                        value = minutesLabel(settings.minSwitchIntervalMinutes),
                        icon = Icons.Rounded.LockClock,
                        onClick = { dialog = "minSwitch" },
                    )
                }
                GroupDivider(startIndent = 58.dp)
                ListRow(
                    title = uiText("检测间隔", "Check every", "Проверять каждые"),
                    value = minutesLabel(settings.checkIntervalMinutes),
                    icon = Icons.Rounded.Schedule,
                    onClick = { dialog = "interval" },
                )
                GroupDivider(startIndent = 58.dp)
                ToggleListRow(
                    title = uiText("切换时通知", "Notify on switch", "Уведомлять о смене"),
                    icon = Icons.Rounded.NotificationsActive,
                    checked = settings.notifyOnSwitch,
                    onToggle = { change { it.copy(notifyOnSwitch = !it.notifyOnSwitch) } },
                )
            }
        }

        if (settings.usesDownload) {
            item {
                SettingsSection(uiText("下载测速", "Download tests", "Проверка загрузки")) {
                    ListRow(
                        title = uiText("每次测几个节点", "Nodes per test", "Узлов за раз"),
                        value = uiText("延迟最低的 ${settings.speedCandidates} 个", "Lowest-latency ${settings.speedCandidates}", "${settings.speedCandidates} с мин. задержкой"),
                        icon = Icons.Rounded.Download,
                        onClick = { dialog = "speedCandidates" },
                    )
                    GroupDivider(startIndent = 58.dp)
                    ListRow(
                        title = uiText("重新测速间隔", "Retest after", "Повторять через"),
                        value = uiText("${settings.speedRetestHours} 小时", "${settings.speedRetestHours} h", "${settings.speedRetestHours} ч"),
                        icon = Icons.Rounded.Timer,
                        onClick = { dialog = "speedRetest" },
                    )
                    GroupDivider(startIndent = 58.dp)
                    ToggleListRow(
                        title = uiText("只在 Wi-Fi 下测速", "Only on Wi-Fi", "Только по Wi-Fi"),
                        subtitle = uiText("用流量时不测下载速度，按已有结果和延迟选择。", "On mobile data, no download tests: chooses by earlier results and latency.", "На мобильных данных без проверок: по прошлым результатам и задержке."),
                        icon = Icons.Rounded.Wifi,
                        checked = settings.speedOnUnmeteredOnly,
                        onToggle = { change { it.copy(speedOnUnmeteredOnly = !it.speedOnUnmeteredOnly) } },
                    )
                    GroupDivider(startIndent = 58.dp)
                    ListRow(
                        title = uiText("测速文件和服务器", "Test size and server", "Размер и сервер"),
                        value = uiText("${appSettings.speedTestSizeMb} MB", "${appSettings.speedTestSizeMb} MB", "${appSettings.speedTestSizeMb} МБ"),
                        icon = Icons.Rounded.Dns,
                        onClick = onOpenSpeedTestOptions,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    uiText(
                        "每轮最多用约 ${settings.speedCandidates * appSettings.speedTestSizeMb} MB 流量（${settings.speedCandidates} 个 × ${appSettings.speedTestSizeMb} MB），${settings.speedRetestHours} 小时内不重复测。兼容内核运行的节点不能测下载速度，只按延迟排在后面。",
                        "Each round uses up to about ${settings.speedCandidates * appSettings.speedTestSizeMb} MB (${settings.speedCandidates} × ${appSettings.speedTestSizeMb} MB), at most once in ${settings.speedRetestHours} h. Nodes run by the compatibility core can't be download-tested and rank after, by latency.",
                        "За раунд до ~${settings.speedCandidates * appSettings.speedTestSizeMb} МБ (${settings.speedCandidates} × ${appSettings.speedTestSizeMb} МБ), не чаще раза в ${settings.speedRetestHours} ч. Узлы ядра совместимости не проверяются загрузкой и идут после, по задержке.",
                    ),
                    color = TextSecondary,
                    fontSize = TypeScale.Meta,
                    lineHeight = TypeScale.MetaLine,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
        }
    }

    when (dialog) {
        "groups" -> GroupPickerDialog(groups, settings.groupIds, onDismiss = { dialog = null }) { ids ->
            dialog = null
            change { it.copy(groupIds = ids) }
        }
        "region" -> RegionDialog(settings, regionCounts, allRegionCounts, currentNode, onDismiss = { dialog = null }) { mode, regions, locked ->
            dialog = null
            change { it.copy(regionMode = mode, regions = regions, lockedRegion = locked) }
        }
        "include" -> KeywordDialog(
            title = uiText("名称包含", "Name contains", "Имя содержит"),
            hint = uiText("节点名称包含其中任一个才会被选，用空格或逗号分隔，例如：IEPL 专线。留空表示不限。", "Only nodes whose name contains one of these; separate with spaces or commas, e.g. IEPL premium. Empty: any.", "Только узлы с одним из слов в имени; через пробел или запятую, например IEPL. Пусто — любые."),
            initial = settings.includeKeywords,
            onDismiss = { dialog = null },
        ) { text ->
            dialog = null
            change { it.copy(includeKeywords = text) }
        }
        "exclude" -> KeywordDialog(
            title = uiText("名称排除", "Name excludes", "Имя исключает"),
            hint = uiText("名称包含其中任一个的节点不会被选，例如：游戏 实验 x3。", "Nodes whose name contains any of these are never chosen, e.g. game test x3.", "Узлы с любым из этих слов не выбираются, например game test x3."),
            initial = settings.excludeKeywords,
            onDismiss = { dialog = null },
        ) { text ->
            dialog = null
            change { it.copy(excludeKeywords = text) }
        }
        "criterion" -> OptionDialog(
            icon = Icons.Rounded.Speed,
            title = uiText("优先", "Prefer", "Приоритет"),
            subtitle = uiText("自动选择按什么挑节点。", "What makes a node the best.", "Что делает узел лучшим."),
            options = listOf(
                Option(AutoSelectCriterion.Latency, criterionLabel(AutoSelectCriterion.Latency), uiText("打开网页、聊天最快，几乎不额外用流量。", "Snappiest for browsing and chat; uses almost no extra data.", "Быстрее для сайтов и чатов; почти без лишнего трафика."), Icons.Rounded.Bolt),
                Option(AutoSelectCriterion.Download, criterionLabel(AutoSelectCriterion.Download), uiText("看视频、下载最快。会定时测下载速度，要用一些流量。", "Best for video and downloads. Runs download tests now and then, which use data.", "Лучше для видео и загрузок. Периодически проверяет загрузку, расходуя трафик."), Icons.Rounded.Download),
                Option(AutoSelectCriterion.Balanced, criterionLabel(AutoSelectCriterion.Balanced), uiText("速度快、延迟也不高的节点优先。同样需要测下载速度。", "Fast nodes that also answer quickly. Also runs download tests.", "Быстрые узлы с невысокой задержкой. Тоже проверяет загрузку."), Icons.Rounded.Tune),
            ),
            selected = settings.criterion,
            recommended = AutoSelectCriterion.Latency,
            onDismiss = { dialog = null },
        ) { value ->
            dialog = null
            change { it.copy(criterion = value) }
        }
        "policy" -> OptionDialog(
            icon = Icons.Rounded.SwapHoriz,
            title = uiText("何时切换", "When to switch", "Когда переключать"),
            subtitle = uiText("切换节点时，已有的连接会断开重连一次。", "Switching nodes reconnects open connections once.", "При смене узла открытые соединения переподключаются."),
            options = listOf(
                Option(AutoSwitchPolicy.OnFailure, policyLabel(AutoSwitchPolicy.OnFailure), uiText("当前节点能用就一直用，出口 IP 最稳定；检测失败才换。", "Keeps the node while it works, so the exit IP stays put; switches only when it fails.", "Держит узел, пока он работает — IP выхода не меняется; переключает только при сбое."), Icons.Rounded.Shield),
                Option(AutoSwitchPolicy.WhenBetter, policyLabel(AutoSwitchPolicy.WhenBetter), uiText("发现明显更好的节点也会换（受切换门槛和最短间隔限制）。", "Also moves to a clearly better node (within the threshold and minimum interval).", "Переходит и на заметно лучший узел (с учётом порога и интервала)."), Icons.Rounded.Speed),
                Option(AutoSwitchPolicy.OnConnect, policyLabel(AutoSwitchPolicy.OnConnect), uiText("每次连接时挑最好的，之后只在失效时换。", "Picks the best when connecting, then switches only on failure.", "Выбирает лучший при подключении, дальше — только при сбое."), Icons.Rounded.Bolt),
            ),
            selected = settings.policy,
            recommended = AutoSwitchPolicy.WhenBetter,
            onDismiss = { dialog = null },
        ) { value ->
            dialog = null
            change { it.copy(policy = value) }
        }
        "threshold" -> if (settings.criterion == AutoSelectCriterion.Latency) {
            OptionDialog(
                icon = Icons.Rounded.Tune,
                title = uiText("切换门槛", "Switch threshold", "Порог переключения"),
                subtitle = uiText("新节点的延迟至少低这么多才切换，避免来回跳。", "A node must be at least this much faster to switch to, so it doesn't flip back and forth.", "Узел должен быть быстрее хотя бы на столько, чтобы не прыгать туда-сюда."),
                options = AutoSelectSettings.LatencyToleranceOptions.map { ms ->
                    Option(ms, uiText("低 $ms ms 以上", "$ms ms or more", "На $ms мс и больше"), "", Icons.Rounded.Tune)
                },
                selected = settings.latencyToleranceMs,
                recommended = 100,
                onDismiss = { dialog = null },
            ) { value ->
                dialog = null
                change { it.copy(latencyToleranceMs = value) }
            }
        } else {
            OptionDialog(
                icon = Icons.Rounded.Tune,
                title = uiText("切换门槛", "Switch threshold", "Порог переключения"),
                subtitle = uiText("新节点至少快这么多才切换。", "A node must be at least this much faster to switch to.", "Узел должен быть быстрее хотя бы на столько."),
                options = AutoSelectSettings.SpeedToleranceOptions.map { pct ->
                    Option(pct, uiText("快 $pct% 以上", "$pct% faster or more", "На $pct% быстрее и больше"), "", Icons.Rounded.Tune)
                },
                selected = settings.speedTolerancePercent,
                recommended = 30,
                onDismiss = { dialog = null },
            ) { value ->
                dialog = null
                change { it.copy(speedTolerancePercent = value) }
            }
        }
        "minSwitch" -> OptionDialog(
            icon = Icons.Rounded.LockClock,
            title = uiText("两次切换至少间隔", "Min. time between switches", "Мин. интервал переключений"),
            subtitle = uiText("切换到更好的节点后，这段时间内不再因为“更好”而换；节点失效不受限制。", "After moving to a better node, no switch for being better within this time; failures still switch.", "После перехода на лучший узел — без смены «на лучший» это время; сбои переключают всегда."),
            options = AutoSelectSettings.MinSwitchIntervalOptions.map { minutes ->
                Option(minutes, minutesLabel(minutes), "", Icons.Rounded.LockClock)
            },
            selected = settings.minSwitchIntervalMinutes,
            recommended = 10,
            onDismiss = { dialog = null },
        ) { value ->
            dialog = null
            change { it.copy(minSwitchIntervalMinutes = value) }
        }
        "interval" -> OptionDialog(
            icon = Icons.Rounded.Schedule,
            title = uiText("检测间隔", "Check every", "Проверять каждые"),
            subtitle = uiText("多久检测一次候选节点的延迟。越短发现问题越快，也越耗电。", "How often candidates are checked. Shorter finds problems sooner and uses more battery.", "Как часто проверять кандидатов. Чаще — быстрее замечает сбои, но тратит батарею."),
            options = AutoSelectSettings.CheckIntervalOptions.map { minutes ->
                Option(minutes, minutesLabel(minutes), "", Icons.Rounded.Schedule)
            },
            selected = settings.checkIntervalMinutes,
            recommended = 10,
            onDismiss = { dialog = null },
        ) { value ->
            dialog = null
            change { it.copy(checkIntervalMinutes = value) }
        }
        "speedCandidates" -> OptionDialog(
            icon = Icons.Rounded.Download,
            title = uiText("每次测几个节点", "Nodes per test", "Узлов за раз"),
            subtitle = uiText("先按延迟排序，只给最靠前的几个测下载速度。", "Candidates are sorted by latency; only the first few get a download test.", "Кандидаты сортируются по задержке; загрузку проверяют только у первых."),
            options = AutoSelectSettings.SpeedCandidateOptions.map { count ->
                Option(count, uiText("$count 个", "$count", "$count"), uiText("每轮最多约 ${count * appSettings.speedTestSizeMb} MB", "Up to about ${count * appSettings.speedTestSizeMb} MB a round", "До ~${count * appSettings.speedTestSizeMb} МБ за раунд"), Icons.Rounded.Download)
            },
            selected = settings.speedCandidates,
            recommended = 5,
            onDismiss = { dialog = null },
        ) { value ->
            dialog = null
            change { it.copy(speedCandidates = value) }
        }
        "speedRetest" -> OptionDialog(
            icon = Icons.Rounded.Timer,
            title = uiText("重新测速间隔", "Retest after", "Повторять через"),
            subtitle = uiText("同一个节点多久之后再测一次下载速度。", "How long before a node's download test is repeated.", "Через сколько повторять проверку загрузки узла."),
            options = AutoSelectSettings.SpeedRetestOptions.map { hours ->
                Option(hours, uiText("$hours 小时", "$hours h", "$hours ч"), "", Icons.Rounded.Timer)
            },
            selected = settings.speedRetestHours,
            recommended = 6,
            onDismiss = { dialog = null },
        ) { value ->
            dialog = null
            change { it.copy(speedRetestHours = value) }
        }
    }
}

@Composable
private fun minutesLabel(minutes: Int): String = if (minutes == 0) {
    uiText("不限制", "No limit", "Без ограничения")
} else if (minutes >= 60 && minutes % 60 == 0) {
    uiText("${minutes / 60} 小时", "${minutes / 60} h", "${minutes / 60} ч")
} else {
    uiText("$minutes 分钟", "$minutes min", "$minutes мин")
}

@Composable
private fun thresholdLabel(settings: AutoSelectSettings): String = if (settings.criterion == AutoSelectCriterion.Latency) {
    uiText("延迟低 ${settings.latencyToleranceMs} ms 以上", "${settings.latencyToleranceMs} ms faster", "На ${settings.latencyToleranceMs} мс быстрее")
} else {
    uiText("快 ${settings.speedTolerancePercent}% 以上", "${settings.speedTolerancePercent}% faster", "На ${settings.speedTolerancePercent}% быстрее")
}

@Composable
private fun SettingsSection(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(title)
        GroupedCard(content = content)
    }
}

@Composable
private fun ToggleListRow(title: String, icon: ImageVector, checked: Boolean, onToggle: () -> Unit, subtitle: String? = null) {
    ListRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        onClick = onToggle,
        trailing = { TogglePill(checked = checked, onClick = onToggle) },
    )
}

@Composable
private fun AutoSelectStatusCard(
    status: AutoSelectRunner.Status,
    currentNode: ServerNode?,
    connected: Boolean,
    now: Long,
    onCheckNow: () -> Unit,
) {
    SurfaceCard {
        Eyebrow(uiText("状态", "Status", "Состояние"))
        Spacer(Modifier.height(6.dp))
        Text(
            currentNode?.name ?: uiText("还没有选中节点", "No node selected", "Узел не выбран"),
            color = TextPrimary,
            fontSize = TypeScale.ListTitle,
            lineHeight = TypeScale.ListTitleLine,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            buildString {
                append(if (connected) uiText("正在使用", "In use", "Используется") else uiText("VPN 未连接，连接后开始自动选择", "VPN off: auto-select starts once connected", "VPN выключен: автовыбор начнётся после подключения"))
                append(" · ")
                append(uiText("上次检测：", "Last check: ", "Проверка: "))
                append(agoText(status.lastCheckAtMs, now))
                if (status.lastCheckAtMs > 0) append(uiText("（${status.working}/${status.checked} 个可用）", " (${status.working}/${status.checked} working)", " (рабочих ${status.working}/${status.checked})"))
            },
            color = TextSecondary,
            fontSize = TypeScale.Meta,
            lineHeight = TypeScale.MetaLine,
            modifier = Modifier.padding(top = 2.dp),
        )
        (if (status.checking) status.progress else status.lastMessage)?.let { line ->
            Text(line, color = if (status.checking) Primary else TextSecondary, fontSize = TypeScale.Meta, lineHeight = TypeScale.MetaLine, modifier = Modifier.padding(top = 4.dp))
        }
        status.lastSwitch?.let { line ->
            Text(
                uiText("最近切换（${agoText(status.lastSwitchAtMs, now)}）：$line", "Last switch (${agoText(status.lastSwitchAtMs, now)}): $line", "Последняя смена (${agoText(status.lastSwitchAtMs, now)}): $line"),
                color = TextSecondary,
                fontSize = TypeScale.Meta,
                lineHeight = TypeScale.MetaLine,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (status.ranking.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            status.ranking.forEachIndexed { index, entry ->
                RankingRow(index + 1, entry, entry.nodeId == currentNode?.id)
            }
        }
        Spacer(Modifier.height(12.dp))
        CompactPrimaryActionButton(
            text = if (status.checking) uiText("检测中…", "Checking…", "Проверка…") else uiText("立即检测", "Check now", "Проверить сейчас"),
            enabled = !status.checking,
            onClick = onCheckNow,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun RankingRow(rank: Int, entry: AutoSelectRunner.Entry, current: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (current) Primary else SurfaceLow),
            contentAlignment = Alignment.Center,
        ) {
            Text("$rank", color = if (current) AccentContentColor else TextSecondary, fontSize = TypeScale.Tiny, lineHeight = TypeScale.TinyLine, fontWeight = FontWeight.Bold)
        }
        Text(
            entry.name,
            color = if (current) Primary else TextPrimary,
            fontSize = TypeScale.Meta,
            lineHeight = TypeScale.MetaLine,
            fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        entry.downloadBps?.let {
            Text(formatRate(it), color = TextSecondary, fontSize = TypeScale.Tiny, lineHeight = TypeScale.TinyLine)
        }
        LatencyText(latencyMs = entry.latencyMs ?: 0)
    }
}

internal data class Option<T>(val value: T, val title: String, val hint: String, val icon: ImageVector)

@Composable
internal fun <T> OptionDialog(
    icon: ImageVector,
    title: String,
    subtitle: String,
    options: List<Option<T>>,
    selected: T,
    recommended: T?,
    onDismiss: () -> Unit,
    onPick: (T) -> Unit,
) {
    var pending by remember(selected) { mutableStateOf(selected) }
    ChoiceDialogFrame(
        icon = icon,
        title = title,
        subtitle = subtitle,
        note = null,
        canSave = true,
        onDismiss = onDismiss,
        onSave = { onPick(pending) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            options.forEach { option ->
                ChoiceOptionCard(
                    icon = option.icon,
                    title = option.title,
                    subtitle = option.hint,
                    selected = pending == option.value,
                    badge = if (option.value == recommended) uiText("推荐", "Recommended", "Рекомендуется") else null,
                    onClick = { pending = option.value },
                )
            }
        }
    }
}

@Composable
private fun GroupPickerDialog(
    groups: List<ServerGroup>,
    selected: List<String>,
    onDismiss: () -> Unit,
    onPick: (List<String>) -> Unit,
) {
    var pending by remember(selected) { mutableStateOf(selected.filter { id -> groups.any { it.id == id } }) }
    ChoiceDialogFrame(
        icon = Icons.Rounded.Layers,
        title = uiText("节点分组", "Groups", "Группы"),
        subtitle = uiText("只从选中的分组里挑节点。", "Only nodes of the chosen groups are picked.", "Узлы выбираются только из этих групп."),
        note = null,
        canSave = true,
        onDismiss = onDismiss,
        onSave = { onPick(pending) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ChoiceOptionCard(
                icon = Icons.Rounded.Layers,
                title = uiText("全部分组", "All groups", "Все группы"),
                subtitle = uiText("包括以后新导入的订阅", "Including subscriptions added later", "Включая подписки, добавленные позже"),
                selected = pending.isEmpty(),
                onClick = { pending = emptyList() },
            )
            groups.forEach { group ->
                ChoiceOptionCard(
                    icon = Icons.Rounded.Layers,
                    title = uiText(group.name),
                    subtitle = "",
                    selected = group.id in pending,
                    onClick = { pending = if (group.id in pending) pending - group.id else pending + group.id },
                )
            }
        }
    }
}

@Composable
private fun RegionDialog(
    settings: AutoSelectSettings,
    regionCounts: Map<String, Int>,
    allRegionCounts: Map<String, Int>,
    currentNode: ServerNode?,
    onDismiss: () -> Unit,
    onPick: (AutoRegionMode, List<String>, String) -> Unit,
) {
    var mode by remember { mutableStateOf(settings.regionMode) }
    var regions by remember { mutableStateOf(settings.regions) }
    var showAllRegions by remember { mutableStateOf(false) }
    val currentRegion = currentNode?.let(AutoSelectEngine::regionOf)
    ChoiceDialogFrame(
        icon = Icons.Rounded.Public,
        title = uiText("地区", "Country", "Страна"),
        subtitle = uiText("限定在同一个国家或地区里自动换，出口 IP 不会在国家之间乱跳。", "Keep switching inside one country, so the exit IP doesn't hop between countries.", "Переключаться внутри одной страны, чтобы IP выхода не прыгал между странами."),
        note = null,
        canSave = mode != AutoRegionMode.Preferred || regions.isNotEmpty(),
        onDismiss = onDismiss,
        onSave = {
            val locked = when (mode) {
                AutoRegionMode.KeepCurrent -> if (settings.regionMode == AutoRegionMode.KeepCurrent && settings.lockedRegion.isNotBlank()) settings.lockedRegion else currentRegion.orEmpty()
                else -> ""
            }
            onPick(mode, regions, locked)
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ChoiceOptionCard(
                icon = Icons.Rounded.Public,
                title = uiText("不限地区", "Any country", "Любая страна"),
                subtitle = uiText("在所有候选节点里挑最好的。", "The best of all candidates.", "Лучший из всех кандидатов."),
                selected = mode == AutoRegionMode.Any,
                onClick = { mode = AutoRegionMode.Any },
            )
            ChoiceOptionCard(
                icon = Icons.Rounded.Shield,
                title = uiText("保持当前节点的地区", "Stay in the current node's country", "Страна текущего узла"),
                subtitle = currentRegion?.let(NodeRegions::region)?.let {
                    uiText("现在是 ${it.flag} ${it.displayName()}，只在这个地区里换。", "Now ${it.flag} ${it.displayName()}: switches only within it.", "Сейчас ${it.flag} ${it.displayName()}: смена только внутри неё.")
                } ?: uiText("当前节点认不出地区，会锁定在第一次选中的节点所在地区。", "The current node's country is unknown: locks onto the country of the first pick.", "Страна текущего узла неизвестна: зафиксируется по первому выбору."),
                selected = mode == AutoRegionMode.KeepCurrent,
                onClick = { mode = AutoRegionMode.KeepCurrent },
            )
            ChoiceOptionCard(
                icon = Icons.Rounded.Star,
                title = uiText("指定地区（按顺序优先）", "Chosen countries, in order", "Выбранные страны по порядку"),
                subtitle = uiText("排在前面的地区有能用的节点时，不会用后面的。", "A later country is used only when no node of an earlier one works.", "Следующая страна — только если в предыдущей нет рабочих узлов."),
                selected = mode == AutoRegionMode.Preferred,
                onClick = { mode = AutoRegionMode.Preferred },
            )
            if (mode == AutoRegionMode.Preferred) {
                Text(
                    uiText("按点选的顺序排优先级，再点一次取消：", "Tap in order of preference; tap again to remove:", "Нажимайте по порядку приоритета; повторно — убрать:"),
                    color = TextSecondary,
                    fontSize = TypeScale.Meta,
                    lineHeight = TypeScale.MetaLine,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                )
                val found = (regions + allRegionCounts.entries.sortedByDescending { it.value }.map { it.key }).distinct()
                val others = NodeRegions.all.map { it.code }.filter { it !in found }
                if (found.isEmpty()) {
                    Text(
                        uiText("节点名称里认不出地区，可以在下面的全部地区里选。", "No node name shows a country; pick from all countries below.", "По именам узлов страна не определяется; выберите из полного списка."),
                        color = TextSecondary,
                        fontSize = TypeScale.Meta,
                        lineHeight = TypeScale.MetaLine,
                    )
                }
                RegionChips(found, regions, regionCounts) { code -> regions = if (code in regions) regions - code else regions + code }
                if (others.isNotEmpty()) {
                    if (showAllRegions || found.isEmpty()) {
                        RegionChips(others, regions, regionCounts) { code -> regions = if (code in regions) regions - code else regions + code }
                    } else {
                        Text(
                            uiText("更多地区…", "More countries…", "Другие страны…"),
                            color = Primary,
                            fontSize = TypeScale.Meta,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showAllRegions = true }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                        )
                    }
                }
                Text(
                    uiText("数字是当前选择范围里这个地区的节点数。", "Numbers: nodes of that country within the range.", "Числа — узлы этой страны в выбранном диапазоне."),
                    color = TextSecondary,
                    fontSize = TypeScale.Tiny,
                    lineHeight = TypeScale.MetaLine,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun RegionChips(codes: List<String>, chosen: List<String>, inRange: Map<String, Int>, onTap: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        codes.forEach { code ->
            val region = NodeRegions.region(code) ?: return@forEach
            val order = chosen.indexOf(code)
            val selected = order >= 0
            val count = inRange[code] ?: 0
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) Primary.copy(alpha = 0.16f) else SurfaceLow)
                    .clickable { onTap(code) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selected) {
                    Text("${order + 1}", color = Primary, fontSize = TypeScale.Tiny, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    "${region.flag} ${region.displayName()}" + if (count > 0) " $count" else "",
                    color = when {
                        selected -> Primary
                        count > 0 -> TextPrimary
                        else -> TextSecondary
                    },
                    fontSize = TypeScale.Meta,
                    lineHeight = TypeScale.MetaLine,
                )
            }
        }
    }
}

/** "Matching nodes: 12 of 140. Left out: favourites only 120… Countries: 🇭🇰 8 🇯🇵 4". */
@Composable
private fun poolSummary(inRange: Int, total: Int, exclusions: Map<AutoSelectEngine.Exclusion, Int>, regionCounts: Map<String, Int>): String {
    val parts = mutableListOf(uiText("符合条件的节点：$inRange 个，共 $total 个", "Matching nodes: $inRange of $total", "Подходящих узлов: $inRange из $total"))
    val left = AutoSelectEngine.Exclusion.values().mapNotNull { reason ->
        val count = exclusions[reason] ?: return@mapNotNull null
        val label = when (reason) {
            AutoSelectEngine.Exclusion.Group -> uiText("不在所选分组", "other groups", "другие группы")
            AutoSelectEngine.Exclusion.Favorite -> uiText("未收藏", "not favourites", "не в избранном")
            AutoSelectEngine.Exclusion.Include -> uiText("名称不含关键词", "name lacks the keywords", "нет ключевых слов")
            AutoSelectEngine.Exclusion.Exclude -> uiText("名称被排除", "name excluded", "имя исключено")
            AutoSelectEngine.Exclusion.Info -> uiText("信息条目", "info entries", "служебные записи")
            AutoSelectEngine.Exclusion.HighRate -> uiText("高倍率", "high rate", "повышенный тариф")
            AutoSelectEngine.Exclusion.Unusable -> uiText("无法使用", "can't run", "не запускаются")
        }
        uiText("$label $count 个", "$label $count", "$label: $count")
    }
    if (left.isNotEmpty()) {
        parts += uiText("未计入：", "Left out: ", "Не учтены: ") + left.joinToString(uiText("、", ", ", ", "))
    }
    val known = regionCounts.entries.filter { it.key.isNotBlank() }.sortedByDescending { it.value }
    if (known.isNotEmpty()) {
        val unknown = regionCounts[""] ?: 0
        parts += uiText("地区：", "Countries: ", "Страны: ") +
            known.take(8).joinToString(" ") { (code, count) -> "${NodeRegions.flagOf(code)}$count" } +
            if (unknown > 0) uiText(" 未识别\u00A0$unknown", " unknown\u00A0$unknown", " неизвестно\u00A0$unknown") else ""
    }
    return parts.joinToString(uiText("。", ". ", ". ")) + uiText("。", ".", ".")
}

@Composable
private fun KeywordDialog(
    title: String,
    hint: String,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    ChoiceDialogFrame(
        icon = Icons.Rounded.TextFields,
        title = title,
        subtitle = hint,
        note = null,
        canSave = true,
        onDismiss = onDismiss,
        onSave = { onSave(text.trim()) },
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(200) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                focusedBorderColor = Primary,
            ),
        )
    }
}

/** Download test size and server, from Settings and from the auto-select screen. */
@Composable
internal fun SpeedTestOptionsDialog(
    sizeMb: Int,
    server: String,
    onDismiss: () -> Unit,
    onSave: (Int, String) -> Unit,
) {
    var pendingSize by remember { mutableStateOf(sizeMb) }
    var pendingServer by remember { mutableStateOf(if (com.mallocgfw.app.model.SpeedTestServers.isPreset(server)) server else "custom") }
    var custom by remember { mutableStateOf(if (com.mallocgfw.app.model.SpeedTestServers.isPreset(server)) "" else server) }
    val customValid = com.mallocgfw.app.model.SpeedTestServers.isValidCustomUrl(custom)
    ChoiceDialogFrame(
        icon = Icons.Rounded.Download,
        title = uiText("下载测速", "Download test", "Проверка загрузки"),
        subtitle = uiText(
            "每个节点最多下载这么多，最长 ${NodeSpeedTester.DURATION_MS / 1000} 秒。文件越大结果越准，也越费流量。",
            "Each node downloads at most this much, for at most ${NodeSpeedTester.DURATION_MS / 1000} s. Bigger is more accurate and uses more data.",
            "Каждый узел качает не больше этого объёма, до ${NodeSpeedTester.DURATION_MS / 1000} с. Больше — точнее, но дороже по трафику.",
        ),
        note = null,
        canSave = pendingServer != "custom" || customValid,
        onDismiss = onDismiss,
        onSave = { onSave(pendingSize, if (pendingServer == "custom") custom.trim() else pendingServer) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                com.mallocgfw.app.model.SpeedTestSizeOptionsMb.forEach { mb ->
                    ChoiceChip(text = uiText("$mb MB", "$mb MB", "$mb МБ"), selected = pendingSize == mb, onClick = { pendingSize = mb })
                }
            }
            ChoiceOptionCard(
                icon = Icons.Rounded.Public,
                title = "Cloudflare",
                subtitle = uiText("全球节点多，适合大多数地区。", "Servers worldwide; fits most places.", "Серверы по всему миру; подходит почти везде."),
                selected = pendingServer == com.mallocgfw.app.model.SpeedTestServers.CLOUDFLARE,
                badge = uiText("推荐", "Recommended", "Рекомендуется"),
                onClick = { pendingServer = com.mallocgfw.app.model.SpeedTestServers.CLOUDFLARE },
            )
            ChoiceOptionCard(
                icon = Icons.Rounded.Public,
                title = "CacheFly",
                subtitle = uiText("另一个全球 CDN，Cloudflare 测不准时可以换它。", "Another global CDN, for when Cloudflare gives odd results.", "Другая глобальная CDN, если Cloudflare даёт странные результаты."),
                selected = pendingServer == com.mallocgfw.app.model.SpeedTestServers.CACHEFLY,
                onClick = { pendingServer = com.mallocgfw.app.model.SpeedTestServers.CACHEFLY },
            )
            ChoiceOptionCard(
                icon = Icons.Rounded.TextFields,
                title = uiText("自定义地址", "Custom URL", "Свой адрес"),
                subtitle = uiText("填一个大文件的下载地址（http 或 https）。", "The download URL of a large file (http or https).", "Адрес большого файла (http или https)."),
                selected = pendingServer == "custom",
                onClick = { pendingServer = "custom" },
            )
            if (pendingServer == "custom") {
                OutlinedTextField(
                    value = custom,
                    onValueChange = { custom = it.take(500) },
                    singleLine = true,
                    placeholder = { Text("https://…") },
                    isError = custom.isNotBlank() && !customValid,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = Primary,
                    ),
                )
            }
        }
    }
}
