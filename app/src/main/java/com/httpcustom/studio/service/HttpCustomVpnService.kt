package com.httpcustom.studio.service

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
import com.httpcustom.studio.MainActivity
import com.httpcustom.studio.domain.model.ConnectionStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HttpCustomVpnService : VpnService() {

    companion object {
        const val ACTION_CONNECT = "com.httpcustom.studio.CONNECT"
        const val ACTION_DISCONNECT = "com.httpcustom.studio.DISCONNECT"
        private const val CHANNEL_ID = "http_custom_vpn_channel"
        private const val NOTIFICATION_ID = 1001

        private val _statusFlow = MutableStateFlow(ConnectionStatus.DISCONNECTED)
        val statusFlow: StateFlow<ConnectionStatus> = _statusFlow.asStateFlow()
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var vpnInterface: ParcelFileDescriptor? = null
    private val tunnelEngine: TunnelEngine = StubTunnelEngine()
    private var connectivityManager: ConnectivityManager? = null

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (_statusFlow.value == ConnectionStatus.RECONNECTING) {
                startVpnSession(killSwitch = false)
            }
        }

        override fun onLost(network: Network) {
            if (_statusFlow.value == ConnectionStatus.CONNECTED) {
                _statusFlow.value = ConnectionStatus.RECONNECTING
                updateNotification("Reconnecting...", "Network switched, restoring tunnel")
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
        when (intent?.action) {
            ACTION_DISCONNECT -> stopVpnSession()
            ACTION_CONNECT -> {
                val killSwitch = intent.getBooleanExtra("kill_switch", false)
                startForeground(NOTIFICATION_ID, buildNotification("Connecting...", "Initializing tunnel"))
                startVpnSession(killSwitch)
            }
        }
        return START_STICKY
    }

    private fun startVpnSession(killSwitch: Boolean) {
        _statusFlow.value = ConnectionStatus.CONNECTING
        serviceScope.launch {
            try {
                val builder = Builder()
                    .setSession("HTTP Custom Studio")
                    .addAddress("10.0.0.2", 32)
                    .addRoute("0.0.0.0", 0)
                    .addDnsServer("1.1.1.1")
                    .addDnsServer("8.8.8.8")
                    .setMtu(1500)

                if (killSwitch) {
                    builder.setBlocking(true)
                }

                vpnInterface?.close()
                vpnInterface = builder.establish()

                val fd = vpnInterface?.fd ?: throw IllegalStateException("TUN interface null")
                val ok = tunnelEngine.startTunnel(fd, null, null, emptySet())
                if (ok) {
                    _statusFlow.value = ConnectionStatus.CONNECTED
                    updateNotification("Connected", "Tunnel Active • DNS Enabled")
                } else {
                    stopVpnSession()
                }
            } catch (_: Exception) {
                stopVpnSession()
            }
        }
    }

    private fun stopVpnSession() {
        tunnelEngine.stopTunnel()
        vpnInterface?.close()
        vpnInterface = null
        _statusFlow.value = ConnectionStatus.DISCONNECTED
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
            Intent(this, HttpCustomVpnService::class.java).apply { action = ACTION_DISCONNECT },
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
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(title, text))
    }

    override fun onDestroy() {
        connectivityManager?.unregisterNetworkCallback(networkCallback)
        serviceScope.cancel()
        super.onDestroy()
    }
}
