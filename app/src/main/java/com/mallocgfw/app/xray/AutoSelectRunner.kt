package com.mallocgfw.app.xray

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.mallocgfw.app.MainActivity
import com.mallocgfw.app.core.AppController
import com.mallocgfw.app.core.StateOps
import com.mallocgfw.app.model.AutoRegionMode
import com.mallocgfw.app.model.AutoSelectCriterion
import com.mallocgfw.app.model.AutoSelectEngine
import com.mallocgfw.app.model.AutoSelectSettings
import com.mallocgfw.app.model.ManualNodeFactory
import com.mallocgfw.app.model.ServerNode
import com.mallocgfw.app.model.tr
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Runs the checks for automatic node selection (latency of the candidates,
 * download tests when the criterion needs them), saves the results on the
 * nodes and asks [AutoSelectEngine] what to do. The VPN service calls it on
 * its own schedule and does the switching; the screen can ask for a check
 * now ([requestCheck]) or, with the VPN off, run one itself.
 */
object AutoSelectRunner {
    /** One line of the last ranking, for the screen. */
    data class Entry(val nodeId: String, val name: String, val regionCode: String?, val latencyMs: Int?, val downloadBps: Long?)

    data class Status(
        val checking: Boolean = false,
        val progress: String? = null,
        val lastCheckAtMs: Long = 0L,
        val ranking: List<Entry> = emptyList(),
        /** How many nodes were checked / worked in the last round. */
        val checked: Int = 0,
        val working: Int = 0,
        val lastMessage: String? = null,
        val lastSwitchAtMs: Long = 0L,
        val lastSwitch: String? = null,
    )

    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status.asStateFlow()

    private val _checkRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** The VPN service listens: "check now" from the screen. */
    val checkRequests: SharedFlow<Unit> = _checkRequests.asSharedFlow()

    private val roundMutex = Mutex()

    /** Nodes checked per round at most: favourites and the best known first. */
    private const val MAX_CHECKED = 60

    fun requestCheck() {
        _checkRequests.tryEmit(Unit)
    }

    fun usable(context: Context): (ServerNode) -> Boolean = { node ->
        ManualNodeFactory.isRunnable(node) && !NodeLatencyTester.requiresDisconnectToTest(context, node)
    }

    /** The settings with the country to keep filled in, when that is what was chosen and none is set yet. */
    fun withLockedRegion(settings: AutoSelectSettings, current: ServerNode?): AutoSelectSettings {
        if (settings.regionMode != AutoRegionMode.KeepCurrent || settings.lockedRegion.isNotBlank()) return settings
        val code = current?.let(AutoSelectEngine::regionOf) ?: return settings
        return settings.copy(lockedRegion = code)
    }

    fun recordSwitch(message: String, atMs: Long = System.currentTimeMillis()) {
        _status.update { it.copy(lastSwitchAtMs = atMs, lastSwitch = message) }
    }

