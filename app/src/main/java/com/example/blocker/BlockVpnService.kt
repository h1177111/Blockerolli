package com.example.blocker

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import android.provider.Settings
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class BlockVpnService : VpnService() {
    companion object {
        private const val TAG = "BlockerVPN"
        const val ACTION_STOP = "STOP"
        const val ACTION_RELOAD = "RELOAD"
        private const val SAFESEARCH_CACHE_TTL_MS = 15 * 60_000L
        @Volatile
        var isRunning: Boolean = false
        @Volatile
        private var suppressExampleRedirectUntil: Long = 0L
        @Volatile
        private var suppressAllRedirectsUntil: Long = 0L

        fun suppressExampleRedirectFor(durationMillis: Long) {
            suppressExampleRedirectUntil = System.currentTimeMillis() + durationMillis
        }

        fun clearExampleRedirectSuppression() {
            suppressExampleRedirectUntil = 0L
        }

        fun suppressRedirectsFor(durationMillis: Long) {
            val until = System.currentTimeMillis() + durationMillis.coerceAtLeast(0L)
            if (until > suppressAllRedirectsUntil) {
                suppressAllRedirectsUntil = until
            }
        }

        fun start(context: Context) {
            BlockerNotifications.startForegroundServiceCompat(
                context,
                Intent(context, BlockVpnService::class.java)
            )
        }

        fun reload(context: Context) {
            BlockerNotifications.startForegroundServiceCompat(
                context,
                Intent(context, BlockVpnService::class.java).setAction(ACTION_RELOAD)
            )
        }

        fun stop(context: Context) {
            BlockerNotifications.startForegroundServiceCompat(
                context,
                Intent(context, BlockVpnService::class.java).setAction(ACTION_STOP)
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        AdultHostsIndex.preloadAsync(this)
        installReceiver = PackageInstallMonitor.register(this)
        try {
            SetupPrefs.syncNewInstalledApps(this)
        } catch (_: Exception) {
        }
    }

    private val blocked = setOf("example.com") // harmless test site
    private val upstreams = listOf(
        "1.1.1.3",
        "1.0.0.3",
        "2606:4700:4700::1113",
        "2606:4700:4700::1003"
    ) // Cloudflare 1.1.1.1 for Families (malware & adult)
    private val upstreamAddresses: List<InetAddress> by lazy {
        upstreams.mapNotNull { ip ->
            try {
                InetAddress.getByName(ip)
            } catch (_: Exception) {
                null
            }
        }
    }
    private val safeSearchCache = ConcurrentHashMap<String, Pair<ByteArray, Long>>()
    private val blockedDomainsLock = Any()
    @Volatile
    private var cachedBlockedDomains: Set<String> = blocked
    private var cachedBlockedVersion: Long = -1L
    private var cachedBlockedAt: Long = 0L
    private var cachedBlockedProxyFlag: Boolean = false
    private var tun: ParcelFileDescriptor? = null
    private var dnsPool: ExecutorService? = null
    private var watcher: ScheduledExecutorService? = null
    private var installReceiver: BroadcastReceiver? = null
    private val redirectLock = Any()
    private var lastRedirectAt: Long = 0L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(
            BlockerNotifications.VPN_NOTIFICATION_ID,
            BlockerNotifications.buildServiceNotification(
                this,
                getString(R.string.vpn_notification_title),
                getString(R.string.vpn_notification_text)
            )
        )

        when (intent?.action) {
            ACTION_STOP -> {
                BlockerLog.d(TAG) { "Stopping VPN protection via ACTION_STOP" }
                AppRules.setProtectionEnabled(this, false)
                close(removeForeground = true, releaseCaches = true)
                stopSelf()
                AppBlockerEngine.syncServices(this)
                return START_NOT_STICKY
            }
            ACTION_RELOAD -> {
                BlockerLog.d(TAG) { "Reloading VPN tunnel routes and rules" }
                invalidateBlockedDomainsCache()
                close(removeForeground = false, releaseCaches = false)
            }
        }
        if (tun != null) return START_STICKY

        val fd = establishTun() ?: run {
            BlockerLog.w(TAG, "Builder.establish() returned null")
            close(removeForeground = true, releaseCaches = true)
            stopSelf()
            return START_NOT_STICKY
        }
        tun = fd
        isRunning = true
        AppRules.setProtectionEnabled(this, true)
        AppBlockerEngine.syncServices(this)
        BlockerLog.d(TAG) { "VPN tunnel established; disallowedPackages=${AppRules.disallowedPackages(this).size}" }
        Thread({ run(fd) }, "blockerolli-vpn-tun").apply {
            isDaemon = true
            start()
        }
        startAppWatcher()
        return START_STICKY
    }

    private fun establishTun(): ParcelFileDescriptor? {
        return try {
            configureBuilder(includeIpv6 = true).establish()
        } catch (e: Exception) {
            BlockerLog.w(TAG, "IPv6 VPN setup unavailable, falling back to IPv4 DNS", e)
            null
        } ?: try {
            configureBuilder(includeIpv6 = false).establish()
        } catch (e: Exception) {
            BlockerLog.w(TAG, "VPN establish failed", e)
            null
        }
    }

    private fun configureBuilder(includeIpv6: Boolean): Builder {
        val builder = Builder()
            .setSession("Blockerolli")
            .addAddress("10.0.0.2", 32)
            .addDnsServer("10.0.0.1")
            .addRoute("10.0.0.1", 32) // only DNS goes through us
            .setBlocking(true)

        if (includeIpv6) {
            builder
                .addAddress("fd00:b10c::2", 128)
                .addDnsServer("fd00:b10c::1")
                .addRoute("fd00:b10c::1", 128)
        }

        for (pkg in AppRules.disallowedPackages(this)) {
            try {
                builder.addDisallowedApplication(pkg)
            } catch (_: Exception) {
                // Skip uninstalled package names.
            }
        }
        return builder
    }

    private fun startAppWatcher() {
        watcher?.shutdownNow()
        val sched = Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "blockerolli-vpn-watcher").apply { isDaemon = true }
        }
        watcher = sched
        sched.scheduleWithFixedDelay({
            try {
                AppBlockerEngine.checkUsageStats(this)
            } catch (_: Exception) {
            }
        }, 1500L, 1500L, TimeUnit.MILLISECONDS)
    }

    private fun run(fd: ParcelFileDescriptor) {
        val input = FileInputStream(fd.fileDescriptor)
        val output = FileOutputStream(fd.fileDescriptor)
        val workerIds = AtomicInteger(1)
        val pool = Executors.newFixedThreadPool(4) { runnable ->
            Thread(runnable, "blockerolli-dns-${workerIds.getAndIncrement()}").apply { isDaemon = true }
        }
        dnsPool = pool
        val buffer = ByteArray(32767)
        try {
            while (!Thread.currentThread().isInterrupted) {
                val n = input.read(buffer)
                if (n <= 0) continue
                val packet = buffer.copyOf(n)
                try {
                    pool.execute { try { handle(packet, output) } catch (_: Exception) {} }
                } catch (_: Exception) {
                    break
                }
            }
        } catch (_: Exception) {
        } finally {
            pool.shutdownNow()
            if (dnsPool === pool) dnsPool = null
            try {
                input.close()
            } catch (_: Exception) {
            }
            try {
                output.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun invalidateBlockedDomainsCache() {
        synchronized(blockedDomainsLock) {
            cachedBlockedVersion = -1L
            cachedBlockedAt = 0L
        }
    }

    private fun getCombinedBlockedDomains(): Set<String> {
        val now = System.currentTimeMillis()
        val version = AppRules.rulesVersion
        val proxiesOn = SetupPrefs.isBlockWebProxiesEnabled(this)
        if (cachedBlockedVersion == version &&
            cachedBlockedProxyFlag == proxiesOn &&
            now - cachedBlockedAt < 1000L
        ) {
            return cachedBlockedDomains
        }
        synchronized(blockedDomainsLock) {
            if (cachedBlockedVersion == version &&
                cachedBlockedProxyFlag == proxiesOn &&
                now - cachedBlockedAt < 1000L
            ) {
                return cachedBlockedDomains
            }
            val dynamic = AppRules.blockedDomains(this)
            val combined = if (dynamic.isEmpty()) {
                blocked
            } else {
                HashSet<String>(blocked.size + dynamic.size).apply {
                    addAll(blocked)
                    addAll(dynamic)
                }
            }
            cachedBlockedDomains = combined
            cachedBlockedVersion = version
            cachedBlockedProxyFlag = proxiesOn
            cachedBlockedAt = now
            return combined
        }
    }

    private fun handle(p: ByteArray, out: FileOutputStream) {
        if (p.isEmpty()) return
        val version = (p[0].toInt() ushr 4) and 0x0F
        when (version) {
            4 -> {
                if (p.size < 28 || (p[9].toInt() and 0xFF) != 17) return // IPv4 UDP only
                val ip = (p[0].toInt() and 15) * 4
                if (p.size < ip + 12) return
                val port = ((p[ip + 2].toInt() and 255) shl 8) or (p[ip + 3].toInt() and 255)
                if (port != 53) return
                val query = p.copyOfRange(ip + 8, p.size)
                val answer = resolveDnsQuery(query)
                val reply = wrap(p, ip, answer)
                synchronized(out) { out.write(reply) }
            }
            6 -> {
                val parsed = ProtectionPolicy.parseIpv6UdpDnsPacket(p) ?: return
                val answer = resolveDnsQuery(parsed.query)
                val reply = ProtectionPolicy.buildIpv6UdpReply(p, parsed.udpOffset, answer) ?: return
                synchronized(out) { out.write(reply) }
            }
        }
    }

    private fun resolveDnsQuery(query: ByteArray): ByteArray {
        val host = hostOf(query)

        val allowlisted = Allowlist.isAllowed(this, host)
        val protectedOrAllowed = ProtectionPolicy.isProtectedDomain(host) || allowlisted
        val allBlocked = getCombinedBlockedDomains()
        val adultIndex = if (!protectedOrAllowed) AdultHostsIndex.ensureLoaded(this) else null
        val isLocalBlocked = !allowlisted && ProtectionPolicy.isDomainBlocked(
            host = host,
            blockedDomains = allBlocked,
            allowedDomains = emptySet(),
            extraIndex = adultIndex
        )
        val safeTarget = if (!isLocalBlocked && !protectedOrAllowed && SetupPrefs.isSafeSearchEnabled(this)) {
            ProtectionPolicy.safeSearchTarget(host)
        } else {
            null
        }

        return if (isLocalBlocked) {
            BlockerLog.d(TAG) { "Blocked DNS locally: host=$host" }
            val suppress = host == "example.com" && System.currentTimeMillis() < suppressExampleRedirectUntil
            if (!suppress) {
                redirectBlocked(host)
            }
            query.copyOf().also { it[2] = 0x81.toByte(); it[3] = 0x83.toByte() } // "no such domain"
        } else if (safeTarget != null) {
            BlockerLog.d(TAG) { "SafeSearch DNS rewrite: host=$host target=$safeTarget" }
            when (ProtectionPolicy.extractDnsQuestionType(query)) {
                1 -> {
                    val ipv4 = resolveSafeSearchIpv4(safeTarget)
                    (ipv4?.let { ProtectionPolicy.buildDnsIpv4Reply(query, it) })
                        ?: forwardOrNull(query)
                        ?: ProtectionPolicy.buildDnsServFailReply(query)
                }
                28, 65 -> ProtectionPolicy.buildDnsEmptyNoErrorReply(query)
                else -> forwardOrNull(query) ?: ProtectionPolicy.buildDnsServFailReply(query)
            }
        } else {
            val forwarded = forwardOrNull(query) ?: run {
                BlockerLog.d(TAG) { "All Cloudflare Family upstreams unreachable -> SERVFAIL for host=$host" }
                return ProtectionPolicy.buildDnsServFailReply(query)
            }
            if (!protectedOrAllowed && isZeroAddressAnswer(forwarded)) {
                BlockerLog.d(TAG) { "Blocked upstream by 1.1.1.3: host=$host" }
                redirectBlocked(host)
            }
            forwarded
        }
    }

    private fun resolveSafeSearchIpv4(target: String): ByteArray? {
        val now = System.currentTimeMillis()
        val cached = safeSearchCache[target]
        if (cached != null && now - cached.second < SAFESEARCH_CACHE_TTL_MS) {
            return cached.first
        }
        return try {
            val addr = InetAddress.getAllByName(target)
                .firstOrNull { it is Inet4Address }
                ?.address
            if (addr != null && addr.size == 4) {
                safeSearchCache[target] = addr to now
                addr
            } else {
                null
            }
        } catch (_: Exception) {
            cached?.first
        }
    }

    private fun isZeroAddressAnswer(dns: ByteArray): Boolean {
        if (dns.size < 12) return false
        val qdCount = ((dns[4].toInt() and 0xFF) shl 8) or (dns[5].toInt() and 0xFF)
        val anCount = ((dns[6].toInt() and 0xFF) shl 8) or (dns[7].toInt() and 0xFF)
        if (anCount == 0) return false
        var i = 12
        fun skipName(): Boolean {
            while (i < dns.size) {
                val len = dns[i].toInt() and 0xFF
                if (len == 0) { i++; return true }
                if ((len and 0xC0) == 0xC0) { i += 2; return i <= dns.size }
                i += 1 + len
            }
            return false
        }
        repeat(qdCount) {
            if (!skipName() || i + 4 > dns.size) return false
            i += 4
        }
        repeat(anCount) {
            if (!skipName() || i + 10 > dns.size) return false
            val type = ((dns[i].toInt() and 0xFF) shl 8) or (dns[i + 1].toInt() and 0xFF)
            val rdLen = ((dns[i + 8].toInt() and 0xFF) shl 8) or (dns[i + 9].toInt() and 0xFF)
            i += 10
            if (i + rdLen > dns.size) return false
            if ((type == 1 && rdLen == 4) || (type == 28 && rdLen == 16)) {
                var allZero = true
                for (b in 0 until rdLen) {
                    if (dns[i + b].toInt() != 0) { allZero = false; break }
                }
                if (allZero) return true
            }
            i += rdLen
        }
        return false
    }

    private fun hostOf(q: ByteArray): String {
        var i = 12
        val parts = mutableListOf<String>()
        while (i < q.size && q[i].toInt() != 0) {
            val len = q[i].toInt() and 255
            if (i + 1 + len > q.size) break
            parts.add(String(q, i + 1, len))
            i += len + 1
        }
        return parts.joinToString(".").lowercase()
    }

    private fun forwardOrNull(q: ByteArray): ByteArray? {
        for (dnsAddr in upstreamAddresses) {
            try {
                return DatagramSocket().use { s ->
                    protect(s)
                    s.soTimeout = 1200
                    s.send(DatagramPacket(q, q.size, dnsAddr, 53))
                    val r = DatagramPacket(ByteArray(4096), 4096)
                    s.receive(r)
                    r.data.copyOf(r.length)
                }
            } catch (_: Exception) {
                // Try next Cloudflare Family upstream cleanly.
            }
        }
        return null
    }

    // Builds the IPv4 + UDP reply with addresses and ports swapped.
    private fun wrap(req: ByteArray, ip: Int, dns: ByteArray): ByteArray {
        val r = ByteArray(28 + dns.size)
        fun put(at: Int, v: Int) { r[at] = (v shr 8).toByte(); r[at + 1] = v.toByte() }
        r[0] = 0x45; put(2, r.size); r[8] = 64; r[9] = 17
        req.copyInto(r, 12, 16, 20)
        req.copyInto(r, 16, 12, 16)
        req.copyInto(r, 20, ip + 2, ip + 4)
        req.copyInto(r, 22, ip, ip + 2)
        put(24, 8 + dns.size)
        dns.copyInto(r, 28)
        var sum = 0
        for (i in 0 until 20 step 2) sum += ((r[i].toInt() and 255) shl 8) or (r[i + 1].toInt() and 255)
        while (sum > 0xffff) sum = (sum and 0xffff) + (sum shr 16)
        put(10, sum.inv() and 0xffff)
        return r
    }

    private fun redirectBlocked(host: String) {
        if (BlockActivity.isVisible) return
        val now = System.currentTimeMillis()
        if (now < suppressAllRedirectsUntil) return

        val pm = getSystemService(PowerManager::class.java)
        if (pm != null && !pm.isInteractive) return
        val km = getSystemService(KeyguardManager::class.java)
        if (km != null && km.isKeyguardLocked) return
        if (!Settings.canDrawOverlays(this)) return

        val allowed = synchronized(redirectLock) {
            if (now - lastRedirectAt < 6000L) return@synchronized false
            lastRedirectAt = now
            true
        }
        if (!allowed) return

        val intent = Intent(this, BlockActivity::class.java).apply {
            putExtra(BlockActivity.EXTRA_HOST, host)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        launchBlockScreen(intent)
    }

    private fun launchBlockScreen(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: Exception) {
            BlockerLog.w(TAG, "Unable to launch BlockActivity from background; grant overlay permission", e)
        }
    }

    private fun close(removeForeground: Boolean = false, releaseCaches: Boolean = false) {
        isRunning = false
        watcher?.shutdownNow()
        watcher = null
        dnsPool?.shutdownNow()
        dnsPool = null
        try {
            tun?.close()
        } catch (_: Exception) {
        }
        tun = null
        if (releaseCaches) {
            safeSearchCache.clear()
            invalidateBlockedDomainsCache()
            AdultHostsIndex.release()
        }
        if (removeForeground) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
    }

    override fun onRevoke() {
        BlockerLog.d(TAG) { "VPN revoked by system or another VPN" }
        AppRules.setProtectionEnabled(this, false)
        close(removeForeground = true, releaseCaches = true)
        stopSelf()
        AppBlockerEngine.syncServices(this)
    }

    override fun onDestroy() {
        PackageInstallMonitor.unregister(this, installReceiver)
        installReceiver = null
        close(removeForeground = true, releaseCaches = true)
        super.onDestroy()
    }
}
