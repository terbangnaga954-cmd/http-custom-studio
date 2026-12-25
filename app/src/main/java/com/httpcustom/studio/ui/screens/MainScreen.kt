package com.httpcustom.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.httpcustom.studio.domain.model.*
import com.httpcustom.studio.ui.MainViewModel
import com.httpcustom.studio.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    onConnectClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    onSyncClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val servers by viewModel.servers.collectAsState()
    val logs by viewModel.logs.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("SSH", "VPN", "LOG")

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BgObsidian),
                navigationIcon = {
                    IconButton(onClick = {}) {
                        Icon(Icons.Default.Menu, contentDescription = "Menu", tint = SilverText)
                    }
                },
                title = {
                    Text(
                        "HTTP Custom",
                        color = VioletPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                },
                actions = {
                    IconButton(onClick = {}) { Icon(Icons.Default.Extension, "Plugins", tint = SilverText) }
                    IconButton(onClick = onSyncClick) { Icon(Icons.Default.CloudDownload, "Sync", tint = SilverText) }
                    IconButton(onClick = {}) { Icon(Icons.Default.MoreVert, "More", tint = SilverText) }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onSyncClick,
                containerColor = ActiveEmerald,
                shape = CircleShape
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh Servers", tint = Color.White)
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = CardGlass,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                title,
                                color = if (selectedTab == index) SilverText else MutedText,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Box(modifier = Modifier.weight(1f)) {
                when (selectedTab) {
                    0 -> SshTab(uiState, viewModel)
                    1 -> VpnTab(servers, uiState.selectedServer, isSyncing) { viewModel.selectServer(it) }
                    2 -> LogTab(logs) { viewModel.clearLogs() }
                }
            }

            Spacer(Modifier.height(12.dp))

            val isConnected = uiState.status == ConnectionStatus.CONNECTED
            val dnsText = if (uiState.activeModes.contains(ProtocolMode.ENABLE_DNS)) "DNS Enabled" else "DNS Disabled"
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(
                            if (isConnected) listOf(Color(0xFF059669), ActiveEmerald)
                            else listOf(VioletDeep, VioletPrimary)
                        )
                    )
                    .clickable {
                        if (isConnected) onDisconnectClick() else onConnectClick()
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (isConnected) "DISCONNECT" else "⚡ CONNECT",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        if (isConnected) "Tunnel Active • $dnsText" else "Ready to Tunnel • $dnsText",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun SshTab(uiState: TunnelUiState, viewModel: MainViewModel) {
    val clipboard = LocalClipboardManager.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(CardGlass)
                .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            Text("SSH CONFIG", color = MutedText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = uiState.sshInput,
                onValueChange = { viewModel.updateSshInput(it) },
                placeholder = { Text("ip:port@user:pass", color = MutedText, fontSize = 13.sp) },
                isError = uiState.sshInput.isNotBlank() && !uiState.isSshValid,
                trailingIcon = {
                    IconButton(onClick = { clipboard.setText(AnnotatedString(uiState.sshInput)) }) {
                        Icon(Icons.Default.ContentCopy, "Copy", tint = SilverText)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VioletPrimary,
                    unfocusedBorderColor = BorderSubtle,
                    focusedTextColor = SilverText,
                    unfocusedTextColor = SilverText
                )
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(ProtocolMode.entries) { mode ->
                val isActive = uiState.activeModes.contains(mode)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isActive) ActiveEmeraldGlow else CardGlass)
                        .border(1.dp, if (isActive) ActiveEmerald else BorderSubtle, RoundedCornerShape(12.dp))
                        .clickable { viewModel.toggleMode(mode) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (isActive) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                            contentDescription = null,
                            tint = if (isActive) ActiveEmerald else MutedText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(mode.label, color = SilverText, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun VpnTab(
    servers: List<VpnServer>,
    selectedServer: VpnServer?,
    isSyncing: Boolean,
    onSelect: (VpnServer) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = servers.filter {
        it.countryName.contains(query, ignoreCase = true) || it.ip.contains(query)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "ACTIVE VPN SERVERS (${filtered.size} Available)",
            color = MutedText,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search country or IP...", color = MutedText) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = MutedText) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        if (isSyncing) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = VioletPrimary)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.id }) { server ->
                val isSelected = selectedServer?.id == server.id
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(CardGlass)
                        .border(
                            1.dp,
                            if (isSelected) VioletPrimary else BorderSubtle,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelect(server) }
                        .padding(10.dp)
                ) {
                    Text("${server.flagEmoji} ${server.countryName}", color = SilverText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(server.ip, color = MutedText, fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(server.protocol, color = MutedText, fontSize = 11.sp)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ActiveEmeraldGlow)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("${server.speedMbps} Mbit", color = ActiveEmerald, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LogTab(logs: List<LogEntry>, onClear: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("REAL-TIME CONSOLE", color = MutedText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = onClear) {
                Text("Clear", color = VioletPrimary)
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
                .background(CardGlass)
                .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            logs.forEach { entry ->
                val color = when (entry.level) {
                    LogLevel.SUCCESS -> ActiveEmerald
                    LogLevel.WARN -> Color(0xFFF59E0B)
                    LogLevel.ERROR -> Color(0xFFEF4444)
                    LogLevel.INFO -> SilverText
                }
                Text(
                    "[${entry.timestamp}] ${entry.message}",
                    color = color,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }
        }
    }
}