    /**
     * One round: check, save, decide. [currentId]: the node in use (connected)
     * or selected (not connected). [initial]: the first look of a connection.
     */
    suspend fun evaluate(
        context: Context,
        currentId: String?,
        initial: Boolean,
        lastSwitchAtMs: Long,
    ): AutoSelectEngine.Decision = roundMutex.withLock {
        val app = context.applicationContext
        var state = AppController.load(app)
        val current = state.servers.firstOrNull { it.id == currentId }
        val locked = withLockedRegion(state.settings.autoSelect, current)
        if (locked != state.settings.autoSelect) {
            state = AppController.edit { StateOps.setAutoSelect(it, locked) } ?: AppController.load(app)
        }
        val settings = state.settings.autoSelect
        val usable = usable(app)
        val pool = AutoSelectEngine.pool(state.servers, settings, usable)
        _status.update { it.copy(checking = true, progress = tr("正在检测 ${pool.size} 个节点…", "Checking ${pool.size} nodes…", "Проверка узлов: ${pool.size}…")) }
        try {
            val toCheck = (listOfNotNull(current) + pool.sortedWith(
                compareByDescending<ServerNode> { it.favorite }
                    .thenBy { if (it.latencyMs > 0 && it.stable) it.latencyMs else Int.MAX_VALUE },
            )).distinctBy { it.id }.take(MAX_CHECKED)
            val latencies = measureLatencies(app, toCheck).toMutableMap()
            // One failed check of the node in use isn't enough to leave it.
            if (current != null && current.id in latencies && latencies[current.id] == null) {
                latencies[current.id] = runCatching { NodeLatencyTester.measure(app, current) }.getOrNull()
            }
            AppController.edit { StateOps.setNodeLatencies(it, latencies) }
            val measurements = AutoSelectEngine.Measurements(latencies)

            if (settings.usesDownload && (!settings.speedOnUnmeteredOnly || NodeSpeedTester.onUnmeteredNetwork(app))) {
                runDownloadTests(app, pool, settings, measurements, current)
            }

            state = AppController.load(app)
            val freshPool = AutoSelectEngine.pool(state.servers, settings, usable)
            val freshCurrent = state.servers.firstOrNull { it.id == currentId }
            val now = System.currentTimeMillis()
            val ranked = AutoSelectEngine.rank(freshPool, settings, measurements, now)
            val decision = AutoSelectEngine.decide(freshCurrent, freshPool, ranked, settings, measurements, initial, now, lastSwitchAtMs)
            val message = when (decision) {
                is AutoSelectEngine.Decision.Stay -> decision.reason
                is AutoSelectEngine.Decision.Switch -> tr(
                    "${decision.reason}，改用 ${decision.target.name}",
                    "${decision.reason}; switching to ${decision.target.name}",
                    "${decision.reason}; переход на ${decision.target.name}",
                )
            }
            AppLogManager.append(app, "AUTO", "自动选择：检测 ${latencies.size} 个，可用 ${latencies.count { it.value != null }} 个；$message")
            _status.update {
                it.copy(
                    lastCheckAtMs = now,
                    ranking = ranked.take(10).map { entry ->
                        Entry(entry.node.id, entry.node.name, AutoSelectEngine.regionOf(entry.node), entry.latencyMs, entry.downloadBps)
                    },
                    checked = latencies.size,
                    working = latencies.count { entry -> entry.value != null },
                    lastMessage = message,
                )
            }
            decision
        } finally {
            _status.update { it.copy(checking = false, progress = null) }
        }
    }

    private suspend fun measureLatencies(context: Context, nodes: List<ServerNode>): Map<String, Int?> = coroutineScope {
        nodes.map { node ->
            async { node.id to runCatching { NodeLatencyTester.measure(context, node) }.getOrNull() }
        }.awaitAll().toMap()
    }

    /**
     * Download tests for the lowest-latency working candidates (and the node
     * in use, so there is something to compare with) whose last result is
     * older than the retest interval.
     */
    private suspend fun runDownloadTests(
        context: Context,
        pool: List<ServerNode>,
        settings: AutoSelectSettings,
        measurements: AutoSelectEngine.Measurements,
        current: ServerNode?,
    ) {
        val byLatency = AutoSelectEngine.rank(pool, settings.copy(criterion = AutoSelectCriterion.Latency), measurements, System.currentTimeMillis())
        val now = System.currentTimeMillis()
        val staleAfter = settings.speedRetestHours * AutoSelectEngine.HOUR_MS
        val targets = (byLatency.take(settings.speedCandidates).map { it.node } + listOfNotNull(current?.takeIf { measurements.works(it) }))
            .distinctBy { it.id }
            .filter { node ->
                val latest = AppController.load(context).servers.firstOrNull { it.id == node.id } ?: return@filter false
                (latest.downloadTestedAtMs == 0L || now - latest.downloadTestedAtMs >= staleAfter) && NodeSpeedTester.supports(context, latest)
            }
        val appSettings = AppController.load(context).settings
        targets.forEachIndexed { index, node ->
            _status.update {
                it.copy(progress = tr("正在测下载速度 ${index + 1}/${targets.size}：${node.name}", "Download test ${index + 1}/${targets.size}: ${node.name}", "Проверка загрузки ${index + 1}/${targets.size}: ${node.name}"))
            }
            val speed = runCatching { NodeSpeedTester.measure(context, node, appSettings) }
            speed.onFailure { AppLogManager.append(context, "AUTO", "下载测速失败：${node.name}，${it.message.orEmpty()}") }
            AppController.edit { StateOps.setNodeDownload(it, node.id, speed.getOrNull()) }
        }
    }

    // ---- notification on switch ----

    private const val CHANNEL_ID = "mallocgfw_auto_select"
    private const val NOTIFICATION_ID = 2203

    fun notifySwitch(context: Context, text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, tr("自动选择节点", "Auto-select node", "Автовыбор узла"), NotificationManager.IMPORTANCE_LOW),
            )
        }
        val launch = PendingIntent.getActivity(
            context,
            3,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setContentTitle(tr("已自动切换节点", "Switched node automatically", "Узел переключён автоматически"))
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
            .setAutoCancel(true)
            .setContentIntent(launch)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }
}
