package com.example.blocker

import android.app.*
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

class BlockVpnService : VpnService() {
    companion object {
        const val ACTION_STOP = "STOP"
        const val ACTION_RELOAD = "RELOAD"
        @Volatile
        var isRunning: Boolean = false
    }

    private val blocked = setOf("example.com") // harmless test site
    private val upstream = "1.1.1.3"           // Cloudflare family DNS
    private var tun: ParcelFileDescriptor? = null
    private var watcher: ScheduledExecutorService? = null
    private var lastHandledPackage: String = ""
    private var lastHandledAt: Long = 0L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                close()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RELOAD -> {
                close()
            }
        }
        if (tun != null) return START_STICKY
        val builder = Builder()
            .setSession("Blocker")
            .addAddress("10.0.0.2", 32)
            .addDnsServer("10.0.0.1")
            .addRoute("10.0.0.1", 32) // IPv4 DNS goes through us
            .addAddress("fd00:1::2", 128)
            .addDnsServer("fd00:1::1")
            .addRoute("fd00:1::1", 128) // IPv6 DNS also goes through us
            .setBlocking(true)

        for (pkg in AppRules.disallowedPackages(this)) {
            try {
                builder.addDisallowedApplication(pkg)
            } catch (_: Exception) {
                // Skip uninstalled package names.
            }
        }

        val fd = builder.establish() ?: return START_NOT_STICKY
        tun = fd
        isRunning = true
        Thread { run(fd) }.start()
        startAppWatcher()
        return START_STICKY
    }

    private fun startAppWatcher() {
        watcher?.shutdownNow()
        val sched = Executors.newSingleThreadScheduledExecutor()
        watcher = sched
        sched.scheduleWithFixedDelay({
            try {
                checkForegroundApp()
            } catch (_: Exception) {
            }
        }, 1500L, 1500L, TimeUnit.MILLISECONDS)
    }

    private fun checkForegroundApp() {
        if (!AppRules.hasRestrictedApps(this) || !AppRules.hasUsageAccess(this)) return
        val usm = getSystemService(UsageStatsManager::class.java) ?: return
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(now - 5000L, now)
        val event = UsageEvents.Event()
        val resumedType = if (Build.VERSION.SDK_INT >= 29) {
            UsageEvents.Event.ACTIVITY_RESUMED
        } else {
            @Suppress("DEPRECATION")
            UsageEvents.Event.MOVE_TO_FOREGROUND
        }
        var currentPkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == resumedType) {
                currentPkg = event.packageName
            }
        }
        val pkg = currentPkg ?: return
        if (pkg == packageName || AppRules.isProtectedApp(this, pkg)) return

        val mode = AppRules.getMode(this, pkg)
        if (mode == AppMode.ALLOW) return
        if (mode == AppMode.DELAY && AppRules.hasTempAllow(this, pkg, now)) return
        if (pkg == lastHandledPackage && now - lastHandledAt < 4000L) return

        lastHandledPackage = pkg
        lastHandledAt = now
        val intent = Intent(this, BlockActivity::class.java).apply {
            putExtra(BlockActivity.EXTRA_PACKAGE, pkg)
            putExtra(BlockActivity.EXTRA_DELAY_MODE, mode == AppMode.DELAY)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
        }
        val label = AppRules.labelForPackage(this, pkg)
        postNotification(
            if (mode == AppMode.DELAY) "Pause before opening $label" else "Blocked $label — tap for something to read",
            intent
        )
    }

    private fun run(fd: ParcelFileDescriptor) {
        val input = FileInputStream(fd.fileDescriptor)
        val output = FileOutputStream(fd.fileDescriptor)
        val pool = Executors.newFixedThreadPool(8)
        val buffer = ByteArray(32767)
        try {
            while (true) {
                val n = input.read(buffer)
                if (n <= 0) continue
                val packet = buffer.copyOf(n)
                pool.execute { try { handle(packet, output) } catch (_: Exception) {} }
            }
        } catch (_: Exception) {} finally { pool.shutdown() }
    }

    private fun handle(p: ByteArray, out: FileOutputStream) {
        if (p.isEmpty()) return
        val version = (p[0].toInt() ushr 4) and 0xF
        val ipLen = when (version) {
            4 -> {
                if (p.size < 28 || (p[9].toInt() and 0xFF) != 17) return
                (p[0].toInt() and 0xF) * 4
            }
            6 -> {
                if (p.size < 48 || (p[6].toInt() and 0xFF) != 17) return
                40
            }
            else -> return
        }
        if (p.size < ipLen + 12) return
        val port = ((p[ipLen + 2].toInt() and 255) shl 8) or (p[ipLen + 3].toInt() and 255)
        if (port != 53) return
        val query = p.copyOfRange(ipLen + 8, p.size)
        val host = hostOf(query)

        val allBlocked = blocked + AppRules.blockedDomains(this)
        val isBlocked = !AppRules.isProtectedDomain(host) &&
            !Allowlist.isAllowed(this, host) &&
            allBlocked.any { host == it || host.endsWith(".$it") }

        val answer = if (isBlocked) {
            notifyBlocked(host)
            query.copyOf().also { it[2] = 0x81.toByte(); it[3] = 0x83.toByte() } // "no such domain"
        } else forward(query)
        val reply = if (version == 4) wrapV4(p, ipLen, answer) else wrapV6(p, answer)
        synchronized(out) { out.write(reply) }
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

    private fun forward(q: ByteArray): ByteArray = DatagramSocket().use { s ->
        s.soTimeout = 3000
        s.send(DatagramPacket(q, q.size, InetAddress.getByName(upstream), 53))
        val r = DatagramPacket(ByteArray(4096), 4096)
        s.receive(r)
        r.data.copyOf(r.length)
    }

    // Builds the IPv4 + UDP reply with addresses and ports swapped.
    private fun wrapV4(req: ByteArray, ip: Int, dns: ByteArray): ByteArray {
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

    // Builds the IPv6 + UDP reply with addresses, ports, and required UDP checksum.
    private fun wrapV6(req: ByteArray, dns: ByteArray): ByteArray {
        val udpLen = 8 + dns.size
        val r = ByteArray(40 + udpLen)
        fun put(at: Int, v: Int) { r[at] = (v shr 8).toByte(); r[at + 1] = v.toByte() }
        r[0] = 0x60; put(4, udpLen); r[6] = 17; r[7] = 64
        req.copyInto(r, 8, 24, 40)
        req.copyInto(r, 24, 8, 24)
        req.copyInto(r, 40, 42, 44)
        req.copyInto(r, 42, 40, 42)
        put(44, udpLen)
        dns.copyInto(r, 48)
        put(46, udpChecksumV6(r, udpLen))
        return r
    }

    private fun udpChecksumV6(r: ByteArray, udpLen: Int): Int {
        var sum = 0
        fun addWords(from: Int, to: Int) {
            var i = from
            while (i + 1 < to) {
                sum += ((r[i].toInt() and 0xFF) shl 8) or (r[i + 1].toInt() and 0xFF)
                i += 2
            }
            if (i < to) sum += (r[i].toInt() and 0xFF) shl 8
        }
        addWords(8, 40)
        sum += (udpLen ushr 16) + (udpLen and 0xFFFF)
        sum += 17
        addWords(40, r.size)
        while (sum > 0xFFFF) sum = (sum and 0xFFFF) + (sum ushr 16)
        val cs = sum.inv() and 0xFFFF
        return if (cs == 0) 0xFFFF else cs
    }

    private fun notifyBlocked(host: String) {
        val intent = Intent(this, BlockActivity::class.java).apply {
            putExtra(BlockActivity.EXTRA_HOST, host)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
        }
        postNotification("Blocked $host — tap for something to read", intent)
    }

    private fun postNotification(text: String, intent: Intent) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("b", "Blocked", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        nm.notify(1, Notification.Builder(this, "b")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("Take a moment")
            .setContentText(text)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build())
    }

    private fun close() {
        isRunning = false
        watcher?.shutdownNow()
        watcher = null
        tun?.close()
        tun = null
    }

    override fun onRevoke() { close(); stopSelf() }
    override fun onDestroy() { close(); super.onDestroy() }
}
