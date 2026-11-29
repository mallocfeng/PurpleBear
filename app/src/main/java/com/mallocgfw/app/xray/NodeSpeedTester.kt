package com.mallocgfw.app.xray

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.mallocgfw.app.core.AppController
import com.mallocgfw.app.model.AppSettings
import com.mallocgfw.app.model.ServerNode
import com.mallocgfw.app.model.SpeedTestServers
import com.mallocgfw.app.model.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Download speed of one node: a real download through the node (and its
 * pre-proxy chain) in the :probe process, which is outside the VPN, so it
 * works connected or not and measures the node rather than the current route.
 *
 * At most [AppSettings.speedTestSizeMb] are downloaded, for at most
 * [DURATION_MS]; one test at a time, since parallel downloads share the line.
 */
object NodeSpeedTester {
    const val DURATION_MS = 10_000L
    private const val HEADER_TIMEOUT_SECONDS = 8
    private val mutex = Mutex()

    /** Nodes run by the compatibility core (mihomo) can't be probed this way. */
    fun supports(context: Context, node: ServerNode): Boolean = probeConfig(context, node) != null

    fun unsupportedMessage(): String = tr(
        "兼容内核运行的节点（TUIC、AnyTLS、Snell 等）暂不支持下载测速。",
        "Nodes run by the compatibility core (TUIC, AnyTLS, Snell…) can't be download-tested yet.",
        "Узлы ядра совместимости (TUIC, AnyTLS, Snell…) пока нельзя проверить загрузкой.",
    )

    /** The most data one test may use. */
    fun maxBytes(settings: AppSettings): Long = settings.speedTestSizeMb.toLong() * 1024L * 1024L

    /** Bytes per second; throws with a readable message when the test fails. */
    suspend fun measure(context: Context, node: ServerNode, settings: AppSettings): Long = withContext(Dispatchers.IO) {
        val config = probeConfig(context, node) ?: error(unsupportedMessage())
        val maxBytes = maxBytes(settings)
        val url = SpeedTestServers.url(settings.speedTestServer, maxBytes)
            ?: SpeedTestServers.url(SpeedTestServers.CLOUDFLARE, maxBytes)!!
        val result = mutex.withLock {
            try {
                LatencyProbeClient.downloadSpeed(context, config, url, maxBytes, DURATION_MS, HEADER_TIMEOUT_SECONDS)
            } catch (error: LatencyProbeClient.ProbeUnavailable) {
                error(tr("测速进程无法运行：${error.message}", "The test process couldn't run: ${error.message}", "Процесс проверки не запустился: ${error.message}"))
            }
        }
        result.error?.let { reason ->
            val tidy = reason.replace(Regex("^[A-Za-z]+ \"[^\"]*\": "), "").take(120)
            error(tr("经节点下载失败：$tidy", "Download through the node failed: $tidy", "Загрузка через узел не удалась: $tidy"))
        }
        result.bytesPerSecond.coerceAtLeast(1L)
    }

    /** Whether the phone is on Wi-Fi or another unmetered network (download tests use data). */
    fun onUnmeteredNetwork(context: Context): Boolean = runCatching {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return@runCatching false
        @Suppress("DEPRECATION")
        connectivity.allNetworks.any { network ->
            val caps = connectivity.getNetworkCapabilities(network) ?: return@any false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                // A phone's hotspot is Wi-Fi too, but metered: go by the flag.
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        }
    }.getOrDefault(false)

    private fun probeConfig(context: Context, node: ServerNode): String? = runCatching {
        XrayConfigFactory.buildProbeOutbounds(node, AppController.load(context).servers)
    }.getOrNull()
}
