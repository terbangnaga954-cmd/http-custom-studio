package com.studio.httpcustom

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studio.httpcustom.core.TunnelState
import com.studio.httpcustom.core.TunnelStatus
import com.studio.httpcustom.tunnel.TunnelVpnService

val Bg = Color(0xFF06060B)
val CardBg = Color(0xFF10101A)
val BorderSubtle = Color(0xFF26263A)
val Violet = Color(0xFF8B5CF6)
val VioletDark = Color(0xFF6D28D9)
val Silver = Color(0xFFE5E7F5)
val Muted = Color(0xFF8E92A8)
val Emerald = Color(0xFF10B981)
val EmeraldGlow = Color(0x3310B981)

data class ServerItem(
    val flag: String,
    val country: String,
    val ip: String,
    val proto: String,
    val speed: String,
    val ping: String
)

val sampleServers = listOf(
    ServerItem("🇯🇵", "Japan", "219.100.37.223", "TCP", "478.2 Mbit", "42 ms"),
    ServerItem("🇯🇵", "Japan", "219.100.37.167", "TCP", "317.7 Mbit", "51 ms"),
    ServerItem("🇯🇵", "Japan", "219.100.37.198", "TCP", "219.9 Mbit", "64 ms"),
    ServerItem("🇯🇵", "Japan", "219.100.37.126", "TCP", "234.1 Mbit", "58 ms"),
    ServerItem("🇺🇸", "USA", "premiusa2.vpnjz.com", "UDP", "100 Mbit", "209 ms"),
    ServerItem("🇸🇬", "Singapore", "sg1.example.com", "TCP", "100 Mbit", "45 ms"),
    ServerItem("🇳🇱", "Netherlands", "nl1.example.com", "UDP", "50 Mbit", "180 ms"),
    ServerItem("🇮🇩", "Indonesia", "id1.example.com", "TCP", "100 Mbit", "25 ms")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}

@Composable
fun App() {
    val context = LocalContext.current
    val status by TunnelState.status.collectAsState()

    var tab by remember { mutableIntStateOf(0) }
    var config by remember {
        mutableStateOf("premiusa2.vpnjz.com:1-65535@komodo2-vpnjantit.com:kontil")
    }
    var selectedServer by remember { mutableStateOf(sampleServers.first()) }
    var refreshTick by remember { mutableIntStateOf(0) }
    val toggles = remember {
        mutableStateListOf(false, false, false, false, true, true, false, false)
    }

    val vpnLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            startTunnelService(context, config, toggles[5], toggles[4])
        } else {
            TunnelState.log("Izin VPN ditolak")
        }
    }

    fun toggleConnect() {
        val connected = status == TunnelStatus.CONNECTED
        val connecting = status == TunnelStatus.CONNECTING
        if (connected || connecting) {
            context.startService(
                Intent(context, TunnelVpnService::class.java)
                    .setAction(TunnelVpnService.ACTION_STOP)
            )
        } else {
            val prep = VpnService.prepare(context)
            if (prep != null) {
                vpnLauncher.launch(prep)
            } else {
                startTunnelService(context, config, toggles[5], toggles[4])
            }
        }
    }

    fun triggerRefresh() {
        refreshTick++
        TunnelState.log("Sync server list (#$refreshTick) • Active: ${selectedServer.ip}")
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Violet,
            secondary = Emerald,
            background = Bg,
            surface = CardBg,
            onBackground = Silver,
            onSurface = Silver
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF150D26), Bg, Bg)
                    )
                )
        ) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = { TopBar(onSync = ::triggerRefresh) }
            ) { pad ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(pad)
                        .padding(horizontal = 14.dp)
                ) {
                    SegmentedTabs(selected = tab, onSelect = { tab = it })
                    Spacer(Modifier.height(12.dp))

                    Box(modifier = Modifier.weight(1f)) {
                        when (tab) {
                            0 -> SshCombinedTab(
                                config = config,
                                onConfigChange = { config = it },
                                toggles = toggles,
                                selectedServer = selectedServer,
                                onSelectServer = { selectedServer = it }
                            )
                            1 -> VpnTab(
                                selectedServer = selectedServer,
                                onSelectServer = { selectedServer = it }
                            )
                            else -> LogTab()
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    BottomActionBar(
                        status = status,
                        dnsEnabled = toggles[4],
                        onConnectToggle = ::toggleConnect,
                        onRefresh = ::triggerRefresh
                    )
                }
            }
        }
    }
}

