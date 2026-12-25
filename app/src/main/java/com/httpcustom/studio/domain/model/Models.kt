package com.httpcustom.studio.domain.model

enum class ProtocolMode(val label: String) {
    USE_PAYLOAD("Use Payload"),
    SSL("SSL"),
    ENHANCED("Enhanced"),
    SLOW_DNS("SlowDns"),
    ENABLE_DNS("Enable DNS"),
    UDP_CUSTOM("UDP Custom"),
    PSIPHON("Psiphon"),
    V2RAY("V2ray")
}

enum class ServerStatus {
    VERIFIED, TIMEOUT, UNREACHABLE, SCREENING
}

data class VpnServer(
    val id: String,
    val countryName: String,
    val countryCode: String,
    val ip: String,
    val port: Int,
    val protocol: String,
    val speedMbps: Double,
    val pingMs: Long,
    val status: ServerStatus = ServerStatus.SCREENING
) {
    val flagEmoji: String
        get() = countryCode.uppercase().map { char ->
            Character.toChars(0x1F1E6 - 'A'.code + char.code).concatToString()
        }.joinToString("")
}

data class SshConfig(
    val raw: String = "",
    val host: String = "",
    val portRange: String = "",
    val username: String = "",
    val password: String = ""
) {
    companion object {
        private val REGEX = Regex("^([a-zA-Z0-9.-]+):([0-9-]+)@([^:]+):(.+)$")
        fun parse(input: String): SshConfig? {
            val match = REGEX.matchEntire(input.trim()) ?: return null
            val (host, port, user, pass) = match.destructured
            return SshConfig(input.trim(), host, port, user, pass)
        }
    }
}

enum class ConnectionStatus {
    DISCONNECTED, CONNECTING, CONNECTED, RECONNECTING
}

data class TunnelUiState(
    val status: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val activeModes: Set<ProtocolMode> = setOf(ProtocolMode.ENABLE_DNS, ProtocolMode.UDP_CUSTOM),
    val sshInput: String = "",
    val isSshValid: Boolean = false,
    val selectedServer: VpnServer? = null,
    val killSwitchEnabled: Boolean = false,
    val bytesIn: Long = 0L,
    val bytesOut: Long = 0L
)

enum class LogLevel { INFO, SUCCESS, WARN, ERROR }

data class LogEntry(
    val timestamp: String,
    val level: LogLevel,
    val message: String
)
