package com.mallocgfw.app.ui

import com.mallocgfw.app.core.AppController
import com.mallocgfw.app.core.StateOps
import android.Manifest
import android.app.Activity
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.VpnService
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.mallocgfw.app.MainActivity
import com.mallocgfw.app.R
import com.mallocgfw.app.model.AppScreen
import com.mallocgfw.app.model.AppDnsMode
import com.mallocgfw.app.model.AppGeoRoutingRegion
import com.mallocgfw.app.model.ConnectionStatus
import com.mallocgfw.app.model.ImportLinks
import com.mallocgfw.app.model.ImportParser
import com.mallocgfw.app.model.ImportPreview
import com.mallocgfw.app.model.AppLanguage
import com.mallocgfw.app.model.LocalNodeDraft
import com.mallocgfw.app.model.MainTab
import com.mallocgfw.app.model.ManualNodeFactory
import com.mallocgfw.app.model.PersistedAppState
import com.mallocgfw.app.model.ProxyMode
import com.mallocgfw.app.model.RuleRefreshResult
import com.mallocgfw.app.model.RuleSourceItem
import com.mallocgfw.app.model.RuleSourceKind
import com.mallocgfw.app.model.RuleSourceManager
import com.mallocgfw.app.model.RuleSourceStatus
import com.mallocgfw.app.model.RuleSourceType
import com.mallocgfw.app.model.ServerNode
import com.mallocgfw.app.model.ProtectedApp
import com.mallocgfw.app.model.SubscriptionItem
import com.mallocgfw.app.model.ServerGroup
import com.mallocgfw.app.model.ServerGroupType
import com.mallocgfw.app.model.AppTextLanguage
import com.mallocgfw.app.model.isSameImportedNode
import com.mallocgfw.app.model.tr
import com.mallocgfw.app.core.RuleAnalysisCollector
import com.mallocgfw.app.core.RuleAnalysisReport
import com.mallocgfw.app.model.mergedSubscriptionGroupNodes
import com.mallocgfw.app.model.normalizedAppVpnMtu
import com.mallocgfw.app.model.RuleTargetPolicy
import com.mallocgfw.app.model.StreamingMediaManager
import com.mallocgfw.app.model.subscriptionMergeKey
import com.mallocgfw.app.model.subscriptionNameKey
import com.mallocgfw.app.ui.theme.Background
import com.mallocgfw.app.ui.theme.MallocGfwTheme
import com.mallocgfw.app.ui.theme.Primary
import com.mallocgfw.app.ui.theme.TextPrimary
import com.mallocgfw.app.ui.theme.TextSecondary
import com.mallocgfw.app.update.AppUpdateManager
import com.mallocgfw.app.update.AppUpdateStatus
import com.mallocgfw.app.update.AppUpdateUiState
import com.mallocgfw.app.sync.BackgroundSyncManager
import com.mallocgfw.app.sync.DailySyncScheduler
import com.mallocgfw.app.sync.SubscriptionReminders
import com.mallocgfw.app.sync.SyncNotifications
import com.mallocgfw.app.quicksettings.VpnQuickSettingsTileService
import com.mallocgfw.app.xray.AppLogManager
import com.mallocgfw.app.xray.DiagnosticsManager
import com.mallocgfw.app.xray.GeoDataManager
import com.mallocgfw.app.xray.GeoDataSnapshot
import com.mallocgfw.app.xray.GeoDataStatus
import com.mallocgfw.app.xray.NodeLatencyTester
import com.mallocgfw.app.xray.NodeSpeedTester
import com.mallocgfw.app.xray.AutoSelectRunner
import com.mallocgfw.app.xray.TailscaleRuntimeManager
import com.mallocgfw.app.xray.normalizePrivateTailscaleSubnet
import com.mallocgfw.app.xray.VpnRuntimeStore
import com.mallocgfw.app.xray.VpnServiceController
import com.mallocgfw.app.xray.XrayCoreManager
import com.mallocgfw.app.xray.XrayCoreStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MallocGfwApp(
    launchRequest: MainActivity.LaunchRequest? = null,
    onLaunchRequestConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val quickTileLabel = stringResource(R.string.qs_tile_label)
    val scope = rememberCoroutineScope()
    val screenStateHolder = rememberSaveableStateHolder()
    val initialLoad = remember { AppController.loadForUi(context) }
    val initialState = initialLoad.state
    val xraySnapshot by XrayCoreManager.snapshot.collectAsState()
    val tailscaleSnapshot by TailscaleRuntimeManager.snapshot.collectAsState()
    val vpnSnapshot by VpnRuntimeStore.snapshot.collectAsState()
    val unappliedStreamingServices by StreamingMediaManager.unappliedServices.collectAsState()
    var screen by rememberSaveable { mutableStateOf(AppScreen.Launch) }
    var screenHistory by rememberSaveable { mutableStateOf(listOf<AppScreen>()) }
    var previousMainTab by rememberSaveable { mutableStateOf(MainTab.Home) }
    // Where "Add nodes" was opened from (Nodes "+", or Home with no nodes yet).
    var importReturnTab by rememberSaveable { mutableStateOf(MainTab.Servers) }
    var mainTab by rememberSaveable { mutableStateOf(MainTab.Home) }
    var connectionStatus by rememberSaveable { mutableStateOf(ConnectionStatus.Disconnected) }
    // The saved state lives in AppController, shared with the MCP server, the
    // VPN service and background sync. These read it (recomposing on any
    // change, wherever it came from) and write through it; it saves itself.
    var proxyMode: ProxyMode by AppStateField({ it.proxyMode }) { s, v -> s.copy(proxyMode = v) }
    var appSettings: com.mallocgfw.app.model.AppSettings by AppStateField({ it.settings }) { s, v -> s.copy(settings = v) }
    var selectedServerId: String by AppStateField(
        { s -> s.selectedServerId.ifBlank { s.servers.firstOrNull { !it.hiddenUnsupported }?.id.orEmpty() } },
    ) { s, v -> s.copy(selectedServerId = v) }
    var selectedRuleSourceId by rememberSaveable {
        mutableStateOf(initialState.ruleSources.firstOrNull()?.id.orEmpty())
    }
    var ruleEditorSourceId by rememberSaveable { mutableStateOf<String?>(null) }
    var ruleEditorKind by rememberSaveable { mutableStateOf(RuleSourceKind.RemoteUrl) }
    var preProxyPickerOwnerNodeId by rememberSaveable { mutableStateOf<String?>(null) }
    var nodeLinkPickerMode by rememberSaveable { mutableStateOf(NodeLinkPickerMode.PreProxy) }
    var serverFilter by rememberSaveable { mutableStateOf("all") }
    var showSpeedTestOptions by remember { mutableStateOf(false) }
    var serverSearch by rememberSaveable { mutableStateOf("") }
    var importInput by rememberSaveable { mutableStateOf("") }
    val servers: List<ServerNode> by AppStateView { it.servers }
    val serverGroups: List<ServerGroup> by AppStateView { it.serverGroups }
    val subscriptions: List<SubscriptionItem> by AppStateView { it.subscriptions }
    val ruleSources: List<RuleSourceItem> by AppStateView { it.ruleSources }
    val recentImports: List<String> by AppStateView { it.recentImports }
    val protectedApps: List<ProtectedApp> by AppStateView { it.protectedApps }
    // Nodes tab: only the group holding the node in use starts expanded (Local
    // when nothing is in use yet, so its "add a node" hint shows). Fixed at
    // launch, so picking a node never folds a group under the finger; groups
    // the user opens or closes keep that.
    val initialExpandedGroupId = remember(initialState) {
        val inUseId = initialState.selectedServerId.ifBlank {
            initialState.servers.firstOrNull { !it.hiddenUnsupported }?.id.orEmpty()
        }
        initialState.servers.firstOrNull { it.id == inUseId }?.groupId ?: ImportParser.LOCAL_GROUP_ID
    }
    val expandedGroups = remember {
        mutableStateMapOf<String, Boolean>().apply {
            initialState.serverGroups.forEach { group ->
                put(group.id, group.id == initialExpandedGroupId)
            }
        }
    }
    var diagnostics by remember { mutableStateOf(buildDiagnostics()) }
    var diagnosticRunId by remember { mutableIntStateOf(0) }
    var pendingImport by remember { mutableStateOf<ImportPreview?>(null) }
    var importError by remember { mutableStateOf<String?>(null) }
    var importInFlight by remember { mutableStateOf(false) }
    /** Settings cleared because nodes went away (delete, refresh, sync), shown once. */
    val removalNotice by AppController.removalNotice.collectAsState()
    var startupHiddenUnsupportedNodeCount by rememberSaveable {
        mutableIntStateOf(initialLoad.newlyHiddenUnsupportedNodeCount)
    }
    var runtimeMessage by remember { mutableStateOf<String?>(null) }
    var ruleMessage by remember { mutableStateOf<String?>(null) }
    /** "Geo data updated", shown for a moment in the Geo line at the bottom of Rules. */
    var geoDataUpdatedNotice by remember { mutableStateOf(false) }
    var subscriptionMessage by remember { mutableStateOf<String?>(null) }
    var settingsMessage by remember { mutableStateOf<String?>(null) }
    var updateState by remember { mutableStateOf(AppUpdateUiState()) }
    // Red dots on Me, Settings, About and "Check for updates" while a newer
    // release exists. Opening the update page hides them until the app is
    // next opened (then the check runs again and they come back if the user
    // still hasn't updated).
    var seenUpdateTag by rememberSaveable { mutableStateOf<String?>(null) }
    val updateBadge by remember {
        derivedStateOf {
            val info = updateState.info
            info != null &&
                info.tagName != seenUpdateTag &&
                info.isNewerThan(AppUpdateManager.currentVersionCode(context), AppUpdateManager.currentVersionName(context))
        }
    }
    var showUpdatePrompt by rememberSaveable { mutableStateOf(false) }
    var showLatestVersionDialog by rememberSaveable { mutableStateOf(false) }
    var pendingVpnServerId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingReconnectServerId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingReconnectMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var blockingReconnectInFlight by rememberSaveable { mutableStateOf(false) }
    var ruleAnalysisReport by remember { mutableStateOf<RuleAnalysisReport?>(null) }
    var ruleAnalysisInFlight by remember { mutableStateOf(false) }
    var blockingReconnectMessage by rememberSaveable { mutableStateOf<String?>(null) }
    // The service still reports Connected for a moment after a reconnect is
    // asked for: only a Connected seen after it went down ends the dialog.
    var blockingReconnectSawDrop by rememberSaveable { mutableStateOf(false) }
    var pendingProtectedAppsApply by rememberSaveable { mutableStateOf(false) }
    var pendingStreamingRoutingApply by rememberSaveable { mutableStateOf(false) }
    var disconnectInFlight by rememberSaveable { mutableStateOf(false) }
    var lastAutoLatencyProbeServerId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingHomeSwitchPromptServerId by rememberSaveable { mutableStateOf<String?>(null) }
    var homeSwitchFocusNonce by rememberSaveable { mutableIntStateOf(0) }
    var lastRequestedConnectionServerId by rememberSaveable { mutableStateOf<String?>(null) }
    var lastFallbackTargetServerId by rememberSaveable { mutableStateOf<String?>(null) }
    var defaultRulesBootstrapped by rememberSaveable { mutableStateOf(false) }
    /** Bumped to check again for rule lists to download (after a restore). */
    var ruleBootstrapNonce by remember { mutableIntStateOf(0) }
    var autoConnectAttemptedServerId by rememberSaveable { mutableStateOf<String?>(null) }
    var manualDisconnectRequested by rememberSaveable { mutableStateOf(false) }
    var perAppSearch by rememberSaveable { mutableStateOf("") }
    var selectedStreamingServiceId by rememberSaveable { mutableStateOf("") }
    var selectedPerAppId by rememberSaveable { mutableStateOf("") }
    var localNodeDraft by remember { mutableStateOf(LocalNodeDraft()) }
    var editingLocalNodeId by rememberSaveable { mutableStateOf<String?>(null) }
    var localNodeCompatibilityWarning by rememberSaveable { mutableStateOf<String?>(null) }
    var localNodeBuilderMessage by remember { mutableStateOf<String?>(null) }
    var geoDataSnapshot by remember {
        mutableStateOf(
            GeoDataSnapshot(
                status = GeoDataStatus.Idle,
                updatedAt = "加载中…",
                sourceLabel = "加载中…",
                geoipBytes = 0L,
                geositeBytes = 0L,
            ),
        )
    }
    var geoDataUpdating by remember { mutableStateOf(false) }
    var syncInFlight by remember { mutableStateOf(false) }
    var logViewerText by remember { mutableStateOf("") }
    val homeListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val serversListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val rulesListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val latencyTestInFlight = remember { mutableStateMapOf<String, Boolean>() }
    val downloadTestInFlight = remember { mutableStateMapOf<String, Boolean>() }
    var downloadGroupJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var downloadGroupId by remember { mutableStateOf<String?>(null) }
    var downloadGroupProgress by remember { mutableStateOf<String?>(null) }
    val ruleUpdateInFlight = remember { mutableStateMapOf<String, Boolean>() }
    val subscriptionRefreshInFlight = remember { mutableStateMapOf<String, Boolean>() }
    var preloadedDefaultServerSections by remember { mutableStateOf<List<ServerSection>>(emptyList()) }
    var serverPreloadRevision by remember { mutableIntStateOf(0) }

    fun warmServerSections() {
        val revision = ++serverPreloadRevision
        val groupsSnapshot = serverGroups.toList()
        val serversSnapshot = servers.toList()
        scope.launch {
            val warmed = withContext(Dispatchers.Default) {
                groupedServers(
                    groups = groupsSnapshot,
                    servers = serversSnapshot,
                    filter = "all",
                    search = "",
                )
            }
            if (serverPreloadRevision == revision) {
                preloadedDefaultServerSections = warmed
            }
        }
    }

    fun currentPersistedState(): PersistedAppState = AppController.current()

    fun applyPersistedState(nextState: PersistedAppState) {
        AppController.edit { nextState }
        warmServerSections()
    }

    fun goToMain(tab: MainTab) {
        if (screen == AppScreen.Subscriptions && tab != MainTab.Import) {
            subscriptionMessage = null
        }
        if (tab == MainTab.Import && mainTab != MainTab.Import) {
            importReturnTab = mainTab
        }
        mainTab = tab
        previousMainTab = tab
        screenHistory = emptyList()
        screen = when (tab) {
            MainTab.Home -> AppScreen.Home
            MainTab.Servers -> AppScreen.Servers
            MainTab.Rules -> AppScreen.Rules
            MainTab.Import -> AppScreen.Import
            MainTab.Me -> AppScreen.Me
        }
    }

    fun syncMainTabWithScreen(target: AppScreen) {
        mainTab = when (target) {
            AppScreen.Home, AppScreen.QrScanner -> MainTab.Home
            AppScreen.Servers, AppScreen.NodeDetail, AppScreen.LocalNodeBuilder, AppScreen.PreProxyNodePicker, AppScreen.AutoSelect -> MainTab.Servers
            AppScreen.Rules, AppScreen.RuleSourceDetail, AppScreen.AddRuleSource,
            AppScreen.CustomRules, AppScreen.DefaultRules,
            AppScreen.PerApp, AppScreen.PerAppNodePicker, AppScreen.MediaRouting, AppScreen.MediaRoutingNodePicker -> MainTab.Rules
            AppScreen.Import, AppScreen.ConfirmImport, AppScreen.Subscriptions -> MainTab.Import
            AppScreen.Me, AppScreen.Diagnostics, AppScreen.Settings, AppScreen.Permission,
            AppScreen.OpenSourceLicenses, AppScreen.About, AppScreen.Mcp, AppScreen.LogViewer,
            AppScreen.Tailscale, AppScreen.Stats, AppScreen.WifiRules -> MainTab.Me
            else -> mainTab
        }
    }

    fun selectServerForUi(serverId: String) {
        selectedServerId = serverId
        val activeServerId = vpnSnapshot.activeServerId
        pendingHomeSwitchPromptServerId = when {
            screen != AppScreen.Servers -> null
            connectionStatus != ConnectionStatus.Connected -> null
            activeServerId.isNullOrBlank() -> null
            serverId == activeServerId -> null
            else -> serverId
        }
    }

    fun navigateSecondary(target: AppScreen) {
        if (screen == AppScreen.Subscriptions && target != AppScreen.Subscriptions) {
            subscriptionMessage = null
        }
        if (screen == target) return
        previousMainTab = when (screen) {
            AppScreen.Home, AppScreen.QrScanner -> MainTab.Home
            AppScreen.Servers, AppScreen.NodeDetail, AppScreen.LocalNodeBuilder, AppScreen.AutoSelect -> MainTab.Servers
            AppScreen.PreProxyNodePicker -> MainTab.Servers
            AppScreen.Rules, AppScreen.RuleSourceDetail, AppScreen.AddRuleSource,
            AppScreen.CustomRules, AppScreen.DefaultRules,
            AppScreen.PerApp, AppScreen.PerAppNodePicker, AppScreen.MediaRouting, AppScreen.MediaRoutingNodePicker -> MainTab.Rules
            AppScreen.Import, AppScreen.ConfirmImport, AppScreen.Subscriptions -> MainTab.Import
            AppScreen.Me, AppScreen.Diagnostics, AppScreen.Settings, AppScreen.Permission,
            AppScreen.OpenSourceLicenses, AppScreen.About, AppScreen.Mcp, AppScreen.LogViewer,
            AppScreen.Tailscale, AppScreen.Stats, AppScreen.WifiRules -> MainTab.Me
            else -> MainTab.Home
        }
        screenHistory = screenHistory + screen
        screen = target
    }

    fun startVpnService(serverId: String) {
        lastRequestedConnectionServerId = serverId
        val server = servers.firstOrNull { it.id == serverId }
            ?: error("未找到要连接的节点。")
        VpnServiceController.start(context, server)
    }

    fun scheduleBlockingReconnect(
        server: ServerNode,
        message: String,
        disconnectFirst: Boolean,
    ) {
        pendingReconnectServerId = server.id
        pendingReconnectMessage = message
        blockingReconnectInFlight = true
        blockingReconnectMessage = message
        blockingReconnectSawDrop = !disconnectFirst
        runtimeMessage = message
        if (disconnectFirst) {
            disconnectInFlight = true
            connectionStatus = ConnectionStatus.Disconnecting
            // Our own reconnect: allowed in lockdown mode, unlike the user's disconnect.
            VpnServiceController.disconnectForReconnect(context)
        } else {
            disconnectInFlight = false
            connectionStatus = ConnectionStatus.Disconnected
        }
    }

    fun reconnectVpnForSettingsChange(server: ServerNode, message: String) {
        scheduleBlockingReconnect(
            server = server,
            message = message,
            disconnectFirst = true,
        )
    }

    fun resolveServerForSettingsReconnect(): ServerNode? {
        val candidateIds = listOf(
            vpnSnapshot.activeServerId,
            selectedServerId,
            appSettings.lastConnectedServerId,
        ).filterNotNull().filter { it.isNotBlank() }
        return candidateIds.firstNotNullOfOrNull { candidateId ->
            servers.firstOrNull { it.id == candidateId }
        } ?: servers.firstOrNull()
    }

    fun reconnectForTailscaleChange(message: String) {
        if (connectionStatus == ConnectionStatus.Connected || VpnServiceController.isRunning()) {
            resolveServerForSettingsReconnect()?.let { reconnectVpnForSettingsChange(it, message) }
        }
    }

    fun connectTailscale(authKey: String) {
        val nextSettings = appSettings.copy(tailscaleEnabled = true)
        appSettings = nextSettings
        scope.launch {
            TailscaleRuntimeManager.restart(context, nextSettings, authKey)
                .onSuccess {
                    runtimeMessage = "Tailscale 已连接，Tailnet 分流已准备就绪。"
                    reconnectForTailscaleChange("Tailscale 已连接，正在重新加载分流…")
                }
                .onFailure { error ->
                    runtimeMessage = error.message ?: "Tailscale 连接失败。"
                }
        }
    }

    fun restartTailscaleForSettings(nextSettings: com.mallocgfw.app.model.AppSettings, message: String) {
        appSettings = nextSettings
        scope.launch {
            TailscaleRuntimeManager.restart(context, nextSettings)
                .onSuccess {
                    runtimeMessage = message
                    reconnectForTailscaleChange("Tailscale 设置已变更，正在重新加载分流…")
                }
                .onFailure { error ->
                    runtimeMessage = error.message ?: "Tailscale 设置未能应用。"
                }
        }
    }

    // Real VPN permission state for the Me row and the permission page.
    // Refreshed on every resume: the user can revoke it in system settings,
    // or another VPN app can take it over.
    var vpnPermissionGranted by remember { mutableStateOf(VpnService.prepare(context) == null) }
    LifecycleResumeEffect(Unit) {
        vpnPermissionGranted = VpnService.prepare(context) == null
        onPauseOrDispose { }
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val serverId = pendingVpnServerId
        pendingVpnServerId = null
        vpnPermissionGranted = VpnService.prepare(context) == null
        if (serverId == null) {
            // Asked from the permission page only: no connection to start.
            return@rememberLauncherForActivityResult
        }
        if (result.resultCode == Activity.RESULT_OK && !serverId.isNullOrBlank()) {
            disconnectInFlight = false
            connectionStatus = ConnectionStatus.Connecting
            runtimeMessage = "VPN 权限已授予，正在启动连接…"
            startVpnService(serverId)
        } else {
            disconnectInFlight = false
            connectionStatus = ConnectionStatus.Disconnected
            runtimeMessage = "未授予 VPN 权限。"
            blockingReconnectInFlight = false
            blockingReconnectMessage = null
            appSettings = appSettings.copy(resumeConnectionOnLaunch = false)
        }
    }

    // Which switch asked for the notification permission.
    var notificationPermissionForReminders by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (notificationPermissionForReminders) {
            appSettings = appSettings.copy(subscriptionReminders = granted)
            settingsMessage = if (granted) {
                tr("订阅到期提醒已开启。", "Subscription reminders are on.", "Напоминания о подписке включены.")
            } else {
                tr("系统未授予通知权限，无法显示订阅提醒。", "Notifications aren't allowed, so subscription reminders can't show.", "Уведомления запрещены, напоминания о подписке не будут показаны.")
            }
            return@rememberLauncherForActivityResult
        }
        appSettings = appSettings.copy(showUpdateNotifications = granted)
        settingsMessage = if (granted) {
            "更新通知已开启。"
        } else {
            "系统未授予通知权限，无法显示更新通知。"
        }
    }

    // ---- settings backup (ConfigBackup) ----
    var pendingRestore by remember { mutableStateOf<PersistedAppState?>(null) }
    val backupExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val text = com.mallocgfw.app.model.ConfigBackup.export(AppController.current(), APP_DISPLAY_VERSION, System.currentTimeMillis())
                    val output = context.contentResolver.openOutputStream(uri, "wt") ?: error("openOutputStream returned null")
                    output.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                }
            }
            settingsMessage = result.fold(
                onSuccess = {
                    tr(
                        "配置已导出。文件里有节点密码和订阅链接，请妥善保管。",
                        "Settings exported. The file holds node passwords and subscription links: keep it safe.",
                        "Настройки экспортированы. В файле пароли узлов и ссылки подписок: храните его надёжно.",
                    )
                },
                onFailure = { error ->
                    AppLogManager.append(context, "BACKUP", "配置导出失败", error)
                    tr("导出失败：${error.message.orEmpty()}", "Export failed: ${error.message.orEmpty()}", "Не удалось экспортировать: ${error.message.orEmpty()}")
                },
            )
        }
    }
    val backupRestoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri) ?: error("openInputStream returned null")
                    val bytes = input.use { stream ->
                        // A backup is a few megabytes at most; refuse anything absurd.
                        val buffer = java.io.ByteArrayOutputStream()
                        val chunk = ByteArray(64 * 1024)
                        while (true) {
                            val read = stream.read(chunk)
                            if (read < 0) break
                            buffer.write(chunk, 0, read)
                            if (buffer.size() > 64 * 1024 * 1024) error(tr("文件太大，不是备份文件。", "The file is too large to be a backup.", "Файл слишком большой для резервной копии."))
                        }
                        buffer.toByteArray()
                    }
                    com.mallocgfw.app.model.ConfigBackup.parse(String(bytes, Charsets.UTF_8))
                }
            }.onSuccess { restored ->
                pendingRestore = restored
            }.onFailure { error ->
                AppLogManager.append(context, "BACKUP", "备份文件读取失败", error)
                settingsMessage = error.message ?: tr("无法读取备份文件。", "Couldn't read the backup file.", "Не удалось прочитать файл резервной копии.")
            }
        }
    }

    fun applyRestoredState(restored: PersistedAppState) {
        // The tunnel was built from the settings being replaced.
        if (VpnServiceController.isRunning()) {
            settingsMessage = tr("请先断开 VPN，再恢复配置。", "Disconnect the VPN first, then restore.", "Сначала отключите VPN, затем восстановите настройки.")
            return
        }
        AppController.edit { restored }
        com.mallocgfw.app.model.AppTextLanguage.apply(restored.settings.language)
        // Downloaded rule lists aren't in a backup: fetch the ones that are on.
        defaultRulesBootstrapped = false
        ruleBootstrapNonce += 1
        expandedGroups.clear()
        warmServerSections()
        AppLogManager.append(context, "BACKUP", "已从备份恢复配置：${restored.servers.size} 个节点，${restored.subscriptions.size} 个订阅")
        settingsMessage = tr(
            "配置已恢复：${restored.servers.size} 个节点，${restored.subscriptions.size} 个订阅。",
            "Settings restored: ${restored.servers.size} nodes, ${restored.subscriptions.size} subscriptions.",
            "Настройки восстановлены: узлов ${restored.servers.size}, подписок ${restored.subscriptions.size}.",
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            navigateSecondary(AppScreen.QrScanner)
        } else {
            runtimeMessage = "未授予相机权限，无法扫码导入。"
        }
    }

    fun requestVpnConnection(server: ServerNode?, navigateHomeAfterStart: Boolean = false) {
        if (server == null) {
            runtimeMessage = "请先导入并选择一个节点。"
            goToMain(MainTab.Import)
            return
        }
        if (navigateHomeAfterStart) {
            goToMain(MainTab.Home)
        }
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
            pendingVpnServerId = server.id
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            pendingVpnServerId = null
            disconnectInFlight = false
            connectionStatus = ConnectionStatus.Connecting
            runtimeMessage = "正在申请系统 VPN 并启动连接…"
            startVpnService(server.id)
        }
    }

    fun requestVpnPermission() {
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent == null) {
            vpnPermissionGranted = true
            return
        }
        pendingVpnServerId = null
        vpnPermissionLauncher.launch(prepareIntent)
    }

    fun requestQuickSettingsTile() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            settingsMessage = "当前系统不支持应用内直接添加快捷开关，请到系统下拉菜单的编辑页手动添加。"
            return
        }
        val activity = context as? Activity
        if (activity == null || activity.isFinishing) {
            settingsMessage = "当前无法拉起系统快捷开关面板，请稍后重试。"
            return
        }
        val statusBarManager = context.getSystemService(StatusBarManager::class.java)
        if (statusBarManager == null) {
            settingsMessage = "当前系统没有提供快捷开关服务，请在系统编辑页手动添加。"
            return
        }
        statusBarManager.requestAddTileService(
            ComponentName(context, VpnQuickSettingsTileService::class.java),
            quickTileLabel,
            Icon.createWithResource(context, R.drawable.ic_vpn_tile),
            ContextCompat.getMainExecutor(context),
        ) { result ->
            settingsMessage = when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "VPN 快捷开关已添加到下拉菜单。"
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "VPN 快捷开关已经添加过了。"
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> "你取消了添加快捷开关。"
                StatusBarManager.TILE_ADD_REQUEST_ERROR_APP_NOT_IN_FOREGROUND -> "请保持应用在前台后再试一次。"
                StatusBarManager.TILE_ADD_REQUEST_ERROR_BAD_COMPONENT -> "快捷开关组件无效，请重新安装这版应用后再试。"
                StatusBarManager.TILE_ADD_REQUEST_ERROR_MISMATCHED_PACKAGE -> "系统拒绝了当前快捷开关请求。"
                StatusBarManager.TILE_ADD_REQUEST_ERROR_NOT_CURRENT_USER -> "当前系统用户不支持添加这个快捷开关。"
                StatusBarManager.TILE_ADD_REQUEST_ERROR_NO_STATUS_BAR_SERVICE -> "当前系统没有状态栏快捷开关服务。"
                StatusBarManager.TILE_ADD_REQUEST_ERROR_REQUEST_IN_PROGRESS -> "系统已经在处理另一个快捷开关请求，请稍后再试。"
                else -> tr("添加快捷开关失败，系统返回代码 $result。", "Couldn't add the Quick Settings tile (system code $result).", "Не удалось добавить плитку быстрых настроек (код системы $result).")
            }
        }
    }

    // The system's light/dark setting until the user picks one with the toggle.
    val systemDarkTheme = isSystemInDarkTheme()
    val lightTheme = if (appSettings.followSystemTheme) !systemDarkTheme else appSettings.lightThemeEnabled

    fun toggleThemeMode() {
        appSettings = appSettings.copy(lightThemeEnabled = !lightTheme, followSystemTheme = false)
    }

    fun updateLanguage(language: AppLanguage) {
        if (appSettings.language == language) return
        val previousRegion = appSettings.geoRoutingRegion
        AppController.edit { StateOps.setLanguage(it, language) }
        val geoRoutingRegionChanged = appSettings.geoRoutingRegion != previousRegion
        val shouldReconnect = geoRoutingRegionChanged && (
            VpnServiceController.isRunning() ||
                connectionStatus == ConnectionStatus.Connected ||
                connectionStatus == ConnectionStatus.Connecting ||
                connectionStatus == ConnectionStatus.Disconnecting
            )
        val reconnectServer = resolveServerForSettingsReconnect()
        if (shouldReconnect && reconnectServer != null) {
            reconnectVpnForSettingsChange(
                server = reconnectServer,
                message = "Geo 分流国家已随界面语言更新，正在重连 VPN 以应用新规则…",
            )
        }
    }

    fun updateGeoRoutingRegion(region: AppGeoRoutingRegion) {
        if (blockingReconnectInFlight) return
        if (appSettings.geoRoutingRegion == region) return
        AppController.edit { StateOps.setGeoRoutingRegion(it, region) }
        val shouldReconnect = VpnServiceController.isRunning() ||
            connectionStatus == ConnectionStatus.Connected ||
            connectionStatus == ConnectionStatus.Connecting ||
            connectionStatus == ConnectionStatus.Disconnecting
        val reconnectServer = resolveServerForSettingsReconnect()
        if (shouldReconnect && reconnectServer != null) {
            reconnectVpnForSettingsChange(
                server = reconnectServer,
                message = "Geo 分流国家已更新，正在重连 VPN 以应用新规则…",
            )
        }
    }

    fun updateStreamingRoutingEnabled(enabled: Boolean) {
        AppController.edit { StateOps.setStreamingRoutingEnabled(it, enabled) }
        pendingStreamingRoutingApply = true
        settingsMessage = if (enabled) {
            "流媒体分流已开启。"
        } else {
            "流媒体分流已关闭。"
        }
    }

    fun updateGlobalProxyEnabled(enabled: Boolean) {
        if (blockingReconnectInFlight) return
        if (appSettings.globalProxyEnabled == enabled) return
        AppController.edit { StateOps.setGlobalProxy(it, enabled) }
        val shouldReconnect = VpnServiceController.isRunning() ||
            connectionStatus == ConnectionStatus.Connected ||
            connectionStatus == ConnectionStatus.Connecting ||
            connectionStatus == ConnectionStatus.Disconnecting
        // A running VPN reconnects behind the blocking dialog; no inline line.
        val reconnectServer = resolveServerForSettingsReconnect()
        if (shouldReconnect && reconnectServer != null) {
            reconnectVpnForSettingsChange(
                server = reconnectServer,
                message = if (enabled) {
                    "全局代理已开启，正在重启 VPN 服务。完成前请稍候，局域网/私网仍不走代理。"
                } else {
                    "全局代理已关闭，正在重连 VPN 以恢复规则分流…"
                },
            )
        }
    }

    fun updateProxyMode(nextMode: ProxyMode) {
        if (proxyMode == nextMode) return
        proxyMode = nextMode
        // The two per-app modes exclude each other.
        if (nextMode == ProxyMode.PerApp && appSettings.bypassAppsEnabled) {
            appSettings = appSettings.copy(bypassAppsEnabled = false)
        }
        val perAppEnabled = nextMode == ProxyMode.PerApp
        val shouldReconnect = VpnServiceController.isRunning() ||
            connectionStatus == ConnectionStatus.Connected ||
            connectionStatus == ConnectionStatus.Connecting ||
            connectionStatus == ConnectionStatus.Disconnecting
        if (!perAppEnabled) {
            pendingProtectedAppsApply = false
        }
        settingsMessage = if (perAppEnabled) {
            if (shouldReconnect) {
                "已开启分应用代理，正在重连 VPN 以只代理指定应用。"
            } else {
                "分应用代理已开启。"
            }
        } else {
            if (shouldReconnect) {
                "已关闭分应用代理，正在重连 VPN 以恢复默认模式。"
            } else {
                "已关闭分应用代理，已切回默认模式。"
            }
        }
        val reconnectServer = resolveServerForSettingsReconnect()
        if (shouldReconnect && reconnectServer != null) {
            reconnectVpnForSettingsChange(
                server = reconnectServer,
                message = if (perAppEnabled) {
                    "分应用代理已开启，正在重连 VPN 以应用新模式…"
                } else {
                    "分应用代理已关闭，正在重连 VPN 以恢复默认模式…"
                },
            )
        }
    }

    fun setBypassAppsMode(enabled: Boolean) {
        val shouldReconnect = VpnServiceController.isRunning() ||
            connectionStatus == ConnectionStatus.Connected ||
            connectionStatus == ConnectionStatus.Connecting
        // The two per-app modes exclude each other.
        if (enabled && proxyMode == ProxyMode.PerApp) proxyMode = ProxyMode.Smart
        appSettings = appSettings.copy(bypassAppsEnabled = enabled)
        pendingProtectedAppsApply = false
        settingsMessage = if (enabled) {
            tr("已开启：选中的应用不走 VPN。", "On: the picked apps skip the VPN.", "Включено: выбранные приложения идут без VPN.")
        } else {
            tr("已关闭：所有应用照常走 VPN。", "Off: all apps use the VPN again.", "Выключено: все приложения снова идут через VPN.")
        }
        val reconnectServer = resolveServerForSettingsReconnect()
        if (shouldReconnect && reconnectServer != null) {
            reconnectVpnForSettingsChange(
                server = reconnectServer,
                message = tr("正在重连 VPN 以应用新的分应用设置…", "Reconnecting the VPN to apply the per-app setting…", "Переподключение VPN для применения настройки по приложениям…"),
            )
        }
    }

    fun toggleBypassApp(packageName: String) {
        val current = appSettings.bypassApps
        val next = if (packageName in current) current - packageName else current + packageName
        appSettings = appSettings.copy(bypassApps = next)
        pendingProtectedAppsApply = true
    }

    fun updateProtectedAppEnabled(appId: String) {
        val current = protectedApps.firstOrNull { it.id == appId } ?: return
        val nextEnabled = !current.enabled
        AppController.edit { StateOps.setProtectedApps(it, mapOf(appId to nextEnabled)) }
        pendingProtectedAppsApply = true
        settingsMessage = if (nextEnabled) {
            tr("${current.name} 已加入名单。", "${current.name} added to the list.", "${current.name}: добавлено в список.")
        } else {
            tr("${current.name} 已移出名单。", "${current.name} removed from the list.", "${current.name}: удалено из списка.")
        }
    }

    fun updateProtectedAppRoute(appId: String, enabled: Boolean, serverId: String) {
        val current = protectedApps.firstOrNull { it.id == appId } ?: return
        AppController.edit { StateOps.setProtectedAppRoute(it, appId, enabled, serverId) }
        pendingProtectedAppsApply = true
        settingsMessage = when {
            !enabled -> tr("${current.name} 不再代理。", "${current.name} is no longer proxied.", "${current.name}: без прокси.")
            serverId.isBlank() -> tr("${current.name} 使用默认节点。", "${current.name} uses the default node.", "${current.name}: узел по умолчанию.")
            else -> {
                val name = servers.firstOrNull { it.id == serverId }?.name.orEmpty()
                tr("${current.name} 改走 $name。", "${current.name} now uses $name.", "${current.name}: через $name.")
            }
        }
    }

    fun setProtectedAppsEnabled(appIds: List<String>, enabled: Boolean) {
        if (appIds.isEmpty()) return
        AppController.edit { StateOps.setProtectedApps(it, appIds.associateWith { enabled }) }
        pendingProtectedAppsApply = true
    }

    fun applyProtectedAppsSelection() {
        if (proxyMode != ProxyMode.PerApp && !appSettings.bypassAppsEnabled) {
            settingsMessage = "请先启用分应用代理，再应用当前应用名单。"
            return
        }
        if (!pendingProtectedAppsApply) {
            settingsMessage = "当前分应用代理名单已经是最新状态。"
            return
        }
        val activeServer = servers.firstOrNull { it.id == (vpnSnapshot.activeServerId ?: selectedServerId) }
        if (connectionStatus == ConnectionStatus.Connected && activeServer != null) {
            reconnectVpnForSettingsChange(
                server = activeServer,
                message = "正在重连 VPN 以应用新的分应用代理名单…",
            )
        } else {
            settingsMessage = "应用名单已保存。"
        }
    }

    fun updateStreamingServiceSelection(serviceId: String, serverId: String) {
        AppController.edit { StateOps.setStreamingRoute(it, serviceId, serverId) }
        pendingStreamingRoutingApply = true
        val name = StreamingMediaManager.serviceById(serviceId)?.name
        settingsMessage = if (serverId == StreamingMediaManager.DIRECT) {
            tr("${name ?: "流媒体"} 已设为直连。", "${name ?: "Media"} now goes direct.", "${name ?: "Медиа"}: напрямую.")
        } else {
            tr("${name ?: "流媒体"} 节点已保存。", "${name ?: "Media"} node saved.", "Узел для ${name ?: "медиа"} сохранён.")
        }
    }

    fun applyStreamingRoutingChanges() {
        // Also a retry for services whose rules couldn't be downloaded.
        if (!pendingStreamingRoutingApply && unappliedStreamingServices.isEmpty()) {
            settingsMessage = "当前流媒体分流设置已经是最新状态。"
            return
        }
        val activeServer = servers.firstOrNull { it.id == (vpnSnapshot.activeServerId ?: selectedServerId) }
        if (connectionStatus == ConnectionStatus.Connected && activeServer != null) {
            reconnectVpnForSettingsChange(
                server = activeServer,
                message = if (appSettings.streamingRoutingEnabled) {
                    "正在重连 VPN 以应用新的流媒体分流设置…"
                } else {
                    "正在重连 VPN 以移除流媒体分流设置…"
                },
            )
        } else {
            settingsMessage = "流媒体分流设置已保存。"
        }
    }

    fun setSubscriptionRemindersEnabled(enabled: Boolean) {
        if (enabled && !SubscriptionReminders.canPostNotifications(context)) {
            notificationPermissionForReminders = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        appSettings = appSettings.copy(subscriptionReminders = enabled)
        settingsMessage = if (enabled) {
            tr("订阅到期提醒已开启。", "Subscription reminders are on.", "Напоминания о подписке включены.")
        } else {
            tr("订阅到期提醒已关闭。", "Subscription reminders are off.", "Напоминания о подписке выключены.")
        }
    }

    fun setUpdateNotificationsEnabled(enabled: Boolean) {
        if (!enabled) {
            appSettings = appSettings.copy(showUpdateNotifications = false)
            settingsMessage = "更新通知已关闭。"
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionForReminders = false
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        appSettings = appSettings.copy(showUpdateNotifications = true)
        settingsMessage = "更新通知已开启。"
    }

    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            importInFlight = true
            importError = null
            pendingImport = null
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            runCatching {
                val name = context.resolveDisplayName(uri) ?: "附件导入"
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("无法读取文件内容。")
                ImportParser.buildFilePreviewWithProviders(name, content)
            }.onSuccess {
                pendingImport = it
                navigateSecondary(AppScreen.ConfirmImport)
            }.onFailure {
                importError = it.message ?: "文件导入失败。"
            }
            importInFlight = false
        }
    }

    /** A group with no state yet (e.g. after restoring a backup): open only if it holds the node in use. */
    fun isServerGroupExpanded(groupId: String): Boolean = expandedGroups[groupId]
        ?: (groupId == (servers.firstOrNull { it.id == selectedServerId }?.groupId ?: ImportParser.LOCAL_GROUP_ID))

    fun onBack() {
        if (screen == AppScreen.Launch || screen == AppScreen.Onboarding) return
        // Import is still a main "tab" internally but is opened from another page
        // (Nodes "+", or Home with no nodes), so go back there; previousMainTab
        // would be Import itself.
        if (screen == AppScreen.Import) {
            goToMain(importReturnTab)
            return
        }
        if (screenHistory.isNotEmpty()) {
            val previousScreen = screenHistory.last()
            screenHistory = screenHistory.dropLast(1)
            syncMainTabWithScreen(previousScreen)
            screen = previousScreen
            return
        }
        goToMain(previousMainTab)
    }

    fun rerunDiagnostics() {
        diagnosticRunId += 1
        diagnostics = DiagnosticsManager.pendingSteps()
        val runId = diagnosticRunId
        val diagnosticServer = servers.firstOrNull { it.id == (vpnSnapshot.activeServerId ?: selectedServerId) }
            ?: servers.firstOrNull { it.id == selectedServerId }
            ?: servers.firstOrNull()
        val ruleSourcesSnapshot = ruleSources.toList()
        scope.launch {
            val result = DiagnosticsManager.run(
                context = context,
                connectionStatus = connectionStatus,
                vpnSnapshot = vpnSnapshot,
                xraySnapshot = xraySnapshot,
                server = diagnosticServer,
                ruleSources = ruleSourcesSnapshot,
                settings = appSettings,
            )
            if (runId == diagnosticRunId) {
                diagnostics = result
            }
        }
    }

    fun applyImport(preview: ImportPreview): ImportApplyResult {
        // Also while connecting: the service may already be building this node's tunnel.
        val connectedServerId = AppController.tunnelServerId()
        var applied: StateOps.ImportOutcome? = null
        // editNodes posts what the refresh cleared (dropped nodes) for the dialog;
        // outcome.reconnectServer below covers the reconnect.
        AppController.editNodes(reconnect = false, preferConnectedSelection = false) { state ->
            StateOps.applyImport(state, preview, connectedServerId, AppController.runningNodeIds()).also { applied = it }.state
        }
        warmServerSections()
        val outcome = checkNotNull(applied)
        // The import dropped the connected node and left nothing usable
        // (the app's own disconnect: lockdown mode doesn't block it).
        outcome.disconnectMessage?.let { AppController.uiHost?.disconnect(internal = true) }
        expandedGroups[preview.group.id] = true
        return ImportApplyResult(
            selectedServerChanged = outcome.selectedServerChanged,
            message = outcome.message,
            reconnectServer = outcome.reconnectServer,
        )
    }

    /** A subscription refresh: null when it no longer applies (StateOps.applySubscriptionRefresh). */
    fun applySubscriptionRefresh(
        subscriptionId: String,
        sourceUrl: String?,
        preview: ImportPreview,
        fetchStartedAtMs: Long,
    ): ImportApplyResult? {
        var applied: StateOps.ImportOutcome? = null
        AppController.editNodes(reconnect = false, preferConnectedSelection = false) { state ->
            StateOps.applySubscriptionRefresh(
                state, subscriptionId, sourceUrl, preview, fetchStartedAtMs,
                AppController.tunnelServerId(), AppController.runningNodeIds(),
            )?.also { applied = it }?.state
        }
        val outcome = applied ?: return null
        warmServerSections()
        expandedGroups[preview.group.id] = true
        outcome.disconnectMessage?.let { AppController.uiHost?.disconnect(internal = true) }
        return ImportApplyResult(
            selectedServerChanged = outcome.selectedServerChanged,
            message = outcome.message,
            reconnectServer = outcome.reconnectServer,
        )
    }

    fun openLocalNodeBuilder() {
        editingLocalNodeId = null
        localNodeCompatibilityWarning = null
        localNodeDraft = LocalNodeDraft()
        localNodeBuilderMessage = null
        navigateSecondary(AppScreen.LocalNodeBuilder)
    }

    fun openLocalNodeEditor(nodeId: String) {
        val server = servers.firstOrNull { it.id == nodeId } ?: return
        if (server.mihomoProxyJson.isNotBlank()) {
            runtimeMessage = tr("${server.protocol} 节点由兼容内核运行，暂不支持在 App 内编辑；如需修改，请删除后重新导入。", "${server.protocol} nodes run on the compatibility core and can't be edited in the app. To change one, delete it and import it again.", "Узлы ${server.protocol} работают на ядре совместимости и не редактируются в приложении. Чтобы изменить узел, удалите его и импортируйте снова.")
            return
        }
        runCatching {
            ManualNodeFactory.prefillFromServerNode(server)
        }.onSuccess { draft ->
            selectedServerId = nodeId
            editingLocalNodeId = nodeId
            localNodeCompatibilityWarning = if (ManualNodeFactory.requiresCompatibilityEditWarning(server)) {
                "旧版 Local 节点，建议谨慎编辑。"
            } else {
                null
            }
            localNodeDraft = draft
            localNodeBuilderMessage = null
            navigateSecondary(AppScreen.LocalNodeBuilder)
        }.onFailure { error ->
            runtimeMessage = error.message ?: "当前 Local 节点暂时无法编辑。"
        }
    }

    fun openNodeDetailForServer(nodeId: String?) {
        val server = servers.firstOrNull { it.id == nodeId } ?: return
        selectServerForUi(server.id)
        navigateSecondary(AppScreen.NodeDetail)
    }

    fun openPreProxyPicker(nodeId: String) {
        val server = servers.firstOrNull { it.id == nodeId } ?: return
        preProxyPickerOwnerNodeId = server.id
        nodeLinkPickerMode = NodeLinkPickerMode.PreProxy
        selectServerForUi(server.id)
        navigateSecondary(AppScreen.PreProxyNodePicker)
    }

    fun openFallbackNodePicker(nodeId: String) {
        val server = servers.firstOrNull { it.id == nodeId } ?: return
        if (!NodeLatencyTester.supportsHeartbeatFallback(server)) {
            selectServerForUi(server.id)
            runtimeMessage = NodeLatencyTester.heartbeatFallbackUnsupportedMessage(server)
            return
        }
        preProxyPickerOwnerNodeId = server.id
        nodeLinkPickerMode = NodeLinkPickerMode.Fallback
        selectServerForUi(server.id)
        navigateSecondary(AppScreen.PreProxyNodePicker)
    }

    /** [candidateId] can be linked to [owner]: any runnable node other than the owner. */
    fun isRunnableOtherNode(owner: ServerNode, candidateId: String): Boolean {
        return candidateId.trim().takeIf { it.isNotBlank() }?.let { normalizedId ->
            normalizedId != owner.id &&
                servers.any { candidate ->
                    candidate.id == normalizedId && ManualNodeFactory.isRunnable(candidate)
                }
        } == true
    }

    fun isValidLinkedNodeCandidate(owner: ServerNode, candidateId: String): Boolean {
        // The picker leaves out nodes that would close a loop or make the chain too long.
        return StateOps.isValidPreProxy(servers, owner, candidateId)
    }

    fun isValidFallbackNodeCandidate(owner: ServerNode, candidateId: String): Boolean {
        return ManualNodeFactory.isRunnable(owner) &&
            NodeLatencyTester.supportsHeartbeatFallback(owner) &&
            isRunnableOtherNode(owner, candidateId)
    }

    fun updateNodePreProxy(nodeId: String, preProxyNodeId: String) {
        val node = servers.firstOrNull { it.id == nodeId } ?: return
        // The picker only offers valid nodes; anything else clears the link.
        val target = preProxyNodeId.trim().takeIf { isValidLinkedNodeCandidate(node, it) }.orEmpty()
        var outcome: StateOps.LinkOutcome? = null
        AppController.edit { state -> StateOps.setPreProxy(state, nodeId, target).also { outcome = it }.state }
        val result = outcome ?: return
        if (!result.changed) return
        runtimeMessage = result.message
        warmServerSections()
    }

    fun updateNodeFallback(nodeId: String, fallbackNodeId: String) {
        val node = servers.firstOrNull { it.id == nodeId } ?: return
        val target = fallbackNodeId.trim().takeIf { isValidFallbackNodeCandidate(node, it) }.orEmpty()
        var outcome: StateOps.LinkOutcome? = null
        AppController.edit { state -> StateOps.setFallback(state, nodeId, target).also { outcome = it }.state }
        val result = outcome ?: return
        if (result.changed) warmServerSections()
        (result.error ?: result.message)?.let { runtimeMessage = it }
    }

    fun fallbackNodeFor(server: ServerNode?): ServerNode? {
        val source = server ?: return null
        val fallbackId = source.fallbackNodeId.trim().takeIf { it.isNotBlank() } ?: return null
        if (!NodeLatencyTester.supportsHeartbeatFallback(source)) return null
        if (source.id == lastFallbackTargetServerId) return null
        return servers.firstOrNull { candidate ->
            candidate.id == fallbackId &&
                candidate.id != source.id &&
                ManualNodeFactory.isRunnable(candidate)
        }
    }

    fun triggerFallbackReconnect(
        source: ServerNode,
        fallback: ServerNode,
        reason: String,
        disconnectFirst: Boolean,
    ) {
        val message = tr("$reason，正在切换到备用节点 ${fallback.name}…", "$reason. Switching to fallback node ${fallback.name}…", "$reason. Переключение на резервный узел ${fallback.name}…")
        AppLogManager.append(
            context,
            "FALLBACK",
            "节点 ${source.name} 触发备用切换：${fallback.name}，原因：$reason",
        )
        lastFallbackTargetServerId = fallback.id
        selectedServerId = fallback.id
        scheduleBlockingReconnect(
            server = fallback,
            message = message,
            disconnectFirst = disconnectFirst,
        )
    }

    fun saveLocalNodeDraft() {
        runCatching {
            ManualNodeFactory.buildServerNode(localNodeDraft)
        }.onSuccess { node ->
            localNodeBuilderMessage = null
            val description = "手动编辑的 ${localNodeDraft.protocol.displayName} Local 节点"
            AppController.edit { StateOps.saveLocalNode(it, node, editingLocalNodeId, description) }
            editingLocalNodeId = null
            localNodeCompatibilityWarning = null
            expandedGroups[ImportParser.LOCAL_GROUP_ID] = true
            warmServerSections()
            goToMain(MainTab.Servers)
        }.onFailure { error ->
            localNodeBuilderMessage = error.message ?: if (editingLocalNodeId != null) {
                "保存节点失败，请检查必填项。"
            } else {
                "新建节点失败，请检查必填项。"
            }
        }
    }

    fun removeServerNode(nodeId: String) {
        AppController.removeNodes { StateOps.removeNode(it, nodeId) } ?: return
        warmServerSections()
        if (screen == AppScreen.NodeDetail) {
            goToMain(MainTab.Servers)
        }
    }

    /**
     * Fetches a subscription again, from Subscriptions or a group's menu on the
     * node list. The result shows in Subscriptions' message, and as a toast
     * when started anywhere else (where that message isn't seen).
     */
    fun refreshSubscription(subscriptionId: String) {
        val fromSubscriptions = screen == AppScreen.Subscriptions
        fun report(message: String) {
            subscriptionMessage = message
            if (!fromSubscriptions) Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
            val index = subscriptions.indexOfFirst { it.id == subscriptionId }
            if (index < 0 || subscriptionRefreshInFlight[subscriptionId] == true) return
            val subscription = subscriptions[index]
            if (!subscription.autoUpdate || subscription.sourceUrl.isNullOrBlank()) {
                report(if (subscription.sourceUrl.isNullOrBlank()) {
                    tr("${subscription.name} 来自文件导入，没有可刷新的订阅 URL，请重新导入文件。", "${subscription.name} was imported from a file and has no URL to refresh. Import the file again.", "${subscription.name} импортирована из файла, URL для обновления нет. Импортируйте файл снова.")
                } else {
                    tr("${subscription.name} 是快照，不参与刷新。可在“订阅管理”里点“恢复刷新”重新开启。", "${subscription.name} is a snapshot and isn't refreshed. Tap “Resume refresh” in Subscriptions to turn refreshing back on.", "${subscription.name} — снимок и не обновляется. Нажмите «Возобновить обновление» в подписках, чтобы включить обновление снова.")
                })
                return
            }
            subscriptionRefreshInFlight[subscriptionId] = true
            val previousStatus = subscription.status
            AppController.edit { StateOps.setSubscriptionStatus(it, subscriptionId, "刷新中") }
            val sourceUrl = subscription.sourceUrl
            val fetchStartedAtMs = System.currentTimeMillis()
            scope.launch {
                runCatching {
                    ImportParser.buildPreview(sourceUrl)
                }.onSuccess { preview ->
                    val applyResult = applySubscriptionRefresh(subscriptionId, sourceUrl, preview, fetchStartedAtMs)
                    if (applyResult == null) {
                        // Deleted, re-pointed or refreshed again while downloading:
                        // nothing applied. Don't leave "刷新中" behind.
                        AppController.edit { StateOps.endDroppedSubscriptionRefresh(it, subscriptionId, previousStatus) }
                        report(tr(
                            "${subscription.name} 在刷新期间已修改、删除或已被更新的刷新覆盖，本次结果未保存。",
                            "${subscription.name} was changed, deleted or refreshed again while refreshing; this result wasn't saved.",
                            "${subscription.name} изменена, удалена или обновлена повторно во время обновления; результат не сохранён.",
                        ))
                        subscriptionRefreshInFlight.remove(subscriptionId)
                        return@launch
                    }
                    report(applyResult.message
                        ?: tr("${preview.group.name} 刷新完成，共同步 ${preview.nodes.count { !it.hiddenUnsupported }} 个节点。", "${preview.group.name} refreshed: ${preview.nodes.count { !it.hiddenUnsupported }} nodes synced.", "${preview.group.name}: обновлено, синхронизировано узлов: ${preview.nodes.count { !it.hiddenUnsupported }}."))
                    if (applyResult.selectedServerChanged) {
                        goToMain(MainTab.Servers)
                    }
                    applyResult.reconnectServer?.let { reconnectServer ->
                        reconnectVpnForSettingsChange(
                            server = reconnectServer,
                            message = "订阅已刷新，正在重新连接当前线路…",
                        )
                    }
                }.onFailure { error ->
                    AppController.edit {
                        StateOps.markSubscriptionRefreshFailed(it, subscriptionId, sourceUrl, fetchStartedAtMs)
                            ?: StateOps.endDroppedSubscriptionRefresh(it, subscriptionId, previousStatus)
                    }
                    report((error.message ?: tr("订阅刷新失败。", "Subscription refresh failed.", "Не удалось обновить подписку.")) +
                        tr(" 原有节点已保留。", " Your existing nodes were kept.", " Прежние узлы сохранены."))
                }
                subscriptionRefreshInFlight.remove(subscriptionId)
            }

    }

    fun removeSubscriptionGroup(groupId: String) {
        AppController.removeNodes { StateOps.removeSubscriptionGroup(it, groupId) } ?: return
        warmServerSections()
        expandedGroups.remove(groupId)
        if (screen == AppScreen.Subscriptions || screen == AppScreen.NodeDetail) {
            goToMain(MainTab.Servers)
        }
    }

    fun replaceRuleSource(updated: RuleSourceItem) {
        AppController.edit { StateOps.upsertRuleSource(it, updated) }
        selectedRuleSourceId = updated.id
    }

    fun refreshRuleSource(sourceId: String, openDetailAfter: Boolean = false) {
        val source = ruleSources.firstOrNull { it.id == sourceId } ?: return
        if (ruleUpdateInFlight[sourceId] == true) return
        ruleUpdateInFlight[sourceId] = true
        replaceRuleSource(source.copy(status = RuleSourceStatus.Updating))
        if (openDetailAfter) {
            navigateSecondary(AppScreen.RuleSourceDetail)
        }
        scope.launch {
            // An edit saved while this refresh ran asked for its own refresh,
            // which the in-flight guard above turned away: run it afterwards.
            var refreshEditedVersion = false
            try {
                // Committed only if the source wasn't deleted, edited or refreshed
                // again meanwhile; its on/off switch stays as it is now.
                val commit = AppController.refreshRuleSourceAndCommit(source, expected = source)
                val result = commit.result
                if (commit.stored == null) {
                    val current = AppController.current().ruleSources.firstOrNull { it.id == sourceId }
                    refreshEditedVersion = current != null && current.status == RuleSourceStatus.Updating &&
                        RuleSourceManager.definitionKey(current) != RuleSourceManager.definitionKey(source)
                }
                ruleMessage = when {
                    refreshEditedVersion -> tr(
                        "${RuleSourceManager.displayName(source)} 在更新期间已修改，正在按新内容更新…",
                        "${RuleSourceManager.displayName(source)} was changed while updating; updating the new version…",
                        "${RuleSourceManager.displayName(source)} изменён во время обновления; обновляется новая версия…",
                    )
                    commit.stored == null -> tr(
                        "${RuleSourceManager.displayName(source)} 在更新期间已修改或删除，本次结果未保存。",
                        "${RuleSourceManager.displayName(source)} was changed or deleted while updating; this result wasn't saved.",
                        "${RuleSourceManager.displayName(source)} изменён или удалён во время обновления; результат не сохранён.",
                    )
                    result != null -> tr("${RuleSourceManager.displayName(result.source)} 已更新，转换 ${result.compiled.convertedRules} 条。", "${RuleSourceManager.displayName(result.source)} updated, ${result.compiled.convertedRules} rules converted.", "${RuleSourceManager.displayName(result.source)}: обновлено, преобразовано правил: ${result.compiled.convertedRules}.")
                    else -> commit.error?.message ?: "规则更新失败。"
                }
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                // Saving the compiled list failed (disk full …): nothing was changed.
                AppLogManager.append(context, "RULES", "规则保存失败：${source.name}", error)
                ruleMessage = error.message ?: "规则更新失败。"
            } finally {
                ruleUpdateInFlight.remove(sourceId)
            }
            if (refreshEditedVersion) refreshRuleSource(sourceId)
        }
    }

    fun refreshGeoData() {
        if (geoDataUpdating) return
        geoDataUpdating = true
        geoDataSnapshot = geoDataSnapshot.copy(status = GeoDataStatus.Updating, lastError = null)
        scope.launch {
            runCatching {
                GeoDataManager.refresh(context)
            }.onSuccess { snapshot ->
                geoDataSnapshot = snapshot
                geoDataUpdatedNotice = true
            }.onFailure { error ->
                geoDataSnapshot = geoDataSnapshot.copy(
                    status = GeoDataStatus.Failed,
                    lastError = error.message ?: "Geo 数据更新失败。",
                )
                // The error shows in the Geo line itself (snapshot.lastError).
            }
            geoDataUpdating = false
        }
    }

    fun syncAllResources() {
        if (syncInFlight) return
        syncInFlight = true
        settingsMessage = "已开始后台同步订阅、规则和 Geo 资源。"
        scope.launch {
            try {
                val report = BackgroundSyncManager.syncAll(context, currentPersistedState())
                // Merged into the state as it is now (changes made during the
                // sync are kept). Reconnects (or disconnects) when the refresh
                // dropped the connected node or one the tunnel uses, and posts
                // what it cleared. A rule cache that can't be written (disk
                // full …) marks only that source as failed.
                AppController.editNodes(reconnect = true) { state ->
                    report.applyTo(state) { source, compiled -> RuleSourceManager.commitCompiled(context, source, compiled) }
                }
                warmServerSections()
                geoDataSnapshot = report.geoDataSnapshot
                settingsMessage = report.summary
                ruleMessage = report.summary
                subscriptionMessage = report.summary
                if (appSettings.showUpdateNotifications) {
                    SyncNotifications.showSyncCompleted(context, report.summary)
                }
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                settingsMessage = error.message ?: "后台同步失败。"
                AppLogManager.append(context, "SYNC", "手动同步失败", error)
            } finally {
                syncInFlight = false
            }
        }
    }

    fun applyUpdateCheckResult(
        info: com.mallocgfw.app.update.AppUpdateInfo,
        promptIfAvailable: Boolean,
        promptIfLatest: Boolean = false,
    ) {
        val currentCode = AppUpdateManager.currentVersionCode(context)
        val currentName = AppUpdateManager.currentVersionName(context)
        if (info.isNewerThan(currentCode, currentName)) {
            updateState = AppUpdateUiState(
                status = AppUpdateStatus.Available,
                info = info,
                message = tr("发现新版本 ${info.versionName}。", "New version ${info.versionName} available.", "Доступна новая версия ${info.versionName}."),
            )
            if (promptIfAvailable) {
                showUpdatePrompt = true
            }
        } else {
            updateState = AppUpdateUiState(
                status = AppUpdateStatus.Latest,
                info = info,
                message = "当前为最新版。",
            )
            if (promptIfLatest) {
                showLatestVersionDialog = true
            }
        }
    }

    fun checkForUpdates(
        promptIfAvailable: Boolean = false,
        promptIfLatest: Boolean = false,
    ) {
        if (updateState.status == AppUpdateStatus.Checking ||
            updateState.status == AppUpdateStatus.Downloading
        ) {
            return
        }
        updateState = updateState.copy(
            status = AppUpdateStatus.Checking,
            message = "正在检查 GitHub Release…",
            downloadedApkPath = null,
            downloadedBytes = 0L,
            totalBytes = 0L,
        )
        scope.launch {
            runCatching {
                AppUpdateManager.checkLatest()
            }.onSuccess { info ->
                applyUpdateCheckResult(info, promptIfAvailable, promptIfLatest)
            }.onFailure { error ->
                updateState = AppUpdateUiState(
                    status = AppUpdateStatus.Failed,
                    info = updateState.info,
                    message = error.message ?: "检查更新失败。",
                )
            }
        }
    }

    fun openUpdateScreen() {
        navigateSecondary(AppScreen.Update)
        if (updateState.status in setOf(
                AppUpdateStatus.Idle,
                AppUpdateStatus.Latest,
                AppUpdateStatus.Failed,
            )
        ) {
            checkForUpdates()
        }
    }

    fun downloadUpdateApk() {
        val info = updateState.info ?: return
        if (updateState.status == AppUpdateStatus.Downloading) return

        updateState = updateState.copy(
            status = AppUpdateStatus.Downloading,
            message = tr("正在从 GitHub 下载 ${info.apkName}…", "Downloading ${info.apkName} from GitHub…", "Загрузка ${info.apkName} с GitHub…"),
            downloadedApkPath = null,
            downloadedBytes = 0L,
            totalBytes = info.apkSizeBytes,
        )
        scope.launch {
            runCatching {
                AppUpdateManager.downloadApk(context, info) { downloadedBytes, totalBytes ->
                    if (updateState.status == AppUpdateStatus.Downloading) {
                        updateState = updateState.copy(
                            downloadedBytes = downloadedBytes,
                            totalBytes = totalBytes.takeIf { it > 0L } ?: info.apkSizeBytes,
                        )
                    }
                }
            }.onSuccess { file ->
                updateState = AppUpdateUiState(
                    status = AppUpdateStatus.Downloaded,
                    info = info,
                    message = "安装包下载完成，点击“安装”继续升级。",
                    downloadedApkPath = file.absolutePath,
                    downloadedBytes = file.length(),
                    totalBytes = file.length(),
                )
            }.onFailure { error ->
                updateState = AppUpdateUiState(
                    status = AppUpdateStatus.Available,
                    info = info,
                    message = error.message ?: "安装包下载失败，请稍后重试。",
                    totalBytes = info.apkSizeBytes,
                )
                AppLogManager.append(context, "UPDATE", "下载更新失败", error)
            }
        }
    }

    fun installDownloadedUpdate() {
        val file = AppUpdateManager.downloadedFile(updateState.downloadedApkPath)
        if (file == null) {
            updateState = updateState.copy(message = "安装包不存在，请重新下载。")
            return
        }
        val message = runCatching {
            AppUpdateManager.installDownloadedApk(context, file)
        }.getOrElse { error ->
            error.message ?: "无法打开系统安装器。"
        }
        if (!message.isNullOrBlank()) {
            updateState = updateState.copy(message = message)
        }
    }

    fun updateDnsSettings(
        dnsMode: AppDnsMode,
        customDnsValue: String,
    ) {
        val normalizedCustomValue = com.mallocgfw.app.model.DnsInput.normalize(customDnsValue)
        if (AppController.edit { StateOps.setDns(it, dnsMode, normalizedCustomValue) } == null) {
            settingsMessage = "请输入自定义 DNS 地址。"
            return
        }
        settingsMessage = when (dnsMode) {
            AppDnsMode.System -> "DNS 已切换为系统解析。"
            AppDnsMode.Remote -> "DNS 已切换为远端 1.1.1.1。"
            AppDnsMode.Custom -> tr("DNS 已更新为 $normalizedCustomValue。", "DNS set to $normalizedCustomValue.", "DNS изменён на $normalizedCustomValue.")
        }
        // Like MTU: the tunnel picks up DNS only when it starts.
        val activeServer = resolveServerForSettingsReconnect()
        if (connectionStatus == ConnectionStatus.Connected && activeServer != null) {
            reconnectVpnForSettingsChange(
                server = activeServer,
                message = tr("DNS 已更新，正在重连 VPN…", "DNS updated. Reconnecting VPN…", "DNS обновлён. Переподключение VPN…"),
            )
        }
    }

    fun updateVpnMtu(mtu: Int) {
        val normalizedMtu = normalizedAppVpnMtu(mtu)
        if (normalizedMtu == appSettings.vpnMtu) {
            settingsMessage = tr("VPN MTU 已经是 $normalizedMtu。", "VPN MTU is already $normalizedMtu.", "VPN MTU уже равен $normalizedMtu.")
            return
        }
        AppController.edit { StateOps.setMtu(it, normalizedMtu) }
        val activeServer = resolveServerForSettingsReconnect()
        if (connectionStatus == ConnectionStatus.Connected && activeServer != null) {
            settingsMessage = tr("VPN MTU 已设置为 $normalizedMtu，正在重连以生效。", "VPN MTU set to $normalizedMtu. Reconnecting to apply it.", "VPN MTU установлен на $normalizedMtu. Переподключение для применения.")
            reconnectVpnForSettingsChange(
                server = activeServer,
                message = tr("VPN MTU 已设置为 $normalizedMtu，正在重连 VPN…", "VPN MTU set to $normalizedMtu. Reconnecting VPN…", "VPN MTU установлен на $normalizedMtu. Переподключение VPN…"),
            )
        } else {
            settingsMessage = tr("VPN MTU 已设置为 $normalizedMtu，下次连接生效。", "VPN MTU set to $normalizedMtu. Takes effect on the next connection.", "VPN MTU установлен на $normalizedMtu. Вступит в силу при следующем подключении.")
        }
    }

    fun updateProxyQuic(enabled: Boolean) {
        if (enabled == appSettings.proxyQuicEnabled) return
        AppController.edit { StateOps.setProxyQuic(it, enabled) }
        val state = if (enabled) {
            tr("已允许 QUIC 走代理", "QUIC through the proxy is on", "QUIC через прокси включён")
        } else {
            tr("国外 QUIC 已改用 TCP", "Foreign QUIC now falls back to TCP", "Зарубежный QUIC теперь переходит на TCP")
        }
        val activeServer = resolveServerForSettingsReconnect()
        if (connectionStatus == ConnectionStatus.Connected && activeServer != null) {
            settingsMessage = tr("$state，正在重连以生效。", "$state. Reconnecting to apply it.", "$state. Переподключение для применения.")
            reconnectVpnForSettingsChange(
                server = activeServer,
                message = tr("$state，正在重连 VPN…", "$state. Reconnecting VPN…", "$state. Переподключение VPN…"),
            )
        } else {
            settingsMessage = tr("$state，下次连接生效。", "$state. Takes effect on the next connection.", "$state. Вступит в силу при следующем подключении.")
        }
    }

    /** Where unmatched traffic goes in rule mode; reconnects a running VPN so it applies. */
    fun updateFallbackDirect(direct: Boolean) {
        if (direct == appSettings.fallbackDirect) return
        AppController.edit { StateOps.setFallbackDirect(it, direct) }
        val state = if (direct) {
            tr("其余流量已改为直连", "Everything else now goes direct", "Остальной трафик теперь напрямую")
        } else {
            tr("其余流量已改为走代理", "Everything else now uses the proxy", "Остальной трафик теперь через прокси")
        }
        val activeServer = resolveServerForSettingsReconnect()
        if (connectionStatus == ConnectionStatus.Connected && activeServer != null) {
            reconnectVpnForSettingsChange(
                server = activeServer,
                message = tr("$state，正在重连 VPN…", "$state. Reconnecting VPN…", "$state. Переподключение VPN…"),
            )
        }
    }

    fun openLogViewer() {
        logViewerText = AppLogManager.readRecentLogs(context)
        navigateSecondary(AppScreen.LogViewer)
    }

    fun importScannedCode(rawValue: String) {
        val scanned = rawValue.trim()
        importInput = ""
        if (scanned.isBlank()) {
            runtimeMessage = "二维码里没有可导入的链接。"
            return
        }
        scope.launch {
            runCatching {
                ImportParser.buildPreview(scanned)
            }.onSuccess { preview ->
                pendingImport = preview
                navigateSecondary(AppScreen.ConfirmImport)
            }.onFailure { error ->
                runtimeMessage = error.message ?: "二维码内容无法识别为订阅或节点链接。"
                AppLogManager.append(context, "SCAN", "二维码导入失败", error)
            }
        }
    }

    /** A "one-tap import" link from a subscription page: parsed, then shown for confirmation. */
    fun importFromLink(link: ImportLinks.Request) {
        appSettings = appSettings.copy(onboardingCompleted = true)
        goToMain(MainTab.Import)
        importInput = link.url
        scope.launch {
            importInFlight = true
            importError = null
            pendingImport = null
            runCatching { ImportParser.withDisplayName(ImportParser.buildPreview(link.url), link.name) }
                .onSuccess {
                    pendingImport = it
                    importInput = ""
                    navigateSecondary(AppScreen.ConfirmImport)
                }
                // The link stays in the box so it can be checked or tried again.
                .onFailure { importError = it.message ?: tr("导入失败，请检查链接格式。", "Import failed. Check the link format.", "Импорт не удался. Проверьте формат ссылки.") }
            importInFlight = false
        }
    }

    fun scanSubscriptionQr() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            navigateSecondary(AppScreen.QrScanner)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    /** After saving a custom rule: the custom rules list, with Rules underneath. */
    fun showCustomRulesAfterSave() {
        goToMain(MainTab.Rules)
        navigateSecondary(AppScreen.CustomRules)
    }

    fun addRuleSource(name: String, url: String, type: RuleSourceType, policy: RuleTargetPolicy = RuleTargetPolicy.Proxy) {
        val draft = RuleSourceManager.createDraft(name = name, url = url, requestedType = type, policy = policy)
        replaceRuleSource(draft.copy(status = RuleSourceStatus.Updating))
        showCustomRulesAfterSave()
        refreshRuleSource(draft.id)
    }

    fun addTextRuleSource(name: String, text: String, type: RuleSourceType) {
        val draft = RuleSourceManager.createTextDraft(name = name, text = text, requestedType = type)
        replaceRuleSource(draft.copy(status = RuleSourceStatus.Updating))
        showCustomRulesAfterSave()
        refreshRuleSource(draft.id)
    }

    fun saveRuleSourceEdits(
        editingSourceId: String?,
        name: String,
        content: String,
        type: RuleSourceType,
        sourceKind: RuleSourceKind,
        policy: RuleTargetPolicy = RuleTargetPolicy.Proxy,
    ) {
        if (editingSourceId == RuleSourceManager.TOP_RULE_ID && ruleSources.none { it.id == editingSourceId }) {
            val draft = RuleSourceManager.createTopRuleDraft(content, type)
            replaceRuleSource(draft.copy(status = RuleSourceStatus.Updating))
            goToMain(MainTab.Rules)
            refreshRuleSource(draft.id)
            return
        }
        if (editingSourceId.isNullOrBlank() || ruleSources.none { it.id == editingSourceId }) {
            if (sourceKind == RuleSourceKind.LocalText) {
                addTextRuleSource(name, content, type)
            } else {
                addRuleSource(name, content, type, policy)
            }
            return
        }
        val index = ruleSources.indexOfFirst { it.id == editingSourceId }
        val current = ruleSources[index]
        val updated = current.copy(
            name = name.ifBlank { current.name },
            url = if (sourceKind == RuleSourceKind.LocalText) current.url.ifBlank { "local://manual-rule" } else content.trim(),
            content = if (sourceKind == RuleSourceKind.LocalText) content else "",
            type = type,
            sourceKind = sourceKind,
            policy = if (sourceKind == RuleSourceKind.RemoteUrl) policy else current.policy,
            status = RuleSourceStatus.Updating,
            lastError = null,
        )
        replaceRuleSource(updated)
        if (RuleSourceManager.isTopRule(updated) || updated.systemDefault) goToMain(MainTab.Rules) else showCustomRulesAfterSave()
        refreshRuleSource(updated.id)
    }

    fun toggleRuleSourceEnabled(sourceId: String) {
        val current = ruleSources.firstOrNull { it.id == sourceId } ?: return
        val enabled = !current.enabled
        // The top-priority list's stored name is Chinese; say it in the UI language.
        val name = if (RuleSourceManager.isTopRule(current)) {
            tr("最高优先级规则", "Top-priority rules", "Правила высшего приоритета")
        } else {
            current.name
        }
        AppController.edit { StateOps.setRuleSourceEnabled(it, sourceId, enabled) }
        // A built-in or added source that was never downloaded has no rules yet.
        if (
            enabled && current.status != RuleSourceStatus.Ready && current.sourceKind == RuleSourceKind.RemoteUrl &&
            !RuleSourceManager.usesGeoData(current, appSettings.geoRoutingRegion)
        ) {
            refreshRuleSource(sourceId)
        }
        ruleMessage = if (enabled) {
            tr("$name 已启用。重新开关代理后生效。", "$name enabled. Takes effect after turning the proxy off and on.", "$name: включено. Вступит в силу после перезапуска прокси.")
        } else {
            tr("$name 已停用。重新开关代理后生效。", "$name disabled. Takes effect after turning the proxy off and on.", "$name: отключено. Вступит в силу после перезапуска прокси.")
        }
    }

    fun deleteRuleSource(sourceId: String) {
        val source = ruleSources.firstOrNull { it.id == sourceId } ?: return
        RuleSourceManager.deleteSource(context, source)
        AppController.edit { StateOps.removeRuleSource(it, sourceId) }
        if (selectedRuleSourceId == sourceId && !source.systemDefault) {
            selectedRuleSourceId = ruleSources.firstOrNull()?.id.orEmpty()
        }
        ruleMessage = tr("${RuleSourceManager.displayName(source)} 已移除。", "${RuleSourceManager.displayName(source)} removed.", "${RuleSourceManager.displayName(source)}: удалено.")
    }

    fun toggleCore(server: ServerNode?, navigateHomeAfterStart: Boolean = false) {
        when (connectionStatus) {
            ConnectionStatus.Disconnected -> {
                manualDisconnectRequested = false
                requestVpnConnection(server, navigateHomeAfterStart)
            }

            ConnectionStatus.Connected -> {
                if (VpnServiceController.manualDisconnectBlocked()) {
                    // The home screen shows no runtime message: say it where it's seen.
                    val message = VpnServiceController.lockdownDisconnectMessage()
                    runtimeMessage = message
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    return
                }
                scope.launch {
                    manualDisconnectRequested = true
                    lastRequestedConnectionServerId = null
                    lastFallbackTargetServerId = null
                    appSettings = appSettings.copy(resumeConnectionOnLaunch = false)
                    disconnectInFlight = true
                    connectionStatus = ConnectionStatus.Disconnecting
                    runtimeMessage = "正在断开 VPN…"
                    VpnServiceController.disconnect(context)
                }
            }

            ConnectionStatus.Connecting,
            ConnectionStatus.Disconnecting -> Unit
        }
    }

    fun connectOrSwitchServer(server: ServerNode?, navigateHomeAfterStart: Boolean = false) {
        if (server == null) {
            runtimeMessage = "请先导入并选择一个节点。"
            goToMain(MainTab.Import)
            return
        }
        if (connectionStatus != ConnectionStatus.Connected || !VpnServiceController.isRunning()) {
            manualDisconnectRequested = false
            requestVpnConnection(server, navigateHomeAfterStart)
            return
        }
        val activeServerId = vpnSnapshot.activeServerId
        if (activeServerId == server.id) {
            runtimeMessage = tr("${server.name} 已经是当前线路。", "${server.name} is already the current node.", "${server.name} уже выбран.")
            if (navigateHomeAfterStart) {
                goToMain(MainTab.Home)
            }
            return
        }
        selectedServerId = server.id
        if (navigateHomeAfterStart) {
            goToMain(MainTab.Home)
        }
        reconnectVpnForSettingsChange(
            server = server,
            message = tr("正在切换到 ${server.name}，将重新连接 VPN 以应用新线路…", "Switching to ${server.name}; reconnecting VPN to apply the new node…", "Переключение на ${server.name}: VPN переподключится для применения нового узла…"),
        )
    }

    fun testNodeDownload(nodeId: String) {
        val server = servers.firstOrNull { it.id == nodeId } ?: return
        if (downloadTestInFlight[nodeId] == true) return
        if (!NodeSpeedTester.supports(context, server)) {
            runtimeMessage = NodeSpeedTester.unsupportedMessage()
            Toast.makeText(context, NodeSpeedTester.unsupportedMessage(), Toast.LENGTH_SHORT).show()
            return
        }
        downloadTestInFlight[nodeId] = true
        runtimeMessage = tr("正在测 ${server.name} 的下载速度…", "Testing the download speed of ${server.name}…", "Проверка загрузки ${server.name}…")
        scope.launch {
            val result = runCatching { NodeSpeedTester.measure(context, server, appSettings) }
            if (result.exceptionOrNull() is kotlinx.coroutines.CancellationException) {
                downloadTestInFlight.remove(nodeId)
                return@launch
            }
            AppController.edit { StateOps.setNodeDownload(it, nodeId, result.getOrNull()) }
            result.onSuccess { speed ->
                AppLogManager.append(context, "SPEED", "下载测速：${server.name} -> ${formatRate(speed)}")
                runtimeMessage = tr("${server.name} 下载速度 ${formatRate(speed)}", "${server.name}: ${formatRate(speed)}", "${server.name}: ${formatRate(speed)}")
            }.onFailure { error ->
                AppLogManager.append(context, "SPEED", "下载测速失败：${server.name}", error)
                runtimeMessage = error.message ?: tr("下载测速失败。", "Download test failed.", "Проверка загрузки не удалась.")
            }
            downloadTestInFlight.remove(nodeId)
            warmServerSections()
        }
    }

    fun testGroupDownload(groupId: String, nodeIds: List<String>) {
        if (downloadGroupJob?.isActive == true) {
            Toast.makeText(context, tr("已经有分组在测速，请等它完成或先停止。", "Another group is being tested; wait or stop it first.", "Уже идёт проверка другой группы; дождитесь или остановите её."), Toast.LENGTH_SHORT).show()
            return
        }
        val targets = nodeIds.mapNotNull { id -> servers.firstOrNull { it.id == id } }
        val supported = targets.filter { NodeSpeedTester.supports(context, it) }
        if (supported.isEmpty()) {
            Toast.makeText(context, NodeSpeedTester.unsupportedMessage(), Toast.LENGTH_SHORT).show()
            return
        }
        downloadGroupId = groupId
        downloadGroupJob = scope.launch {
            var fastest: Pair<ServerNode, Long>? = null
            var tested = 0
            try {
                supported.forEachIndexed { index, node ->
                    downloadGroupProgress = "${index + 1}/${supported.size}"
                    downloadTestInFlight[node.id] = true
                    val result = runCatching { NodeSpeedTester.measure(context, node, appSettings) }
                    result.exceptionOrNull()?.let { if (it is kotlinx.coroutines.CancellationException) throw it }
                    AppController.edit { StateOps.setNodeDownload(it, node.id, result.getOrNull()) }
                    result.getOrNull()?.let { speed -> if (speed > (fastest?.second ?: 0L)) fastest = node to speed }
                    tested++
                    downloadTestInFlight.remove(node.id)
                    warmServerSections()
                }
                val skipped = targets.size - supported.size
                val best = fastest
                val message = buildString {
                    append(tr("下载测速完成：$tested 个", "Download test done: $tested nodes", "Проверка завершена: $tested"))
                    if (best != null) append(tr("，最快 ${best.first.name}（${formatRate(best.second)}）", "; fastest ${best.first.name} (${formatRate(best.second)})", "; быстрее всех ${best.first.name} (${formatRate(best.second)})"))
                    if (skipped > 0) append(tr("，跳过 $skipped 个不支持的节点", "; $skipped unsupported skipped", "; пропущено неподдерживаемых: $skipped"))
                }
                runtimeMessage = message
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            } finally {
                supported.forEach { downloadTestInFlight.remove(it.id) }
                downloadGroupId = null
                downloadGroupProgress = null
                downloadGroupJob = null
                warmServerSections()
            }
        }
    }

    fun stopGroupDownload() {
        downloadGroupJob?.cancel()
    }

    fun updateAutoSelect(next: com.mallocgfw.app.model.AutoSelectSettings) {
        AppController.edit { StateOps.setAutoSelect(it, next) }
    }

    fun toggleAutoSelect() {
        val current = appSettings.autoSelect
        if (current.enabled) {
            updateAutoSelect(current.copy(enabled = false))
            Toast.makeText(context, tr("已关闭自动选择节点", "Auto-select is off", "Автовыбор выключен"), Toast.LENGTH_SHORT).show()
            return
        }
        val inUse = servers.firstOrNull { it.id == (vpnSnapshot.activeServerId ?: selectedServerId) }
        // "Stay in the current country" locks onto the node in use now.
        val reset = if (current.regionMode == com.mallocgfw.app.model.AutoRegionMode.KeepCurrent) current.copy(lockedRegion = "") else current
        updateAutoSelect(AutoSelectRunner.withLockedRegion(reset.copy(enabled = true), inUse))
        val connected = connectionStatus == ConnectionStatus.Connected
        Toast.makeText(
            context,
            if (connected) tr("已开启自动选择节点，正在检测…", "Auto-select is on; checking…", "Автовыбор включён; проверка…")
            else tr("已开启自动选择节点，连接 VPN 后开始工作", "Auto-select is on; it works once the VPN is connected", "Автовыбор включён; заработает после подключения VPN"),
            Toast.LENGTH_SHORT,
        ).show()
    }

    fun autoSelectCheckNow() {
        if (connectionStatus == ConnectionStatus.Connected && VpnServiceController.isRunning()) {
            AutoSelectRunner.requestCheck()
            return
        }
        // Not connected: check and pick, so the next connection starts on it.
        scope.launch {
            val decision = runCatching {
                AutoSelectRunner.evaluate(context, selectedServerId, initial = true, lastSwitchAtMs = 0L)
            }.getOrNull()
            if (decision is com.mallocgfw.app.model.AutoSelectEngine.Decision.Switch) {
                selectedServerId = decision.target.id
                warmServerSections()
            }
        }
    }

    /** Choosing a node by hand means the user wants that node: automatic selection stops. */
    fun stopAutoSelectForManualChoice(nodeId: String?) {
        if (!appSettings.autoSelect.enabled || nodeId == null) return
        if (nodeId == (vpnSnapshot.activeServerId ?: selectedServerId)) return
        updateAutoSelect(appSettings.autoSelect.copy(enabled = false))
        Toast.makeText(context, tr("你手动选了节点，已关闭自动选择", "You picked a node, so auto-select is off", "Узел выбран вручную — автовыбор выключен"), Toast.LENGTH_SHORT).show()
    }

    fun testServerLatency(nodeId: String) {
        val index = servers.indexOfFirst { it.id == nodeId }
        if (index < 0) return
        if (latencyTestInFlight[nodeId] == true) {
            val server = servers[index]
            runtimeMessage = tr("节点 ${server.name} 正在检测中，请稍候。", "Node ${server.name} is being tested. Please wait.", "Узел ${server.name} проверяется, подождите.")
            return
        }
        val server = servers[index]
        if (NodeLatencyTester.requiresDisconnectToTest(context, server)) {
            runtimeMessage = tr("当前已连接 VPN，这类 ${server.protocol} 节点请先断开当前连接后再检测。", "VPN is connected. Disconnect first to test this ${server.protocol} node.", "VPN подключён. Чтобы проверить этот узел ${server.protocol}, сначала отключитесь.")
            AppLogManager.append(
                context,
                "LATENCY",
                "跳过检测：${server.name} 使用 ${server.protocol}/${server.transport}，当前 VPN 已连接",
            )
            return
        }
        latencyTestInFlight[nodeId] = true
        runtimeMessage = tr("正在检测节点 ${server.name}…", "Testing node ${server.name}…", "Проверка узла ${server.name}…")
        AppLogManager.append(context, "LATENCY", "开始检测节点：${server.name} (${server.address}:${server.port})")
        scope.launch {
            var latencyStateChanged = false
            runCatching { NodeLatencyTester.measure(context, server) }
                .onSuccess { latency ->
                    val before = servers.firstOrNull { it.id == nodeId }
                    AppController.edit { StateOps.setNodeLatency(it, nodeId, latency) }
                    if (before != null && before != servers.firstOrNull { it.id == nodeId }) latencyStateChanged = true
                    AppLogManager.append(context, "LATENCY", "节点检测成功：${server.name} -> ${latency} ms")
                    runtimeMessage = tr("节点 ${server.name} 检测完成，延迟 ${latency} ms。", "Node ${server.name} tested: ${latency} ms.", "Узел ${server.name} проверен: ${latency} мс.")
                }
                .onFailure { error ->
                    val before = servers.firstOrNull { it.id == nodeId }
                    AppController.edit { StateOps.setNodeLatency(it, nodeId, null) }
                    if (before != null && before != servers.firstOrNull { it.id == nodeId }) latencyStateChanged = true
                    val latestIndex = servers.indexOfFirst { it.id == nodeId }
                    AppLogManager.append(context, "LATENCY", "节点检测失败：${server.name}", error)
                    runtimeMessage = tr("节点 ${server.name} 检测失败：${error.message ?: "请稍后重试。"}", "Node ${server.name} test failed: ${error.message ?: "Try again later."}", "Не удалось проверить узел ${server.name}: ${error.message ?: "Повторите попытку позже."}")
                    val latestServer = latestIndex.takeIf { it >= 0 }?.let { servers[it] }
                    val fallbackServer = latestServer
                        ?.takeIf {
                            connectionStatus == ConnectionStatus.Connected &&
                                vpnSnapshot.activeServerId == it.id &&
                                !blockingReconnectInFlight &&
                                pendingReconnectServerId.isNullOrBlank()
                        }
                        ?.let(::fallbackNodeFor)
                    if (latestServer != null && fallbackServer != null) {
                        AppLogManager.append(context, "FALLBACK", "当前节点检测失败，准备切换备用节点", error)
                        triggerFallbackReconnect(
                            source = latestServer,
                            fallback = fallbackServer,
                            reason = "当前节点检测不通",
                            disconnectFirst = true,
                        )
                    }
                }
            latencyTestInFlight.remove(nodeId)
            if (latencyStateChanged) {
                warmServerSections()
            }
        }
    }

    LaunchedEffect(Unit) {
        delay(1200)
        if (screen != AppScreen.Launch) return@LaunchedEffect
        if (appSettings.onboardingCompleted) {
            goToMain(MainTab.Home)
        } else {
            screen = AppScreen.Onboarding
        }
    }

    LaunchedEffect(Unit) {
        VpnRuntimeStore.initialize(context)
        runCatching { XrayCoreManager.initialize(context) }
            .onSuccess {
                runtimeMessage = XrayCoreManager.snapshot.value.message
            }
            .onFailure {
                runtimeMessage = it.message ?: "无法加载 Xray 内核。"
            }
    }

    LaunchedEffect(Unit) {
        warmServerSections()
    }

    LaunchedEffect(launchRequest?.nonce) {
        val request = launchRequest ?: return@LaunchedEffect
        when (request.action) {
            MainActivity.LaunchAction.TileConnect -> {
                val requestedServer = request.serverId?.let { serverId ->
                    servers.firstOrNull { it.id == serverId }
                }
                val fallbackServer = servers.firstOrNull { it.id == appSettings.lastConnectedServerId }
                    ?: servers.firstOrNull { it.id == selectedServerId }
                    ?: servers.firstOrNull()
                manualDisconnectRequested = false
                requestVpnConnection(requestedServer ?: fallbackServer, navigateHomeAfterStart = true)
            }
            MainActivity.LaunchAction.TilePreferences -> {
                appSettings = appSettings.copy(onboardingCompleted = true)
                navigateSecondary(AppScreen.Settings)
            }
            MainActivity.LaunchAction.ImportLink -> request.importLink?.let(::importFromLink)
        }
        onLaunchRequestConsumed()
    }

    // Notices at the top of Settings and Rules are confirmations, not states:
    // let them go after a few seconds instead of staying until the next one.
    LaunchedEffect(settingsMessage) {
        if (settingsMessage != null) {
            delay(NOTICE_VISIBLE_MS)
            settingsMessage = null
        }
    }
    LaunchedEffect(geoDataUpdatedNotice) {
        if (geoDataUpdatedNotice) {
            delay(NOTICE_VISIBLE_MS)
            geoDataUpdatedNotice = false
        }
    }
    LaunchedEffect(ruleMessage) {
        if (ruleMessage != null) {
            delay(NOTICE_VISIBLE_MS)
            ruleMessage = null
        }
    }

    LaunchedEffect(Unit) {
        val sources = ruleSources
        withContext(Dispatchers.IO) { RuleSourceManager.removeOrphanFiles(context, sources) }
    }

    LaunchedEffect(ruleSources.size, defaultRulesBootstrapped, ruleBootstrapNonce) {
        if (defaultRulesBootstrapped) return@LaunchedEffect
        val enabledRemote = ruleSources
            .filter { it.enabled && it.sourceKind == RuleSourceKind.RemoteUrl }
            .filterNot { RuleSourceManager.usesGeoData(it, appSettings.geoRoutingRegion) }
        // Built-ins never downloaded (optional ones start off and download
        // when turned on), and lists that say Ready but aren't on this phone
        // (settings moved from another phone, cache cleared): without the
        // file their rules silently wouldn't apply.
        val missingLists = withContext(Dispatchers.IO) {
            enabledRemote.filter { it.status == RuleSourceStatus.Ready && !RuleSourceManager.hasCompiledFile(context, it) }
        }
        val bootstrapCandidates = (
            enabledRemote.filter { it.systemDefault && it.convertedRules == 0 && it.status != RuleSourceStatus.Ready } + missingLists
            ).distinctBy { it.id }
        if (bootstrapCandidates.isNotEmpty()) {
            defaultRulesBootstrapped = true
            bootstrapCandidates.forEach { refreshRuleSource(it.id) }
        }
    }

    // Lets the MCP server and background sync change the state while the UI
    // is open: they start from this in-memory copy and push results back.
    DisposableEffect(Unit) {
        val host = object : AppController.UiHost {
            override fun showMessage(message: String) {
                runtimeMessage = message
            }

            override fun connect(server: ServerNode) {
                selectedServerId = server.id
                connectOrSwitchServer(server)
            }

            override fun disconnect(internal: Boolean) {
                if (!internal && VpnServiceController.manualDisconnectBlocked()) {
                    val message = VpnServiceController.lockdownDisconnectMessage()
                    runtimeMessage = message
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    return
                }
                // Drop reconnects queued by earlier setting changes, or the
                // UI would start the VPN again right after it stops.
                pendingReconnectServerId = null
                pendingReconnectMessage = null
                blockingReconnectInFlight = false
                blockingReconnectMessage = null
                manualDisconnectRequested = true
                lastRequestedConnectionServerId = null
                lastFallbackTargetServerId = null
                appSettings = appSettings.copy(resumeConnectionOnLaunch = false)
                if (VpnServiceController.isRunning() || connectionStatus != ConnectionStatus.Disconnected) {
                    disconnectInFlight = true
                    connectionStatus = ConnectionStatus.Disconnecting
                    runtimeMessage = "正在断开 VPN…"
                    if (internal) VpnServiceController.disconnectInternal(context) else VpnServiceController.disconnect(context)
                }
            }

            override fun reconnect(server: ServerNode, message: String) {
                reconnectVpnForSettingsChange(server, message)
            }

            override fun restartTailscale(settings: com.mallocgfw.app.model.AppSettings, message: String) {
                if (settings.tailscaleEnabled) {
                    restartTailscaleForSettings(settings, message)
                } else {
                    appSettings = settings
                    scope.launch {
                        TailscaleRuntimeManager.stopNow(context)
                        runtimeMessage = message
                        reconnectForTailscaleChange(message)
                    }
                }
            }
        }
        AppController.uiHost = host
        onDispose {
            if (AppController.uiHost === host) AppController.uiHost = null
        }
    }

    // Keep the preloaded node list current when nodes change elsewhere (MCP, sync).
    LaunchedEffect(servers, serverGroups) {
        warmServerSections()
    }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) { GeoDataManager.load(context) }
        geoDataSnapshot = loaded
    }

    LaunchedEffect(appSettings.dailyAutoUpdate) {
        DailySyncScheduler.schedule(context, appSettings.dailyAutoUpdate)
    }

    // Also checked on launch and whenever a subscription's usage changes (refresh, sync).
    val subscriptionUsages = subscriptions.map { it.usage }
    LaunchedEffect(appSettings.subscriptionReminders, subscriptionUsages) {
        SubscriptionReminders.schedule(context, appSettings.subscriptionReminders)
        withContext(Dispatchers.IO) { SubscriptionReminders.check(context) }
    }

    // Checked each time the app is opened.
    LaunchedEffect(Unit) {
        runCatching {
            AppUpdateManager.checkLatest()
        }.onSuccess { info ->
            if (updateState.status != AppUpdateStatus.Checking && updateState.status != AppUpdateStatus.Downloading) {
                applyUpdateCheckResult(info, promptIfAvailable = false)
            }
        }.onFailure { error ->
            AppLogManager.append(context, "UPDATE", "自动检查更新失败", error)
        }
    }

    LaunchedEffect(screen, updateBadge) {
        val tag = updateState.info?.tagName
        if (screen == AppScreen.Update && updateBadge && tag != null) {
            seenUpdateTag = tag
        }
    }

    LaunchedEffect(screen) {
        if (screen == AppScreen.Diagnostics) {
            rerunDiagnostics()
        }
    }

    val autoConnectTargetServer by remember(appSettings.lastConnectedServerId) {
        derivedStateOf {
            servers.firstOrNull { it.id == appSettings.lastConnectedServerId }
        }
    }
    LaunchedEffect(
        screen,
        appSettings.autoConnectOnLaunch,
        appSettings.resumeConnectionOnLaunch,
        appSettings.lastConnectedServerId,
        autoConnectTargetServer?.id,
        connectionStatus,
    ) {
        val mainScreens = setOf(
            AppScreen.Home,
            AppScreen.Servers,
            AppScreen.Rules,
            AppScreen.Import,
            AppScreen.Me,
        )
        if (screen !in mainScreens) return@LaunchedEffect
        if (!appSettings.autoConnectOnLaunch || !appSettings.resumeConnectionOnLaunch) {
            autoConnectAttemptedServerId = null
            return@LaunchedEffect
        }
        if (connectionStatus != ConnectionStatus.Disconnected || VpnServiceController.isRunning()) return@LaunchedEffect
        val server = autoConnectTargetServer ?: return@LaunchedEffect
        if (autoConnectAttemptedServerId == server.id) return@LaunchedEffect
        autoConnectAttemptedServerId = server.id
        runtimeMessage = tr("正在恢复上次线路 ${server.name}…", "Restoring the last node ${server.name}…", "Восстановление последнего узла ${server.name}…")
        requestVpnConnection(server)
    }

    var lastAppliedActiveServerId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(vpnSnapshot.status, vpnSnapshot.message, vpnSnapshot.activeServerId) {
        connectionStatus = vpnSnapshot.status
        if (vpnSnapshot.status != ConnectionStatus.Connecting &&
            vpnSnapshot.status != ConnectionStatus.Disconnecting
        ) {
            disconnectInFlight = false
        }
        if (blockingReconnectInFlight) {
            if (vpnSnapshot.status != ConnectionStatus.Connected) blockingReconnectSawDrop = true
            when (vpnSnapshot.status) {
                ConnectionStatus.Connected -> if (blockingReconnectSawDrop) {
                    blockingReconnectInFlight = false
                    blockingReconnectMessage = null
                }
                // Disconnected is only the gap between the old service and the
                // new one; failures, a missing node and the timeout end it instead.
                else -> Unit
            }
        }
        vpnSnapshot.activeServerId?.takeIf { it.isNotBlank() }?.let { activeId ->
            if (activeId != lastAppliedActiveServerId || selectedServerId.isBlank()) {
                selectedServerId = activeId
                lastAppliedActiveServerId = activeId
            }
        } ?: run {
            lastAppliedActiveServerId = null
        }
        if (!vpnSnapshot.message.isNullOrBlank()) {
            runtimeMessage = vpnSnapshot.message
        }
        if (vpnSnapshot.status == ConnectionStatus.Connected && !vpnSnapshot.activeServerId.isNullOrBlank()) {
            appSettings = appSettings.copy(
                lastConnectedServerId = vpnSnapshot.activeServerId.orEmpty(),
                resumeConnectionOnLaunch = true,
            )
            lastRequestedConnectionServerId = null
            lastFallbackTargetServerId = null
            if (pendingProtectedAppsApply) {
                pendingProtectedAppsApply = false
            }
            if (pendingStreamingRoutingApply) {
                pendingStreamingRoutingApply = false
            }
            manualDisconnectRequested = false
        }
        if (manualDisconnectRequested && vpnSnapshot.status == ConnectionStatus.Disconnected) {
            manualDisconnectRequested = false
        }
    }

    LaunchedEffect(vpnSnapshot.status, pendingReconnectServerId) {
        val reconnectServerId = pendingReconnectServerId ?: return@LaunchedEffect
        if (vpnSnapshot.status != ConnectionStatus.Disconnected) return@LaunchedEffect
        var attempts = 0
        while (VpnServiceController.isRunning() && attempts < 40) {
            delay(100)
            attempts += 1
        }
        if (VpnServiceController.isRunning()) return@LaunchedEffect
        val server = servers.firstOrNull { it.id == reconnectServerId }
        pendingReconnectServerId = null
        val message = pendingReconnectMessage
        pendingReconnectMessage = null
        if (server == null) {
            blockingReconnectInFlight = false
            blockingReconnectMessage = null
            runtimeMessage = "原线路已不存在，无法自动重连。"
            return@LaunchedEffect
        }
        runtimeMessage = message ?: "设置已更新，正在重新连接当前线路…"
        requestVpnConnection(server)
    }

    LaunchedEffect(xraySnapshot.status, xraySnapshot.message, vpnSnapshot.status) {
        when (xraySnapshot.status) {
            XrayCoreStatus.Failed -> {
                val failedServer = (
                    vpnSnapshot.activeServerId?.takeIf { it.isNotBlank() }
                        ?: lastRequestedConnectionServerId
                    )?.let { failedId -> servers.firstOrNull { it.id == failedId } }
                val fallbackServer = if (
                    failedServer != null &&
                    !blockingReconnectInFlight &&
                    pendingReconnectServerId.isNullOrBlank()
                ) {
                    fallbackNodeFor(failedServer)
                } else {
                    null
                }
                disconnectInFlight = false
                blockingReconnectInFlight = false
                blockingReconnectMessage = null
                if (vpnSnapshot.status == ConnectionStatus.Disconnected) {
                    connectionStatus = ConnectionStatus.Disconnected
                }
                if (failedServer != null && fallbackServer != null) {
                    triggerFallbackReconnect(
                        source = failedServer,
                        fallback = fallbackServer,
                        reason = "当前节点连接失败",
                        disconnectFirst = false,
                    )
                }
            }
            XrayCoreStatus.Ready -> if (connectionStatus == ConnectionStatus.Connecting &&
                vpnSnapshot.status == ConnectionStatus.Disconnected
            ) {
                disconnectInFlight = false
                connectionStatus = ConnectionStatus.Disconnected
            }
            else -> Unit
        }
        xraySnapshot.message?.let { runtimeMessage = it }
    }

    // Safety net: never leave the app blocked if the service doesn't report back.
    LaunchedEffect(blockingReconnectInFlight) {
        if (!blockingReconnectInFlight) return@LaunchedEffect
        delay(BLOCKING_RECONNECT_TIMEOUT_MS)
        if (blockingReconnectInFlight) {
            blockingReconnectInFlight = false
            blockingReconnectMessage = null
        }
    }

    // Reconnecting after a dropped connection is the VPN service's job
    // (XrayVpnService.scheduleAutoReconnect): it works with these screens gone,
    // and two retry loops would race each other.

    // Splash and onboarding are the first screens: Back leaves the app there.
    // (Back from onboarding used to show the splash again, which only moves on
    // once at launch, so the app was stuck on it.)
    BackHandler(
        enabled = screen !in setOf(
            AppScreen.Home, AppScreen.Servers, AppScreen.Rules, AppScreen.Import, AppScreen.Me,
            AppScreen.Launch, AppScreen.Onboarding,
        ),
    ) {
        onBack()
    }
    // Import is opened from the "+" on Nodes, so Back returns there instead of leaving the app
    // (onBack handles it, shared with the on-screen back button).
    BackHandler(enabled = screen == AppScreen.Import) {
        onBack()
    }

    // App-level dialogs: give them the app language, not the system one.
    CompositionLocalProvider(LocalAppLanguage provides appSettings.language.resolveAppLanguage()) {
        pendingRestore?.let { restored ->
            RestoreBackupDialog(
                nodeCount = restored.servers.count { !it.hiddenUnsupported },
                subscriptionCount = restored.subscriptions.size,
                onDismiss = { pendingRestore = null },
                onConfirm = {
                    pendingRestore = null
                    applyRestoredState(restored)
                },
            )
        }

        removalNotice?.let { notice ->
            AlertDialog(
                onDismissRequest = AppController::consumeRemovalNotice,
                title = { Text(uiText("相关设置已调整", "Related settings changed", "Связанные настройки изменены")) },
                text = { Text(notice) },
                confirmButton = {
                    TextButton(onClick = AppController::consumeRemovalNotice) {
                        Text(uiText("知道了"))
                    }
                },
            )
        }

        if (startupHiddenUnsupportedNodeCount > 0 && screen != AppScreen.Launch) {
            AlertDialog(
                onDismissRequest = { startupHiddenUnsupportedNodeCount = 0 },
                title = { Text(uiText("已隐藏不支持节点")) },
                text = {
                    Text(
                        uiText(
                            "启动时已自动隐藏 $startupHiddenUnsupportedNodeCount 个 REALITY + gRPC 节点，这类线路当前版本暂不支持。",
                            "$startupHiddenUnsupportedNodeCount unsupported REALITY + gRPC nodes were hidden at launch.", "При запуске скрыто неподдерживаемых узлов REALITY + gRPC: $startupHiddenUnsupportedNodeCount.",
                        ),
                    )
                },
                confirmButton = {
                    TextButton(onClick = { startupHiddenUnsupportedNodeCount = 0 }) {
                        Text(uiText("知道了"))
                    }
                },
            )
        }

        if (showUpdatePrompt && updateState.info != null && screen != AppScreen.Launch) {
            val info = updateState.info
            AlertDialog(
                onDismissRequest = { showUpdatePrompt = false },
                title = { Text(uiText("发现新版本")) },
                text = {
                    Text(
                        uiText(
                            "PurpleBear ${info?.versionName.orEmpty()} 已发布，是否查看更新说明？",
                            "PurpleBear ${info?.versionName.orEmpty()} is available. View release notes?", "Вышла версия PurpleBear ${info?.versionName.orEmpty()}. Посмотреть список изменений?",
                        ),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showUpdatePrompt = false
                            navigateSecondary(AppScreen.Update)
                        },
                    ) {
                        Text(uiText("查看"))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showUpdatePrompt = false }) {
                        Text(uiText("稍后"))
                    }
                },
            )
        }

        if (showLatestVersionDialog && screen != AppScreen.Launch) {
            AlertDialog(
                onDismissRequest = { showLatestVersionDialog = false },
                title = { Text(uiText("已是最新版")) },
                text = {
                    Text(
                        uiText(
                            "当前安装的 PurpleBear ${AppUpdateManager.currentVersionName(context)} 已是最新版。",
                            "PurpleBear ${AppUpdateManager.currentVersionName(context)} is already up to date.", "Установленная версия PurpleBear ${AppUpdateManager.currentVersionName(context)} последняя.",
                        ),
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showLatestVersionDialog = false }) {
                        Text(uiText("知道了"))
                    }
                },
            )
        }
    }

    val selectedServer = servers.firstOrNull { it.id == selectedServerId } ?: servers.firstOrNull()
    val activeServer = servers.firstOrNull { it.id == vpnSnapshot.activeServerId }
    val homeDisplayedServer = when (connectionStatus) {
        ConnectionStatus.Connected,
        ConnectionStatus.Connecting,
        ConnectionStatus.Disconnecting -> activeServer ?: selectedServer
        ConnectionStatus.Disconnected -> selectedServer
    }
    val homePendingServer = if (
        connectionStatus in setOf(
            ConnectionStatus.Connected,
            ConnectionStatus.Connecting,
            ConnectionStatus.Disconnecting,
        ) && selectedServer?.id != null &&
        selectedServer.id != homeDisplayedServer?.id
    ) {
        selectedServer
    } else {
        null
    }

    LaunchedEffect(screen, homeDisplayedServer?.id, homeDisplayedServer?.latencyMs) {
        if (screen != AppScreen.Home) return@LaunchedEffect
        val server = homeDisplayedServer ?: return@LaunchedEffect
        if (server.latencyMs > 0) return@LaunchedEffect
        if (latencyTestInFlight[server.id] == true) return@LaunchedEffect
        if (lastAutoLatencyProbeServerId == server.id) return@LaunchedEffect
        lastAutoLatencyProbeServerId = server.id
        testServerLatency(server.id)
    }

    LaunchedEffect(screen, pendingHomeSwitchPromptServerId) {
        val promptServerId = pendingHomeSwitchPromptServerId ?: return@LaunchedEffect
        if (screen != AppScreen.Servers) {
            pendingHomeSwitchPromptServerId = null
            return@LaunchedEffect
        }
        delay(5_000)
        if (pendingHomeSwitchPromptServerId == promptServerId) {
            pendingHomeSwitchPromptServerId = null
        }
    }
    val selectedServerGroup = selectedServer?.let { server ->
        serverGroups.firstOrNull { it.id == server.groupId }
    }
    val selectedStreamingService = StreamingMediaManager.serviceById(selectedStreamingServiceId)
    val mediaRoutingDefaultServer = activeServer ?: selectedServer
    val selectedRuleSource = ruleSources.firstOrNull { it.id == selectedRuleSourceId } ?: ruleSources.firstOrNull()
    val ruleDetailSummary by remember(selectedRuleSource, ruleSources.size) {
        derivedStateOf {
            selectedRuleSource?.let { RuleSourceManager.loadDetailSummary(context, it) }
        }
    }
    val needsServerSections = screen == AppScreen.Servers || screen == AppScreen.NodeDetail
    val serverSections by remember(
        needsServerSections,
        serverFilter,
        serverSearch,
        preloadedDefaultServerSections,
    ) {
        derivedStateOf {
            if (!needsServerSections) {
                emptyList()
            } else if (serverFilter == "all" && serverSearch.isBlank() && preloadedDefaultServerSections.isNotEmpty()) {
                preloadedDefaultServerSections
            } else {
                groupedServers(serverGroups, servers, serverFilter, serverSearch)
            }
        }
    }

    BackHandler(enabled = blockingReconnectInFlight) {}

    val resolvedLanguage = appSettings.language.resolveAppLanguage()
    // Messages built outside Compose (tr) follow the same language.
    AppTextLanguage.apply(appSettings.language)

    CompositionLocalProvider(LocalAppLanguage provides resolvedLanguage) {
    MallocGfwTheme(lightTheme = lightTheme) {
        // Changes an AI client asked for over MCP, waiting for the phone owner's
        // answer. Inside the language provider so the dialog follows the app language.
        McpApprovalDialogHost()
        Surface(color = Background, modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize()) {
                screenStateHolder.SaveableStateProvider(screen.name) {
                when (screen) {
                AppScreen.Launch -> LaunchScreen(onSkip = { goToMain(MainTab.Home) })
                AppScreen.Onboarding -> OnboardingScreen(
                    onNext = {
                        appSettings = appSettings.copy(onboardingCompleted = true)
                        goToMain(MainTab.Home)
                    },
                    onSkip = {
                        appSettings = appSettings.copy(onboardingCompleted = true)
                        goToMain(MainTab.Home)
                    },
                )

                else -> AppScaffold(
                    screen = screen,
                    currentTab = mainTab,
                    lightThemeEnabled = lightTheme,
                    onSelectTab = ::goToMain,
                    onToggleTheme = ::toggleThemeMode,
                    onOpenScan = ::scanSubscriptionQr,
                    onBack = ::onBack,
                    updateBadge = updateBadge,
                    openedFrom = screenHistory.lastOrNull(),
                ) { padding ->
                    when (screen) {
                    AppScreen.Permission -> PermissionScreen(
                        padding = padding,
                        granted = vpnPermissionGranted,
                        onGrant = ::requestVpnPermission,
                        onClose = ::onBack,
                    )

                    AppScreen.Home -> HomeScreen(
                        padding = padding,
                        listState = homeListState,
                        connectionStatus = connectionStatus,
                        vpnSnapshot = vpnSnapshot,
                        // The Rules page's global switch overrides routing (see XrayVpnService).
                        proxyMode = if (appSettings.globalProxyEnabled) ProxyMode.Global else proxyMode,
                        currentServer = homeDisplayedServer,
                        pendingServer = homePendingServer,
                        focusPendingSwitchNonce = homeSwitchFocusNonce,
                        coreVersion = xraySnapshot.version,
                        latencyTesting = homeDisplayedServer?.id?.let { latencyTestInFlight[it] == true } == true,
                        onToggleConnection = { toggleCore(selectedServer) },
                        onRetestLatency = {
                            homeDisplayedServer?.id?.let(::testServerLatency)
                            if (connectionStatus == ConnectionStatus.Connected) {
                                VpnServiceController.refreshSpeedMeasurement(context)
                            }
                        },
                        onOpenServers = {
                            val pending = homePendingServer
                            if (pending != null) {
                                connectOrSwitchServer(pending, navigateHomeAfterStart = true)
                            } else {
                                goToMain(MainTab.Servers)
                            }
                        },
                        onOpenNodeDetail = { openNodeDetailForServer(selectedServer?.id) },
                        onOpenImport = { goToMain(MainTab.Import) },
                    )

                    AppScreen.Servers -> ServersScreen(
                        padding = padding,
                        listState = serversListState,
                        sections = serverSections,
                        isGroupExpanded = ::isServerGroupExpanded,
                        selectedServerId = selectedServerId,
                        filter = serverFilter,
                        search = serverSearch,
                        onFilterChange = { serverFilter = it },
                        onSearchChange = { serverSearch = it },
                        onSelectServer = { id ->
                            stopAutoSelectForManualChoice(id)
                            selectServerForUi(id)
                        },
                        onOpenServerDetail = ::openNodeDetailForServer,
                        onToggleGroup = { groupId ->
                            expandedGroups[groupId] = !isServerGroupExpanded(groupId)
                        },
                        onToggleFavorite = { id ->
                            AppController.edit { StateOps.toggleFavorite(it, id) }
                            warmServerSections()
                        },
                        latencyTestingIds = latencyTestInFlight.keys,
                        onTestLatency = ::testServerLatency,
                        onDeleteServer = ::removeServerNode,
                        onDeleteSubscriptionGroup = ::removeSubscriptionGroup,
                        refreshingGroupIds = subscriptionRefreshInFlight.keys,
                        onRefreshSubscriptionGroup = ::refreshSubscription,
                        onCreateLocalNode = ::openLocalNodeBuilder,
                        autoSelect = appSettings.autoSelect,
                        onOpenAutoSelect = { navigateSecondary(AppScreen.AutoSelect) },
                        downloadTestingIds = downloadTestInFlight.keys,
                        downloadGroupId = downloadGroupId,
                        downloadProgress = downloadGroupProgress,
                        speedTestSizeMb = appSettings.speedTestSizeMb,
                        onTestGroupDownload = ::testGroupDownload,
                        onStopGroupDownload = ::stopGroupDownload,
                    )

                    AppScreen.AutoSelect -> {
                        if (showSpeedTestOptions) {
                            SpeedTestOptionsDialog(
                                sizeMb = appSettings.speedTestSizeMb,
                                server = appSettings.speedTestServer,
                                onDismiss = { showSpeedTestOptions = false },
                                onSave = { size, server ->
                                    showSpeedTestOptions = false
                                    AppController.edit { StateOps.setSpeedTestOptions(it, size, server) }
                                },
                            )
                        }
                        AutoSelectScreen(
                        padding = padding,
                        appSettings = appSettings,
                        servers = servers,
                        groups = AppController.observed().serverGroups,
                        currentNode = servers.firstOrNull { it.id == (vpnSnapshot.activeServerId ?: selectedServerId) },
                        connectionStatus = connectionStatus,
                        onBack = ::onBack,
                        onChange = ::updateAutoSelect,
                        onToggle = ::toggleAutoSelect,
                        onCheckNow = ::autoSelectCheckNow,
                        onOpenSpeedTestOptions = { showSpeedTestOptions = true },
                    )
                    }

                    AppScreen.Rules -> RulesScreen(
                        padding = padding,
                        listState = rulesListState,
                        ruleSources = ruleSources,
                        geoDataSnapshot = geoDataSnapshot,
                        geoDataUpdating = geoDataUpdating,
                        geoDataUpdatedNotice = geoDataUpdatedNotice,
                        geoRoutingRegion = appSettings.geoRoutingRegion,
                        globalProxyEnabled = appSettings.globalProxyEnabled,
                        ruleMessage = ruleMessage,
                        onGlobalProxyChange = ::updateGlobalProxyEnabled,
                        onGeoRoutingRegionChange = ::updateGeoRoutingRegion,
                        onRefreshGeoData = ::refreshGeoData,
                        onToggleEnabled = ::toggleRuleSourceEnabled,
                        onOpenCustomRules = { navigateSecondary(AppScreen.CustomRules) },
                        onOpenDefaultRules = { navigateSecondary(AppScreen.DefaultRules) },
                        fallbackDirect = appSettings.fallbackDirect,
                        onFallbackDirectChange = ::updateFallbackDirect,
                        ruleAnalysisInFlight = ruleAnalysisInFlight,
                        ruleAnalysisShowing = ruleAnalysisReport != null,
                        perAppEnabled = proxyMode == ProxyMode.PerApp,
                        perAppBypassCount = if (appSettings.bypassAppsEnabled && proxyMode != ProxyMode.PerApp) appSettings.bypassApps.size else 0,
                        streamingRoutingEnabled = appSettings.streamingRoutingEnabled,
                        onOpenPerApp = { navigateSecondary(AppScreen.PerApp) },
                        onOpenMediaRouting = { navigateSecondary(AppScreen.MediaRouting) },
                        onOpenTopRule = {
                            ruleEditorSourceId = RuleSourceManager.TOP_RULE_ID
                            ruleEditorKind = RuleSourceKind.LocalText
                            navigateSecondary(AppScreen.AddRuleSource)
                        },
                        onAnalyzeRules = {
                            if (!ruleAnalysisInFlight) {
                                ruleAnalysisInFlight = true
                                scope.launch {
                                    try {
                                        ruleAnalysisReport = RuleAnalysisCollector.collect(context.applicationContext)
                                    } catch (error: kotlinx.coroutines.CancellationException) {
                                        throw error
                                    } catch (error: Exception) {
                                        android.util.Log.w("RuleAnalysis", "Rule analysis failed", error)
                                        ruleMessage = tr("规则分析失败：", "Rule analysis failed: ", "Ошибка анализа правил: ") + (error.message ?: error.javaClass.simpleName)
                                    } finally {
                                        ruleAnalysisInFlight = false
                                    }
                                }
                            }
                        },
                    )

                    AppScreen.NodeDetail -> NodeDetailScreen(
                        padding = padding,
                        server = selectedServer,
                        group = selectedServerGroup,
                        preProxyNode = servers.firstOrNull { it.id == selectedServer?.preProxyNodeId },
                        fallbackNode = servers.firstOrNull { it.id == selectedServer?.fallbackNodeId },
                        canSelectPreProxy = selectedServer?.let(ManualNodeFactory::supportsPreProxy) == true,
                        // A node run by the compatibility core can be a hop but can't use one.
                        preProxyUnsupported = selectedServer?.let { node ->
                            ManualNodeFactory.isRunnable(node) && !ManualNodeFactory.supportsPreProxy(node)
                        } == true,
                        canSelectFallback = selectedServer?.let(ManualNodeFactory::isRunnable) == true,
                        connectionStatus = connectionStatus,
                        activeServerId = vpnSnapshot.activeServerId,
                        runtimeMessage = runtimeMessage,
                        onBack = ::onBack,
                        onConnect = {
                            stopAutoSelectForManualChoice(selectedServer?.id)
                            connectOrSwitchServer(selectedServer, navigateHomeAfterStart = true)
                        },
                        onTestDownload = { selectedServer?.id?.let(::testNodeDownload) },
                        downloadTesting = selectedServer?.id?.let { downloadTestInFlight[it] == true } == true,
                        onTestLatency = { selectedServer?.id?.let(::testServerLatency) },
                        latencyTesting = selectedServer?.id?.let { latencyTestInFlight[it] == true } == true,
                        onOpenPreProxyPicker = { selectedServer?.id?.let(::openPreProxyPicker) },
                        onOpenFallbackPicker = { selectedServer?.id?.let(::openFallbackNodePicker) },
                        onEditLocalNode = { selectedServer?.id?.let(::openLocalNodeEditor) },
                        onDeleteNode = ::removeServerNode,
                        onDeleteGroup = ::removeSubscriptionGroup,
                    )

                    AppScreen.Import -> ImportScreen(
                        padding = padding,
                        input = importInput,
                        recentImports = recentImports,
                        importInFlight = importInFlight,
                        errorMessage = importError,
                        onInputChange = { importInput = it },
                        onOpenFile = { fileLauncher.launch(arrayOf("*/*")) },
                        onOpenConfirm = {
                            scope.launch {
                                val submittedInput = importInput
                                importInFlight = true
                                importError = null
                                pendingImport = null
                                runCatching { ImportParser.buildPreview(submittedInput) }
                                    .onSuccess {
                                        pendingImport = it
                                        navigateSecondary(AppScreen.ConfirmImport)
                                    }
                                    .onFailure { importError = it.message ?: "导入失败，请检查链接格式。" }
                                importInput = ""
                                importInFlight = false
                            }
                        },
                        onCreateManual = ::openLocalNodeBuilder,
                    )

                    AppScreen.ConfirmImport -> ConfirmImportScreen(
                        padding = padding,
                        preview = pendingImport,
                        onConfirm = {
                            pendingImport?.let {
                                val applyResult = applyImport(it)
                                applyResult.message?.let { message -> subscriptionMessage = message }
                                // Single nodes land in Local: show them in Nodes, not the
                                // (possibly empty) subscription list.
                                if (it.group.type == ServerGroupType.Local) {
                                    goToMain(MainTab.Servers)
                                } else {
                                    navigateSecondary(AppScreen.Subscriptions)
                                }
                                applyResult.reconnectServer?.let { reconnectServer ->
                                    reconnectVpnForSettingsChange(
                                        server = reconnectServer,
                                        message = "订阅已更新，正在重新连接当前线路…",
                                    )
                                }
                            }
                        },
                        onImportOnly = { goToMain(MainTab.Import) },
                    )

                    AppScreen.Subscriptions -> SubscriptionsScreen(
                        padding = padding,
                        subscriptions = subscriptions,
                        message = subscriptionMessage,
                        refreshingIds = subscriptionRefreshInFlight.keys,
                        onRefresh = ::refreshSubscription,
                        onOpenWebPage = { url ->
                            runCatching { uriHandler.openUri(url) }
                                .onFailure { subscriptionMessage = tr("没有可以打开链接的浏览器。", "No browser available to open the link.", "Нет браузера, чтобы открыть ссылку.") }
                        },
                        onSetAutoUpdate = { subscriptionId, enabled ->
                            val subscription = subscriptions.firstOrNull { it.id == subscriptionId } ?: return@SubscriptionsScreen
                            AppController.edit { StateOps.setSubscriptionAutoUpdate(it, subscriptionId, enabled) }
                                ?: return@SubscriptionsScreen
                            subscriptionMessage = if (enabled) {
                                    tr("已恢复刷新：${subscription.name} 会在手动刷新和每日同步时重新拉取节点。", "Refresh resumed: ${subscription.name} will be fetched again on manual refresh and the daily sync.", "Обновление возобновлено: ${subscription.name} снова будет загружаться при ручном обновлении и ежедневной синхронизации.")
                                } else {
                                    tr("已设为快照：${subscription.name} 的现有节点会保留，手动刷新和每日同步都不再拉取这个链接。", "Set as a snapshot: ${subscription.name} keeps its current nodes, and neither manual refresh nor the daily sync fetches this link again.", "Сделано снимком: ${subscription.name} сохраняет текущие узлы, ни ручное обновление, ни ежедневная синхронизация больше не загружают эту ссылку.")
                                }
                        },
                        onBack = ::onBack,
                        onOpenSettings = { navigateSecondary(AppScreen.Settings) },
                        onDelete = ::removeSubscriptionGroup,
                    )

                    AppScreen.PerApp -> PerAppScreen(
                        lockdownActive = VpnServiceController.manualDisconnectBlocked(),
                        globalProxyEnabled = appSettings.globalProxyEnabled,
                        padding = padding,
                        proxyMode = proxyMode,
                        search = perAppSearch,
                        apps = protectedApps,
                        hasPendingChanges = pendingProtectedAppsApply,
                        applyEnabled = (proxyMode == ProxyMode.PerApp || appSettings.bypassAppsEnabled) &&
                            pendingProtectedAppsApply &&
                            connectionStatus == ConnectionStatus.Connected,
                        bypassMode = appSettings.bypassAppsEnabled && proxyMode != ProxyMode.PerApp,
                        bypassApps = appSettings.bypassApps.toSet(),
                        onBypassModeChange = ::setBypassAppsMode,
                        onToggleBypassApp = ::toggleBypassApp,
                        onBack = ::onBack,
                        onModeChange = ::updateProxyMode,
                        onSearchChange = { perAppSearch = it },
                        onToggleApp = ::updateProtectedAppEnabled,
                        onSetApps = ::setProtectedAppsEnabled,
                        onApplyChanges = ::applyProtectedAppsSelection,
                        serverNames = servers.associate { it.id to it.name },
                        onOpenApp = { appId ->
                            selectedPerAppId = appId
                            navigateSecondary(AppScreen.PerAppNodePicker)
                        },
                    )

                    AppScreen.PerAppNodePicker -> PerAppNodePickerScreen(
                        padding = padding,
                        app = protectedApps.firstOrNull { it.id == selectedPerAppId },
                        currentServer = mediaRoutingDefaultServer,
                        groups = serverGroups.filter { it.type == ServerGroupType.Local || it.type == ServerGroupType.Subscription },
                        servers = servers.toList(),
                        onBack = ::onBack,
                        onSelect = { enabled, serverId ->
                            updateProtectedAppRoute(selectedPerAppId, enabled, serverId)
                            onBack()
                        },
                    )

                    AppScreen.Diagnostics -> DiagnosticsScreen(
                        padding = padding,
                        steps = diagnostics,
                        connectionStatus = connectionStatus,
                        onBack = ::onBack,
                        onRerun = ::rerunDiagnostics,
                        onChangeServer = { goToMain(MainTab.Servers) },
                        onCopySummary = { navigateSecondary(AppScreen.Settings) },
                    )

                    AppScreen.Settings -> SettingsScreen(
                        onExportBackup = {
                            runCatching { backupExportLauncher.launch(com.mallocgfw.app.model.ConfigBackup.fileName(System.currentTimeMillis())) }
                                .onFailure { settingsMessage = tr("无法打开文件选择器。", "Couldn't open the file picker.", "Не удалось открыть выбор файла.") }
                        },
                        onImportBackup = {
                            if (VpnServiceController.isRunning()) {
                                settingsMessage = tr("请先断开 VPN，再恢复配置。", "Disconnect the VPN first, then restore.", "Сначала отключите VPN, затем восстановите настройки.")
                            } else {
                                runCatching { backupRestoreLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) }
                                    .onFailure { settingsMessage = tr("无法打开文件选择器。", "Couldn't open the file picker.", "Не удалось открыть выбор файла.") }
                            }
                        },
                        onOpenSystemVpnSettings = {
                            // No API turns Always-on VPN on; the system page does.
                            runCatching {
                                context.startActivity(
                                    Intent(android.provider.Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }.onFailure {
                                settingsMessage = tr(
                                    "无法打开系统 VPN 设置，请在系统设置中搜索“VPN”。",
                                    "Couldn't open system VPN settings. Search for \"VPN\" in system settings.",
                                    "Не удалось открыть настройки VPN. Найдите «VPN» в настройках системы.",
                                )
                            }
                        },
                        padding = padding,
                        settings = appSettings,
                        coreVersion = xraySnapshot.version,
                        coreAbi = xraySnapshot.abi,
                        coreStatus = xraySnapshot.status,
                        systemVersion = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
                        appVersion = APP_DISPLAY_VERSION,
                        syncInFlight = syncInFlight,
                        message = settingsMessage,
                        onBack = ::onBack,
                        onLanguageChange = ::updateLanguage,
                        onAutoConnectChange = { enabled ->
                            appSettings = appSettings.copy(autoConnectOnLaunch = enabled)
                            settingsMessage = if (enabled) {
                                appText("已开启启动后自动连接。", "Auto connect enabled.", resolvedLanguage)
                            } else {
                                appText("已关闭启动后自动连接。", "Auto connect disabled.", resolvedLanguage)
                            }
                        },
                        onAutoReconnectChange = { enabled ->
                            appSettings = appSettings.copy(autoReconnect = enabled)
                            settingsMessage = if (enabled) {
                                appText("已开启断线自动重连。", "Auto reconnect enabled.", resolvedLanguage)
                            } else {
                                appText("已关闭断线自动重连。", "Auto reconnect disabled.", resolvedLanguage)
                            }
                        },
                        onSpeedTestOptionsChange = { size, server -> AppController.edit { StateOps.setSpeedTestOptions(it, size, server) } },
                        onHeartbeatIntervalChange = { minutes ->
                            AppController.edit { StateOps.setHeartbeat(it, minutes) }
                            settingsMessage = appText("心跳检测间隔已设置为 $minutes 分钟。", "Fallback check interval set to $minutes minutes.", "Интервал проверки резервного узла: $minutes мин.", resolvedLanguage)
                        },
                        onVpnMtuChange = ::updateVpnMtu,
                        onProxyQuicChange = ::updateProxyQuic,
                        onDailyAutoUpdateChange = { enabled ->
                            appSettings = appSettings.copy(dailyAutoUpdate = enabled)
                            settingsMessage = if (enabled) {
                                appText("已开启每日自动更新。仅在非计费网络下执行。", "Daily updates enabled on unmetered networks.", resolvedLanguage)
                            } else {
                                appText("已关闭每日自动更新。", "Daily updates disabled.", resolvedLanguage)
                            }
                        },
                        onUpdateNotificationsChange = ::setUpdateNotificationsEnabled,
                        onSubscriptionRemindersChange = ::setSubscriptionRemindersEnabled,
                        updateBadge = updateBadge,
                        onSyncNow = ::syncAllResources,
                        onDnsChange = ::updateDnsSettings,
                        onLogLevelChange = { level ->
                            appSettings = appSettings.copy(logLevel = level)
                            settingsMessage = appText("日志级别已切换为 ${level.displayName}。", "Log level changed to ${level.displayName}.", "Уровень журналов изменён на ${level.displayName}.", resolvedLanguage)
                        },
                        onAddQuickSettingsTile = ::requestQuickSettingsTile,
                        onViewLogs = ::openLogViewer,
                        onOpenAbout = { navigateSecondary(AppScreen.About) },
                        onOpenMcp = { navigateSecondary(AppScreen.Mcp) },
                        onOpenWifiRules = { navigateSecondary(AppScreen.WifiRules) },
                    )

                    AppScreen.About -> AboutScreen(
                        padding = padding,
                        appVersion = APP_DISPLAY_VERSION,
                        coreVersion = xraySnapshot.version,
                        systemVersion = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
                        updateBadge = updateBadge,
                        onBack = ::onBack,
                        onOpenUpdates = ::openUpdateScreen,
                        onOpenLicenses = { navigateSecondary(AppScreen.OpenSourceLicenses) },
                        onOpenFailed = {
                            runtimeMessage = tr("没有可以打开链接的浏览器。", "No browser available to open the link.", "Нет браузера, чтобы открыть ссылку.")
                        },
                    )

                    AppScreen.Tailscale -> TailscaleScreen(
                        padding = padding,
                        settings = appSettings,
                        snapshot = tailscaleSnapshot,
                        onBack = ::onBack,
                        onEnabledChange = { enabled ->
                            val next = StateOps.setTailscaleEnabled(currentPersistedState(), enabled).settings
                            if (!enabled) {
                                appSettings = next
                                scope.launch {
                                    TailscaleRuntimeManager.stopNow(context)
                                    runtimeMessage = "Tailscale 已关闭。"
                                    reconnectForTailscaleChange("Tailscale 已关闭，正在重新加载分流…")
                                }
                            } else {
                                appSettings = next
                                connectTailscale(next.tailscaleAuthKey)
                            }
                        },
                        onAuthKeyChange = { authKey ->
                            appSettings = appSettings.copy(tailscaleAuthKey = authKey)
                        },
                        onControlUrlChange = { url ->
                            appSettings = appSettings.copy(tailscaleControlUrl = url)
                        },
                        onAlwaysDerpChange = { enabled ->
                            restartTailscaleForSettings(
                                appSettings.copy(tailscaleAlwaysUseDerp = enabled),
                                if (enabled) "已启用始终使用 DERP。" else "已允许 Tailscale 尝试直连 UDP。",
                            )
                        },
                        onConnect = ::connectTailscale,
                        onRefresh = {
                            scope.launch {
                                TailscaleRuntimeManager.refresh(context)
                                    .onFailure { error -> runtimeMessage = error.message ?: "无法刷新 Tailscale 状态。" }
                            }
                        },
                        onSubnetRoutesChange = { routes ->
                            val normalizedRoutes = routes
                                .mapNotNull(::normalizePrivateTailscaleSubnet)
                                .distinct()
                            val advertisedRoutes = tailscaleSnapshot.peers
                                .flatMap { it.routes }
                                .mapNotNull(::normalizePrivateTailscaleSubnet)
                                .toSet()
                            val previousEffectiveRoutes = appSettings.tailscaleSubnetRoutes
                                .mapNotNull(::normalizePrivateTailscaleSubnet)
                                .filter { it in advertisedRoutes }
                                .toSet()
                            val nextEffectiveRoutes = normalizedRoutes
                                .filter { it in advertisedRoutes }
                                .toSet()
                            AppController.edit { StateOps.setTailscaleSubnets(it, normalizedRoutes) }
                            val message = when {
                                normalizedRoutes.isEmpty() -> "已关闭 Tailscale 子网访问。"
                                nextEffectiveRoutes.isEmpty() -> "子网设置已保存，当前 Tailnet 尚未公布对应路由。"
                                else -> tr("已启用子网：${nextEffectiveRoutes.joinToString()}", "Subnets enabled: ${nextEffectiveRoutes.joinToString()}", "Включены подсети: ${nextEffectiveRoutes.joinToString()}")
                            }
                            runtimeMessage = message
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                            if (previousEffectiveRoutes != nextEffectiveRoutes) {
                                reconnectForTailscaleChange("Tailscale 子网设置已变更，正在重新加载分流…")
                            }
                        },
                        onExitNodeChange = { nodeId ->
                            val previousNodeId = appSettings.tailscaleExitNodeId
                            val targetNodeName = tailscaleSnapshot.peers
                                .firstOrNull { it.id == nodeId }
                                ?.let { peer -> peer.name.ifBlank { peer.dnsName } }
                            AppController.edit { StateOps.setTailscaleExitNode(it, nodeId) }
                            scope.launch {
                                TailscaleRuntimeManager.setExitNode(context, nodeId)
                                    .onSuccess {
                                        val successMessage = if (nodeId.isBlank()) {
                                            "已取消 Tailscale 出口节点。"
                                        } else {
                                            tr("已切换出口节点：${targetNodeName ?: "所选设备"}", "Exit node: ${targetNodeName ?: "the selected device"}", "Выходной узел: ${targetNodeName ?: "выбранное устройство"}")
                                        }
                                        runtimeMessage = successMessage
                                        Toast.makeText(context, successMessage, Toast.LENGTH_SHORT).show()
                                        // Xray only needs a config reload when
                                        // the fallback changes between normal
                                        // proxy and Tailscale. Switching from
                                        // one exit node to another is handled
                                        // entirely inside the live bridge.
                                        if (previousNodeId.isBlank() != nodeId.isBlank()) {
                                            reconnectForTailscaleChange("出口路由模式已变更，正在重新加载分流…")
                                        }
                                    }
                                    .onFailure { error ->
                                        AppController.edit { StateOps.setTailscaleExitNode(it, previousNodeId) }
                                        val failureMessage = error.message ?: "无法切换 Tailscale 出口节点。"
                                        runtimeMessage = failureMessage
                                        Toast.makeText(context, failureMessage, Toast.LENGTH_SHORT).show()
                                    }
                            }
                        },
                        onLogout = {
                            scope.launch {
                                TailscaleRuntimeManager.logout(context)
                                    .onSuccess {
                                        appSettings = appSettings.copy(
                                            tailscaleEnabled = false,
                                            tailscaleExitNodeId = "",
                                        )
                                        runtimeMessage = "已从 Tailscale 退出并移除此设备。"
                                        reconnectForTailscaleChange("Tailscale 已退出，正在重新加载分流…")
                                    }
                                    .onFailure { error -> runtimeMessage = error.message ?: "退出 Tailscale 失败。" }
                            }
                        },
                    )

                    AppScreen.OpenSourceLicenses -> OpenSourceLicensesScreen(
                        padding = padding,
                        onBack = ::onBack,
                    )

                    AppScreen.Mcp -> McpScreen(
                        padding = padding,
                        onBack = ::onBack,
                    )

                    AppScreen.Stats -> StatsScreen(
                        padding = padding,
                        onBack = ::onBack,
                    )

                    AppScreen.WifiRules -> WifiRulesScreen(
                        padding = padding,
                        onBack = ::onBack,
                    )

                    AppScreen.Update -> UpdateScreen(
                        padding = padding,
                        state = updateState,
                        currentVersionName = AppUpdateManager.currentVersionName(context),
                        currentVersionCode = AppUpdateManager.currentVersionCode(context),
                        onBack = ::onBack,
                        onCheck = { checkForUpdates(promptIfLatest = true) },
                        onDownload = ::downloadUpdateApk,
                        onInstall = ::installDownloadedUpdate,
                    )

                    AppScreen.LogViewer -> LogViewerScreen(
                        padding = padding,
                        logs = logViewerText,
                        onBack = ::onBack,
                        onRefresh = ::openLogViewer,
                    )

                    AppScreen.LocalNodeBuilder -> LocalNodeBuilderScreen(
                        padding = padding,
                        draft = localNodeDraft,
                        compatibilityWarning = localNodeCompatibilityWarning,
                        message = localNodeBuilderMessage,
                        editing = editingLocalNodeId != null,
                        onBack = ::onBack,
                        onDraftChange = {
                            localNodeDraft = it
                            localNodeBuilderMessage = null
                        },
                        onSave = ::saveLocalNodeDraft,
                    )

                    AppScreen.QrScanner -> QrScannerScreen(
                        padding = padding,
                        onBack = ::onBack,
                        onDetected = { rawValue ->
                            importScannedCode(rawValue)
                        },
                        onScanError = { message ->
                            runtimeMessage = message
                        },
                    )

                    AppScreen.Me -> MeScreen(
                        padding = padding,
                        connectionStatus = connectionStatus,
                        proxyMode = proxyMode,
                        server = selectedServer,
                        lightThemeEnabled = lightTheme,
                        onToggleTheme = ::toggleThemeMode,
                        onOpenSubscriptions = { navigateSecondary(AppScreen.Subscriptions) },
                        onOpenDiagnostics = { navigateSecondary(AppScreen.Diagnostics) },
                        onOpenSettings = { navigateSecondary(AppScreen.Settings) },
                        onOpenTailscale = { navigateSecondary(AppScreen.Tailscale) },
                        onOpenStats = { navigateSecondary(AppScreen.Stats) },
                        onOpenPermission = { navigateSecondary(AppScreen.Permission) },
                        tailscaleEnabled = appSettings.tailscaleEnabled,
                        vpnPermissionGranted = vpnPermissionGranted,
                        updateBadge = updateBadge,
                    )

                    AppScreen.MediaRouting -> MediaRoutingScreen(
                        padding = padding,
                        enabled = appSettings.streamingRoutingEnabled,
                        connectionStatus = connectionStatus,
                        hasPendingChanges = pendingStreamingRoutingApply,
                        services = StreamingMediaManager.services,
                        selections = appSettings.streamingSelections,
                        currentServer = mediaRoutingDefaultServer,
                        servers = servers.toList(),
                        onBack = ::onBack,
                        onEnabledChange = ::updateStreamingRoutingEnabled,
                        onApplyChanges = ::applyStreamingRoutingChanges,
                        onOpenService = { serviceId ->
                            selectedStreamingServiceId = serviceId
                            navigateSecondary(AppScreen.MediaRoutingNodePicker)
                        },
                        unappliedServiceIds = unappliedStreamingServices,
                    )

                    AppScreen.MediaRoutingNodePicker -> MediaRoutingNodePickerScreen(
                        padding = padding,
                        service = selectedStreamingService,
                        currentServer = mediaRoutingDefaultServer,
                        groups = serverGroups.filter { it.type == ServerGroupType.Local || it.type == ServerGroupType.Subscription },
                        servers = servers.toList(),
                        selectedServerId = appSettings.streamingSelections
                            .firstOrNull { it.serviceId == selectedStreamingService?.id }
                            ?.serverId
                            ?.takeIf { serverId -> serverId == StreamingMediaManager.DIRECT || servers.any { it.id == serverId } }
                            .orEmpty(),
                        onBack = ::onBack,
                        onSelect = { serverId ->
                            selectedStreamingService?.id?.let { serviceId ->
                                updateStreamingServiceSelection(serviceId, serverId)
                            }
                            onBack()
                        },
                    )

                    AppScreen.PreProxyNodePicker -> PreProxyNodePickerScreen(
                        padding = padding,
                        mode = nodeLinkPickerMode,
                        server = servers.firstOrNull { it.id == preProxyPickerOwnerNodeId }
                            ?: selectedServer,
                        group = selectedServerGroup,
                        candidates = servers.filter { candidate ->
                            val ownerNodeId = preProxyPickerOwnerNodeId ?: selectedServerId
                            val ownerNode = servers.firstOrNull { it.id == ownerNodeId } ?: selectedServer
                            val ownerSupportsCurrentMode = when (nodeLinkPickerMode) {
                                NodeLinkPickerMode.PreProxy -> ownerNode?.let(ManualNodeFactory::supportsPreProxy) == true
                                NodeLinkPickerMode.Fallback -> ownerNode?.let { owner ->
                                    ManualNodeFactory.isRunnable(owner) &&
                                        NodeLatencyTester.supportsHeartbeatFallback(owner)
                                } == true
                            }
                            // Any runnable node can be a hop or a fallback, compatibility-core ones included.
                            candidate.id != ownerNodeId &&
                                ownerSupportsCurrentMode &&
                                ManualNodeFactory.isRunnable(candidate)
                        },
                        selectedServerId = (
                            servers.firstOrNull { it.id == preProxyPickerOwnerNodeId }
                                ?: selectedServer
                            )?.let { owner ->
                                when (nodeLinkPickerMode) {
                                    NodeLinkPickerMode.PreProxy -> owner.preProxyNodeId
                                    NodeLinkPickerMode.Fallback -> owner.fallbackNodeId
                                }
                            }.orEmpty(),
                        onBack = ::onBack,
                        onSelect = { targetNodeId ->
                            when (nodeLinkPickerMode) {
                                NodeLinkPickerMode.PreProxy -> updateNodePreProxy(preProxyPickerOwnerNodeId ?: selectedServerId, targetNodeId)
                                NodeLinkPickerMode.Fallback -> updateNodeFallback(preProxyPickerOwnerNodeId ?: selectedServerId, targetNodeId)
                            }
                            onBack()
                        },
                    )

                    AppScreen.CustomRules -> CustomRulesScreen(
                        padding = padding,
                        sources = ruleSources.filterNot { it.systemDefault || RuleSourceManager.isTopRule(it) },
                        selectedRuleSourceId = selectedRuleSourceId,
                        updatingIds = ruleUpdateInFlight.keys,
                        globalProxyEnabled = appSettings.globalProxyEnabled,
                        onBack = ::onBack,
                        onSelectSource = { sourceId ->
                            selectedRuleSourceId = sourceId
                            navigateSecondary(AppScreen.RuleSourceDetail)
                        },
                        onToggleEnabled = ::toggleRuleSourceEnabled,
                        onRefreshSource = ::refreshRuleSource,
                        onAddTextSource = {
                            ruleEditorSourceId = null
                            ruleEditorKind = RuleSourceKind.LocalText
                            navigateSecondary(AppScreen.AddRuleSource)
                        },
                        onAddSource = {
                            ruleEditorSourceId = null
                            ruleEditorKind = RuleSourceKind.RemoteUrl
                            navigateSecondary(AppScreen.AddRuleSource)
                        },
                    )

                    AppScreen.DefaultRules -> DefaultRulesScreen(
                        padding = padding,
                        sources = ruleSources.filter { it.systemDefault },
                        selectedRuleSourceId = selectedRuleSourceId,
                        updatingIds = ruleUpdateInFlight.keys,
                        region = appSettings.geoRoutingRegion,
                        globalProxyEnabled = appSettings.globalProxyEnabled,
                        onBack = ::onBack,
                        onSelectSource = { sourceId ->
                            selectedRuleSourceId = sourceId
                            navigateSecondary(AppScreen.RuleSourceDetail)
                        },
                        onToggleEnabled = ::toggleRuleSourceEnabled,
                        onRefreshSource = ::refreshRuleSource,
                    )

                    AppScreen.RuleSourceDetail -> RuleSourceDetailScreen(
                        padding = padding,
                        summary = ruleDetailSummary,
                        updating = selectedRuleSource?.id?.let { ruleUpdateInFlight[it] == true } == true,
                        message = ruleMessage,
                        onBack = ::onBack,
                        onRefresh = { selectedRuleSource?.id?.let(::refreshRuleSource) },
                        onEdit = {
                            ruleEditorSourceId = selectedRuleSource?.id
                            ruleEditorKind = selectedRuleSource?.sourceKind ?: RuleSourceKind.RemoteUrl
                            navigateSecondary(AppScreen.AddRuleSource)
                        },
                        onDelete = { selectedRuleSource?.id?.let(::deleteRuleSource) },
                    )

                    AppScreen.AddRuleSource -> AddRuleSourceScreen(
                        padding = padding,
                        editingSource = ruleSources.firstOrNull { it.id == ruleEditorSourceId },
                        sourceKind = ruleEditorKind,
                        servers = servers,
                        onBack = ::onBack,
                        onSubmit = { name, content, type, sourceKind, policy ->
                            saveRuleSourceEdits(ruleEditorSourceId, name, content, type, sourceKind, policy)
                        },
                        topPriority = ruleEditorSourceId == RuleSourceManager.TOP_RULE_ID,
                    )

                    else -> Unit
                    }
                }
                }
            }

                ruleAnalysisReport?.takeIf { screen == AppScreen.Rules }?.let { report ->
                    RuleAnalysisReportOverlay(report = report, onDismiss = { ruleAnalysisReport = null })
                }

                if (blockingReconnectInFlight) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ModalScrimColor)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = ModalSurfaceColor,
                        tonalElevation = 0.dp,
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 28.dp, vertical = 24.dp)
                                .widthIn(min = 220.dp, max = 280.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            CircularProgressIndicator(
                                color = Primary,
                                strokeWidth = 3.dp,
                            )
                            Text(
                                text = uiText("正在重新连接"),
                                color = TextPrimary,
                                fontSize = TypeScale.SectionTitle,
                                lineHeight = TypeScale.SectionTitleLine,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = blockingReconnectMessage?.let { uiText(it) }
                                    ?: uiText(
                                        "正在重新连接 VPN 并应用新的流媒体分流设置，请稍候…",
                                        "Reconnecting VPN to apply changes. Please wait...",
                                    ),
                                color = TextSecondary,
                                fontSize = TypeScale.Body,
                                lineHeight = TypeScale.BodyLine,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
            val promptServer = servers.firstOrNull { it.id == pendingHomeSwitchPromptServerId }
            if (screen == AppScreen.Servers && promptServer != null) {
                PendingSwitchBanner(
                    serverName = promptServer.name,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 96.dp),
                    onClick = {
                        // The banner says "Switch": switch right away instead of
                        // sending the user to Home to tap a second Switch.
                        pendingHomeSwitchPromptServerId = null
                        connectOrSwitchServer(promptServer, navigateHomeAfterStart = true)
                    },
                )
                }
            }
        }
    }
    }
}

/** How long a confirmation notice stays at the top of Settings / Rules. */
private const val NOTICE_VISIBLE_MS = 4_000L
private const val BLOCKING_RECONNECT_TIMEOUT_MS = 20_000L
