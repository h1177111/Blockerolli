package com.example.blocker

import android.app.*
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.Executors

class BlockVpnService : VpnService() {
    private val blocked = setOf("example.com") // harmless test site
    private val upstream = "1.1.1.3"           // Cloudflare family DNS
    private var tun: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") { close(); stopSelf(); return START_NOT_STICKY }
        if (tun != null) return START_STICKY
        val fd = Builder()
            .setSession("Blocker")
            .addAddress("10.0.0.2", 32)
            .addDnsServer("10.0.0.1")
            .addRoute("10.0.0.1", 32) // only DNS goes through us
            .addDisallowedApplication(packageName)
            .setBlocking(true)
            .establish() ?: return START_NOT_STICKY
        tun = fd
        Thread { run(fd) }.start()
        return START_STICKY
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
        if (p[0].toInt() shr 4 != 4 || p[9].toInt() != 17) return // IPv4 UDP only
        val ip = (p[0].toInt() and 15) * 4
        val port = ((p[ip + 2].toInt() and 255) shl 8) or (p[ip + 3].toInt() and 255)
        if (port != 53) return
        val query = p.copyOfRange(ip + 8, p.size)
        val host = hostOf(query)
        val answer = if (blocked.any { host == it || host.endsWith(".$it") }) {
            notifyBlocked()
            query.copyOf().also { it[2] = 0x81.toByte(); it[3] = 0x83.toByte() } // "no such domain"
        } else forward(query)
        val reply = wrap(p, ip, answer)
        synchronized(out) { out.write(reply) }
    }

    private fun hostOf(q: ByteArray): String {
        var i = 12
        val parts = mutableListOf<String>()
        while (q[i].toInt() != 0) {
            val len = q[i].toInt() and 255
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

    private fun notifyBlocked() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("b", "Blocked", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        nm.notify(1, Notification.Builder(this, "b")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("Take a moment")
            .setContentText("Tap for something to read")
            .setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(true).build())
    }

    private fun close() { tun?.close(); tun = null }
    override fun onRevoke() { close(); stopSelf() }
    override fun onDestroy() { close(); super.onDestroy() }
}
