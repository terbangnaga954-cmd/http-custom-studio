package com.httpcustom.studio.service

import com.httpcustom.studio.domain.model.ProtocolMode
import com.httpcustom.studio.domain.model.SshConfig
import com.httpcustom.studio.domain.model.VpnServer

interface TunnelEngine {
    suspend fun startTunnel(
        tunFd: Int,
        sshConfig: SshConfig?,
        server: VpnServer?,
        modes: Set<ProtocolMode>
    ): Boolean

    fun stopTunnel()
}

class StubTunnelEngine : TunnelEngine {
    override suspend fun startTunnel(
        tunFd: Int,
        sshConfig: SshConfig?,
        server: VpnServer?,
        modes: Set<ProtocolMode>
    ): Boolean {
        return true
    }

    override fun stopTunnel() {
        // Bersihkan resource native/socket saat disconnect
    }
}
