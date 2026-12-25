package com.studio.httpcustom.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class TunnelStatus { DISCONNECTED, CONNECTING, CONNECTED, ERROR }

data class SshConfig(
    val host: String,
    val port: Int,
    val portRange: String?,
    val user: String,
    val pass: String
)

object ConfigParser {
    // Format: host:port@user:pass  atau UDP: host:1-65535@user:pass
    fun parse(raw: String): Result<SshConfig> {
        val s = raw.trim()
        val at = s.lastIndexOf('@')
        if (at < 0) return Result.failure(Exception("Format salah, harus host:port@user:pass"))
        val left = s.substring(0, at)
        val right = s.substring(at + 1)
        val lc = left.lastIndexOf(':')
        val rc = right.indexOf(':')
        if (lc < 0 || rc < 0) return Result.failure(Exception("Format salah, harus host:port@user:pass"))
        val host = left.substring(0, lc).trim()
        val portStr = left.substring(lc + 1).trim()
        val user = right.substring(0, rc).trim()
        val pass = right.substring(rc + 1).trim()
        if (host.isEmpty() || user.isEmpty()) return Result.failure(Exception("Host/user kosong"))
        return if (portStr.contains("-")) {
            Result.success(SshConfig(host, 0, portStr, user, pass))
        } else {
            val port = portStr.toIntOrNull()
                ?: return Result.failure(Exception("Port bukan angka: $portStr"))
            if (port !in 1..65535) return Result.failure(Exception("Port di luar 1-65535"))
            Result.success(SshConfig(host, port, null, user, pass))
        }
    }
}

object TunnelState {
    private val _status = MutableStateFlow(TunnelStatus.DISCONNECTED)
    val status: StateFlow<TunnelStatus> = _status

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs

    fun setStatus(s: TunnelStatus) { _status.value = s }

    fun log(msg: String) {
        val time = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
            .format(java.util.Date())
        _logs.value = (_logs.value + "[$time] $msg").takeLast(500)
    }

    fun clearLogs() { _logs.value = emptyList() }
}