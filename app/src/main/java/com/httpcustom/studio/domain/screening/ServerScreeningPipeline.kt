package com.httpcustom.studio.domain.screening

import com.httpcustom.studio.domain.model.ServerStatus
import com.httpcustom.studio.domain.model.VpnServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

class ServerScreeningPipeline(
    private val maxConcurrency: Int = 16,
    private val timeoutMs: Int = 2500
) {
    suspend fun screenServers(
        rawServers: List<VpnServer>,
        maxPingMs: Long = 400L,
        protocolFilter: String? = null
    ): List<VpnServer> = withContext(Dispatchers.IO) {
        val deduplicated = rawServers
            .filter { it.ip.isNotBlank() && it.port in 1..65535 }
            .distinctBy { "${it.ip}:${it.port}:${it.protocol}" }
            .filter { protocolFilter == null || it.protocol.equals(protocolFilter, ignoreCase = true) }

        val semaphore = Semaphore(maxConcurrency)

        val screened = deduplicated.map { server ->
            async {
                semaphore.withPermit {
                    val latency = measureTcpHandshake(server.ip, server.port)
                    when {
                        latency < 0 -> server.copy(pingMs = -1, status = ServerStatus.UNREACHABLE)
                        latency > maxPingMs -> server.copy(pingMs = latency, status = ServerStatus.TIMEOUT)
                        else -> server.copy(pingMs = latency, status = ServerStatus.VERIFIED)
                    }
                }
            }
        }.awaitAll()

        screened.sortedWith(
            compareBy<VpnServer> { it.status.ordinal }
                .thenByDescending { it.speedMbps }
                .thenBy { if (it.pingMs < 0) Long.MAX_VALUE else it.pingMs }
        )
    }

    private fun measureTcpHandshake(host: String, port: Int): Long {
        val start = System.currentTimeMillis()
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                System.currentTimeMillis() - start
            }
        } catch (_: Exception) {
            -1L
        }
    }
}