private fun startTunnelService(
    context: android.content.Context,
    config: String,
    udpEnabled: Boolean,
    dnsEnabled: Boolean
) {
    val intent = Intent(context, TunnelVpnService::class.java)
        .putExtra(TunnelVpnService.EXTRA_CONFIG, config)
        .putExtra(TunnelVpnService.EXTRA_UDP, udpEnabled)
    context.startForegroundService(intent)
    TunnelState.log("Start tunnel • DNS=${if (dnsEnabled) "8.8.8.8" else "Off"} • UDP=$udpEnabled")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBar(onSync: () -> Unit) {
    TopAppBar(
        title = {
            Text(
                "HTTP Custom",
                fontWeight = FontWeight.Bold,
                color = Color(0xFFA78BFA),
                fontSize = 20.sp
            )
        },
        navigationIcon = {
            IconButton(onClick = {}) {
                Icon(Icons.Default.Menu, contentDescription = "Menu", tint = Silver)
            }
        },
        actions = {
            IconButton(onClick = {}) {
                Icon(Icons.Default.Extension, contentDescription = "Plugins", tint = Silver)
            }
            IconButton(onClick = onSync) {
                Icon(Icons.Default.CloudDownload, contentDescription = "Sync", tint = Silver)
            }
            IconButton(onClick = {}) {
                Icon(Icons.Default.FilterList, contentDescription = "Filter", tint = Silver)
            }
            IconButton(onClick = {}) {
                Icon(Icons.Default.MoreVert, contentDescription = "More", tint = Silver)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
    )
}

@Composable
private fun SegmentedTabs(selected: Int, onSelect: (Int) -> Unit) {
    val labels = listOf("SSH", "VPN", "LOG")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0E0D18))
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        labels.forEachIndexed { idx, label ->
            val active = selected == idx
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (active) Brush.verticalGradient(
                            listOf(Color(0xFF24183E), Color(0xFF130E22))
                        ) else Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Transparent)
                        )
                    )
                    .clickable { onSelect(idx) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        label,
                        color = if (active) Color.White else Muted,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp
                    )
                    if (active) {
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(2.5.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(VioletDark, Violet, Color(0xFFC4B5FD))
                                    )
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SshCombinedTab(
    config: String,
    onConfigChange: (String) -> Unit,
    toggles: MutableList<Boolean>,
    selectedServer: ServerItem,
    onSelectServer: (ServerItem) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val names = listOf(
        "Use Payload", "SSL", "Enhanced", "SlowDns",
        "Enable DNS", "UDP Custom", "Psiphon", "V2ray"
    )
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        if (query.isBlank()) sampleServers
        else sampleServers.filter {
            it.country.contains(query, true) || it.ip.contains(query, true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
        item(key = "ssh_config") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xCC11101D))
                    .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                    .padding(12.dp)
            ) {
                Text(
                    "SSH CONFIG",
                    color = Muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF191827))
                        .border(1.dp, Violet.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ip:port@user:pass", color = Muted, fontSize = 10.sp)
                        BasicTextField(
                            value = config,
                            onValueChange = onConfigChange,
                            textStyle = LocalTextStyle.current.copy(
                                color = Silver,
                                fontSize = 13.sp,
                                lineHeight = 17.sp
                            ),
                            cursorBrush = Brush.verticalGradient(listOf(Violet, Color(0xFFC4B5FD))),
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                        )
                    }
                    IconButton(
                        onClick = { clipboard.setText(AnnotatedString(config)) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, "Copy", tint = Silver, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        items(names.indices.toList().chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { idx ->
                    val active = toggles[idx]
                    ProtocolPillTile(
                        title = names[idx],
                        active = active,
                        onClick = { toggles[idx] = !active },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        item(key = "active_servers") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xCC11101D))
                    .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "ACTIVE VPN SERVERS (${filtered.size} Available)",
                    color = Muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search", color = Muted, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = Muted, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF191827),
                        unfocusedContainerColor = Color(0xFF191827),
                        focusedBorderColor = Violet.copy(alpha = 0.7f),
                        unfocusedBorderColor = BorderSubtle,
                        focusedTextColor = Silver,
                        unfocusedTextColor = Silver
                    )
                )
                filtered.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { server ->
                            ServerCard(
                                server = server,
                                selected = selectedServer == server,
                                onClick = { onSelectServer(server) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtocolPillTile(
    title: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (active) Brush.horizontalGradient(listOf(Color(0xFF0E2922), Color(0xFF12362C)))
                else Brush.horizontalGradient(listOf(Color(0xFF151422), Color(0xFF1B1A2B)))
            )
            .border(
                1.dp,
                if (active) Emerald.copy(alpha = 0.85f) else BorderSubtle,
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (active) Emerald else Color.Transparent)
                    .border(1.2.dp, if (active) Emerald else Muted.copy(alpha = 0.6f), RoundedCornerShape(5.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (active) {
                    Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                title,
                color = Silver,
                fontSize = 12.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(18.dp)
                .clip(CircleShape)
                .background(if (active) Emerald.copy(alpha = 0.45f) else Color(0xFF2B2A3E))
                .padding(2.dp),
            contentAlignment = if (active) Alignment.CenterEnd else Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(if (active) Color(0xFFA7F3D0) else Color(0xFF9CA3AF))
            )
        }
    }
}

@Composable
private fun ServerCard(
    server: ServerItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF171625))
            .border(1.dp, if (selected) Violet else BorderSubtle, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(server.flag, fontSize = 20.sp)
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "${server.country} • ${server.ip}",
                color = Silver,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(server.proto, color = Muted, fontSize = 10.sp)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(EmeraldGlow)
                        .border(0.8.dp, Emerald.copy(alpha = 0.65f), CircleShape)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(server.speed, color = Color(0xFF34D399), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun BottomActionBar(
    status: TunnelStatus,
    dnsEnabled: Boolean,
    onConnectToggle: () -> Unit,
    onRefresh: () -> Unit
) {
    val connected = status == TunnelStatus.CONNECTED
    val connecting = status == TunnelStatus.CONNECTING
    val dnsLabel = if (dnsEnabled) "DNS Enabled" else "DNS Disabled"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(60.dp)
                .shadow(
                    elevation = 14.dp,
                    shape = RoundedCornerShape(16.dp),
                    ambientColor = if (connected) Emerald else Violet,
                    spotColor = if (connected) Emerald else Violet
                )
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.horizontalGradient(
                        if (connected) listOf(Color(0xFF047857), Emerald)
                        else listOf(VioletDark, Violet, Color(0xFF9F7AEA))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                .clickable(onClick = onConnectToggle),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!connected) {
                        Icon(Icons.Default.Bolt, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        when {
                            connected -> "DISCONNECT"
                            connecting -> "CONNECTING..."
                            else -> "CONNECT"
                        },
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        letterSpacing = 0.8.sp
                    )
                }
                Text(
                    if (connected) "Tunnel Active • $dnsLabel" else "Ready to Tunnel • $dnsLabel",
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 11.sp
                )
            }
        }

        Box(
            modifier = Modifier
                .size(60.dp)
                .shadow(14.dp, CircleShape, ambientColor = Emerald, spotColor = Emerald)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFF34D399), Color(0xFF059669))))
                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                .clickable(onClick = onRefresh),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Sync, "Refresh", tint = Color.White, modifier = Modifier.size(26.dp))
        }
    }
}

