package com.httpcustom.studio.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.httpcustom.studio.data.remote.ServerApiClient
import com.httpcustom.studio.domain.model.*
import com.httpcustom.studio.domain.screening.ServerScreeningPipeline
import com.httpcustom.studio.service.HttpCustomVpnService
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class MainViewModel(
    private val apiClient: ServerApiClient = ServerApiClient(),
    private val screeningPipeline: ServerScreeningPipeline = ServerScreeningPipeline()
) : ViewModel() {

    private val _uiState = MutableStateFlow(TunnelUiState())
    val uiState: StateFlow<TunnelUiState> = _uiState.asStateFlow()

    private val _servers = MutableStateFlow<List<VpnServer>>(emptyList())
    val servers: StateFlow<List<VpnServer>> = _servers.asStateFlow()

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    init {
        viewModelScope.launch {
            HttpCustomVpnService.statusFlow.collect { serviceStatus ->
                _uiState.update { it.copy(status = serviceStatus) }
                addLog(LogLevel.INFO, "VPN Status: $serviceStatus")
            }
        }
        loadSampleServers()
    }

    fun updateSshInput(raw: String) {
        val valid = SshConfig.parse(raw) != null
        _uiState.update { it.copy(sshInput = raw, isSshValid = valid) }
    }

    fun toggleMode(mode: ProtocolMode) {
        _uiState.update { state ->
            val updated = state.activeModes.toMutableSet()
            if (!updated.add(mode)) updated.remove(mode)
            state.copy(activeModes = updated)
        }
        addLog(LogLevel.INFO, "Toggled mode: ${mode.label}")
    }

    fun selectServer(server: VpnServer) {
        _uiState.update { it.copy(selectedServer = server) }
        addLog(LogLevel.INFO, "Selected server: ${server.countryName} (${server.ip})")
    }

    fun syncAndScreenServers(sourceUrl: String) {
        viewModelScope.launch {
            _isSyncing.value = true
            addLog(LogLevel.INFO, "Fetching servers from source...")
            try {
                val raw = apiClient.fetchFromUrl(sourceUrl)
                addLog(LogLevel.INFO, "Screening ${raw.size} servers (dedup + TCP handshake)...")
                val verified = screeningPipeline.screenServers(raw)
                _servers.value = verified
                addLog(LogLevel.SUCCESS, "Screening selesai: ${verified.count { it.status == ServerStatus.VERIFIED }} Verified")
            } catch (e: Exception) {
                addLog(LogLevel.ERROR, "Sync gagal: ${e.message}")
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun addLog(level: LogLevel, message: String) {
        val entry = LogEntry(timeFmt.format(Date()), level, message)
        _logs.update { (it + entry).takeLast(300) }
    }

    private fun loadSampleServers() {
        _servers.value = listOf(
            VpnServer("1", "Japan", "JP", "219.100.37.223", 443, "TCP", 478.2, 42, ServerStatus.VERIFIED),
            VpnServer("2", "Japan", "JP", "219.100.37.167", 443, "TCP", 317.7, 51, ServerStatus.VERIFIED),
            VpnServer("3", "Japan", "JP", "219.100.37.198", 443, "TCP", 219.9, 64, ServerStatus.VERIFIED),
            VpnServer("4", "Japan", "JP", "219.100.37.126", 443, "TCP", 234.1, 58, ServerStatus.VERIFIED)
        )
    }
}
