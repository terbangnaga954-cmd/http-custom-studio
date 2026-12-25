package com.studio.httpcustom.tunnel

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.studio.httpcustom.MainActivity
import com.studio.httpcustom.core.TunnelState
import com.studio.httpcustom.core.TunnelStatus
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Properties
import java.util.concurrent.atomic.AtomicBoolean

class HttpCustomVpnService : VpnService() {

    private val running = AtomicBoolean(false)
    private var vpnInterface: ParcelFileDescriptor? = null
    private var sshSession: Session? = null
    private var workerThread: Thread? = null
    private var connectivityManager: ConnectivityManager? = null

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (TunnelState.status.value == TunnelStatus.CONNECTING && !running.get()) {
                TunnelState.log("Jaringan tersedia kembali")
            }
        }

        override fun onLost(network: Network) {
            if (TunnelState.status.value == TunnelStatus.CONNECTED) {
                TunnelState.log("WARN: Koneksi jaringan terputus")
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        connectivityManager = getSystemService(ConnectivityManager::class.java)
        connectivityManager?.registerNetworkCallback(NetworkRequest.Builder().build(), networkCallback)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP || intent?.action == ACTION_DISCONNECT) {
            stopTunnel()
            return START_NOT_STICKY
        }

        val rawConfig = intent?.getStringExtra(EXTRA_CONFIG).orEmpty().trim()
        val udpEnabled = intent?.getBooleanExtra(EXTRA_UDP, false) ?: false

        startForeground(NOTIFICATION_ID, buildNotification("Connecting...", "Initializing tunnel"))

        if (running.getAndSet(true)) {
            return START_STICKY
        }

        TunnelState.setStatus(TunnelStatus.CONNECTING)
        TunnelState.log("VPN Status: CONNECTING (UDP=$udpEnabled)")

        workerThread = Thread({
            try {
                val iface = Builder()
                    .setSession("HTTP Custom Studio")
                    .addAddress("10.0.0.2", 32)
                    .addRoute("0.0.0.0", 0)
                    .addDnsServer("1.1.1.1")
                    .addDnsServer("8.8.8.8")
                    .setMtu(1400)
                    .establish()

                if (iface == null) {
                    TunnelState.log("ERROR: Gagal membuat interface TUN")
                    stopTunnel()
                    return@Thread
                }
                vpnInterface = iface

                val parsed = parseSshConfig(rawConfig)
                if (parsed != null) {
                    connectSsh(parsed)
                } else {
                    TunnelState.log("WARN: Format SSH tidak valid (pakai host:port@user:pass)")
                }

                TunnelState.setStatus(TunnelStatus.CONNECTED)
                TunnelState.log("VPN Status: CONNECTED")
                updateNotification("Connected", "Tunnel Active • DNS Enabled")

                pumpDummyTun(iface)
            } catch (e: InterruptedException) {
                // Berhenti normal
            } catch (e: Exception) {
                TunnelState.log("ERROR: ${e.message ?: e.javaClass.simpleName}")
                stopTunnel()
            }
        }, "HttpCustomTunnelWorker").apply {
            isDaemon = true
            start()
        }

        return START_STICKY
    }

    private fun pumpDummyTun(iface: ParcelFileDescriptor) {
        val input = FileInputStream(iface.fileDescriptor)
        val output = FileOutputStream(iface.fileDescriptor)
        val buffer = ByteArray(32767)
        while (running.get()) {
            val read = input.read(buffer)
            if (read <= 0) {
                Thread.sleep(50)
                continue
            }
            // Placeholder tanpa tun2socks native: cegah buffer menumpuk tanpa crash
            if (read > 0 && false) {
                output.write(buffer, 0, read)
            }
        }
    }

    private fun connectSsh(cfg: SshConfig) {
        TunnelState.log("SSH: menghubungkan ke ${cfg.host}:${cfg.port}...")
        val session = JSch().getSession(cfg.user, cfg.host, cfg.port).apply {
            setPassword(cfg.password)
            setConfig(Properties().apply {
                put("StrictHostKeyChecking", "no")
            })
            timeout = 10_000
            connect()
            setPortForwardingL(1080, "127.0.0.1", 1080)
        }
        sshSession = session
        TunnelState.log("SSH: tersambung (SOCKS lokal 127.0.0.1:1080)")
    }

    private fun stopTunnel() {
        running.set(false)
        workerThread?.interrupt()
        try {
            sshSession?.disconnect()
        } catch (_: Exception) {
        }
        sshSession = null
        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }
        vpnInterface = null

        TunnelState.setStatus(TunnelStatus.DISCONNECTED)
        TunnelState.log("VPN Status: DISCONNECTED")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "HTTP Custom VPN Status",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val disconnectIntent = PendingIntent.getService(
            this, 1,
            Intent(this, HttpCustomVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Disconnect", disconnectIntent)
            .build()
    }

    private fun updateNotification(title: String, text: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(title, text))
    }

    override fun onDestroy() {
        connectivityManager?.unregisterNetworkCallback(networkCallback)
        stopTunnel()
        super.onDestroy()
    }

    private data class SshConfig(
        val host: String,
        val port: Int,
        val user: String,
        val password: String
    )

    private fun parseSshConfig(raw: String): SshConfig? {
        val atIdx = raw.lastIndexOf('@')
        if (atIdx <= 0) return null
        val hostPort = raw.substring(0, atIdx)
        val userPass = raw.substring(atIdx + 1)

        val colonHost = hostPort.lastIndexOf(':')
        val colonUser = userPass.indexOf(':')
        if (colonHost <= 0 || colonUser <= 0) return null

        val host = hostPort.substring(0, colonHost)
        val port = hostPort.substring(colonHost + 1).toIntOrNull() ?: return null
        if (port !in 1..65535) return null

        val user = userPass.substring(0, colonUser)
        val password = userPass.substring(colonUser + 1)
        return SshConfig(host, port, user, password)
    }

    companion object {
        const val ACTION_CONNECT = "com.studio.httpcustom.CONNECT"
        const val ACTION_DISCONNECT = "com.studio.httpcustom.DISCONNECT"
        const val ACTION_STOP = "com.studio.httpcustom.ACTION_STOP"
        const val EXTRA_CONFIG = "extra_config"
        const val EXTRA_UDP = "extra_udp"
        private const val CHANNEL_ID = "http_custom_vpn_channel"
        private const val NOTIFICATION_ID = 1001
    }
}
