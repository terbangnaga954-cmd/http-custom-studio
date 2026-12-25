package com.studio.httpcustom.tunnel

import com.studio.httpcustom.core.TunnelState

interface TunnelEngine {
    suspend fun startTunnel(
        tunFd: Int,
        configText: String,
        udpEnabled: Boolean,
        dnsEnabled: Boolean
    ): Boolean

    fun stopTunnel()
}

class SshTunnelEngine : TunnelEngine {
    override suspend fun startTunnel(
        tunFd: Int,
        configText: String,
        udpEnabled: Boolean,
        dnsEnabled: Boolean
    ): Boolean {
        if (tunFd < 0) {
            TunnelState.log("ERROR: TUN fd tidak valid ($tunFd)")
            return false
        }
        TunnelState.log(
            "Engine siap (fd=$tunFd, udp=$udpEnabled, dns=$dnsEnabled, cfg=${configText.isNotBlank()})"
        )
        return true
    }

    override fun stopTunnel() {
        TunnelState.log("Engine dihentikan")
    }
}