@Composable
fun VpnTab(selectedServer: ServerItem, onSelectServer: (ServerItem) -> Unit) {
    var query by remember { mutableStateOf("") }
    val filtered = sampleServers.filter {
        it.country.contains(query, true) || it.ip.contains(query, true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Cari negara / server...", color = Muted) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = Violet) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Violet,
                    unfocusedBorderColor = BorderSubtle,
                    focusedTextColor = Silver,
                    unfocusedTextColor = Silver
                )
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, label = { Text("${filtered.size} server") })
                AssistChip(onClick = {}, label = { Text("Terpilih: ${selectedServer.country}") })
            }
        }

        items(filtered.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { server ->
                    ServerCard(
                        server = server,
                        selected = selectedServer == server,
                        onClick = { onSelectServer(server) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun LogTab() {
    val logs by TunnelState.logs.collectAsState()
    val clipboard = LocalClipboardManager.current
    var filter by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("Filter log...", color = Muted) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Violet,
                    unfocusedBorderColor = BorderSubtle,
                    focusedTextColor = Silver,
                    unfocusedTextColor = Silver
                )
            )
            IconButton(onClick = { clipboard.setText(AnnotatedString(logs.joinToString("\n"))) }) {
                Icon(Icons.Default.ContentCopy, null, tint = Violet)
            }
            IconButton(onClick = { TunnelState.clearLogs() }) {
                Icon(Icons.Default.Delete, null, tint = Color(0xFFEF4444))
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp))
                .background(CardBg)
                .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(logs.filter { it.contains(filter, true) }) { line ->
                Text(
                    line,
                    color = Color(0xFF4ADE80),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            }
        }
    }
}
