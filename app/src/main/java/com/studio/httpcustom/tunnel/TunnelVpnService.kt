package com.studio.httpcustom.tunnel

import android.net.VpnService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TunnelVpnService : VpnService() {
    companion object {
        const val ACTION_START = "com.studio.httpcustom.action.START"
        const val ACTION_STOP = "com.studio.httpcustom.action.STOP"
        const val EXTRA_CONFIG = "extra_config"
        const val EXTRA_DNS = "extra_dns"

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()

        fun stop(context: android.content.Context) {
            _running.value = false
        }
    }
}
