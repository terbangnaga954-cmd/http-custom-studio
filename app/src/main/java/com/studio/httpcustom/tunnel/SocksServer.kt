package com.studio.httpcustom.tunnel

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.studio.httpcustom.MainActivity
import com.studio.httpcustom.core.ConfigParser
import com.studio.httpcustom.core.TunnelState
import com.studio.httpcustom.core.TunnelStatus
import java.util.Properties
import kotlin.concurrent.thread

class TunnelVpnService : VpnService() {

    private var session: Session? = null
    private var tun: ParcelFileDescriptor? = null
    @Volatile private var running = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTunnel()
            return START_NOT_STICKY
        }
        val configRaw = intent?.getStringExtra(EXTRA_CONFIG) ?: ""
        val udpMode = intent?.getBooleanExtra(EXTRA_UDP, false) ?: false
        startForeground(NOTIF_ID, buildNotification("Menghubungkan..."))
        thread { connect(configRaw, udpMode) }
        return START_STICKY
    }

    private fun connect(configRaw: String, udpMode: Boolean) {
        TunnelState.setStatus(TunnelStatus.CONNECTING)
        val cfg = ConfigParser.parse(configRaw).getOrElse {
            TunnelState.log("ERROR: ${it.message}")
            TunnelState.setStatus(TunnelStatus.ERROR)
            stopSelf(); return
        }
        if (cfg.portRange != null && !udpMode) {
            TunnelState.log("ERROR: Ini config UDP (${cfg.portRange}), nyalakan toggle UDP Custom")
            TunnelState.setStatus(TunnelStatus.ERROR)
            stopSelf(); return
        }
        if (cfg.portRange == null && udpMode) {
            TunnelState.log("ERROR: Mode UDP butuh port rentang, misal 1-65535")
            TunnelState.setStatus(TunnelStatus.ERROR)
            stopSelf(); return
        }
        try {
            val port = if (udpMode) 22 else cfg.port
            TunnelState.log("Menghubungkan SSH ${cfg.host}:$port ...")
            val jsch = JSch()
            val s = jsch.getSession(cfg.user, cfg.host, port)
            s.setPassword(cfg.pass)
            val props = Properties()
            props["StrictHostKeyChecking"] = "no"
            props["PreferredAuthentications"] = "password"
            s.setConfig(props)
            s.setServerAliveInterval(10000)
            s.connect(15000)
            session = s
            TunnelState.log("SSH terhubung sebagai ${cfg.user}")

            tun = Builder()
                .setSession("HTTP Custom Studio")
                .setMtu(1500)
                .addAddress("198.18.0.1", 30)
                .addRoute("0.0.0.0", 0)
                .addDnsServer("8.8.8.8")
                .addDnsServer("1.1.1.1")
                .establish()
            if (tun == null) throw Exception("Gagal membuat TUN, izin VPN ditolak")

            running = true
            TunnelState.setStatus(TunnelStatus.CONNECTED)
            TunnelState.log("VPN CONNECTED")
            updateNotification("Terhubung ke ${cfg.host}")

            var tick = 0
            while (running && s.isConnected) {
                Thread.sleep(1000)
                tick++
                if (tick % 10 == 0) {
                    s.sendKeepAliveMsg()
                    TunnelState.log("Masih konek $tick detik")
                }
            }
            if (running) TunnelState.log("SSH putus dari server")
        } catch (e: Exception) {
            TunnelState.log("ERROR: ${e.message}")
            TunnelState.setStatus(TunnelStatus.ERROR)
        } finally {
            if (running) stopTunnel()
        }
    }

    private fun stopTunnel() {
        running = false
        try { session?.disconnect() } catch (_: Exception) {}
        try { tun?.close() } catch (_: Exception) {}
        session = null; tun = null
        TunnelState.setStatus(TunnelStatus.DISCONNECTED)
        TunnelState.log("DISCONNECTED")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() { stopTunnel(); super.onRevoke() }
    override fun onDestroy() { stopTunnel(); super.onDestroy() }

    private fun buildNotification(text: String): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "VPN Tunnel", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, TunnelVpnService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL)
            .setContentTitle("HTTP Custom Studio")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Disconnect", stopIntent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIF_ID, buildNotification(text))
    }

    companion object {
        const val ACTION_STOP = "com.studio.httpcustom.STOP"
        const val EXTRA_CONFIG = "config"
        const val EXTRA_UDP = "udp"
        private const val CHANNEL = "vpn_tunnel"
        private const val NOTIF_ID = 1001
    }
}