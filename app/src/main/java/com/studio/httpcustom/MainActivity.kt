package com.studio.httpcustom

import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studio.httpcustom.core.TunnelState
import com.studio.httpcustom.core.TunnelStatus
import com.studio.httpcustom.tunnel.TunnelVpnService

val Bg = Color(0xFF06060B)
val Violet = Color(0xFF8B5CF6)
val VioletDark = Color(0xFF6D28D9)
val Silver = Color(0xFFE5E7F5)
val CardBg = Color(0xFF12121E)

data class ServerItem(val flag: String, val country: String, val ip: String,
    val proto: String, val speed: String, val ping: String)

val sampleServers = listOf(
    ServerItem("🇺🇸","USA","premiusa2.vpnjz.com","UDP","100 Mbit","209 ms"),
    ServerItem("🇸🇬","Singapore","sg1.example.com","TCP","100 Mbit","45 ms"),
    ServerItem("🇳🇱","Netherlands","nl1.example.com","UDP","50 Mbit","180 ms"),
    ServerItem("🇯🇵","Japan","jp1.example.com","TCP","100 Mbit","95 ms"),
    ServerItem("🇩🇪","Germany","de1.example.com","UDP","50 Mbit","170 ms"),
    ServerItem("🇮🇩","Indonesia","id1.example.com","TCP","100 Mbit","25 ms")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}

@Composable
fun App() {
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Violet, background = Bg, surface = CardBg, onBackground = Silver
    )) {
        var tab by remember { mutableIntStateOf(0) }
        Scaffold(
            containerColor = Bg,
            topBar = { TopBar() },
            bottomBar = {
                NavigationBar(containerColor = CardBg) {
                    NavigationBarItem(tab == 0, { tab = 0 },
                        icon = { Icon(Icons.Default.Lock, null) }, label = { Text("SSH") })
                    NavigationBarItem(tab == 1, { tab = 1 },
                        icon = { Icon(Icons.Default.Public, null) }, label = { Text("VPN") })
                    NavigationBarItem(tab == 2, { tab = 2 },
                        icon = { Icon(Icons.Default.Terminal, null) }, label = { Text("LOG") })
                }
            }
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize().background(Bg)) {
                when (tab) {
                    0 -> SshTab()
                    1 -> VpnTab()
                    else -> LogTab()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBar() {
    TopAppBar(
        title = { Text("HTTP Custom", fontWeight = FontWeight.Bold, color = Silver) },
        navigationIcon = { IconButton({}) { Icon(Icons.Default.Menu, null, tint = Silver) } },
        actions = {
            IconButton({}) { Icon(Icons.Default.Extension, null, tint = Violet) }
            IconButton({}) { Icon(Icons.Default.CloudDownload, null, tint = Silver) }
            IconButton({}) { Icon(Icons.Default.MoreVert, null, tint = Silver) }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg)
    )
}

@Composable
fun GlassCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(CardBg)
            .border(1.dp, Violet.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        content = content
    )
}

@Composable
fun SshTab() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val status by TunnelState.status.collectAsState()
    var config by remember { mutableStateOf("premiusa2.vpnjz.com:1-65535@komodo2-vpnjantit.com:kontil") }
    val toggles = remember {
        mutableStateListOf(false, false, false, false, true, true, false, false)
    }
    val names = listOf("Use Payload","SSL","Enhanced","SlowDns",
        "Enable DNS","UDP Custom","Psiphon","V2ray")

    val vpnLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val i = Intent(context, TunnelVpnService::class.java)
                .putExtra(TunnelVpnService.EXTRA_CONFIG, config)
                .putExtra(TunnelVpnService.EXTRA_UDP, toggles[5])
            context.startForegroundService(i)
        } else TunnelState.log("Izin VPN ditolak")
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard {
                Text("SSH / UDP Account", color = Violet, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = config, onValueChange = { config = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("ip:port@user:pass") },
                    trailingIcon = {
                        IconButton({ clipboard.setText(AnnotatedString(config)) }) {
                            Icon(Icons.Default.ContentCopy, null, tint = Violet)
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Violet, unfocusedBorderColor = Color.Gray,
                        focusedTextColor = Silver, unfocusedTextColor = Silver
                    )
                )
            }
        }
        item {
            GlassCard {
                names.chunked(2).forEachIndexed { row, pair ->
                    Row(Modifier.fillMaxWidth()) {
                        pair.forEachIndexed { col, name ->
                            val idx = row * 2 + col
                            Row(
                                Modifier.weight(1f).padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Switch(
                                    checked = toggles[idx],
                                    onCheckedChange = { toggles[idx] = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = Violet
                                    )
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(name, color = if (toggles[idx]) Violet else Silver,
                                    fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
        item {
            val connected = status == TunnelStatus.CONNECTED
            val connecting = status == TunnelStatus.CONNECTING
            Button(
                onClick = {
                    if (connected || connecting) {
                        context.startService(
                            Intent(context, TunnelVpnService::class.java)
                                .setAction(TunnelVpnService.ACTION_STOP)
                        )
                    } else {
                        val prep = VpnService.prepare(context)
                        if (prep != null) vpnLauncher.launch(prep)
                        else {
                            val i = Intent(context, TunnelVpnService::class.java)
                                .putExtra(TunnelVpnService.EXTRA_CONFIG, config)
                                .putExtra(TunnelVpnService.EXTRA_UDP, toggles[5])
                            context.startForegroundService(i)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (connected) Color(0xFFB91C1C) else VioletDark
                )
            ) {
                Text(
                    when {
                        connected -> "DISCONNECT"
                        connecting -> "CONNECTING..."
                        else -> "CONNECT"
                    },
                    fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Status: $status   •   DNS: ${if (toggles[4]) "8.8.8.8" else "Off"}",
                color = Silver, fontSize = 13.sp
            )
        }
    }
}

@Composable
fun VpnTab() {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(sampleServers[0]) }
    val filtered = sampleServers.filter {
        it.country.contains(query, true) || it.ip.contains(query, true)
    }
    Column(Modifier.fillMaxSize().padding(14.dp)) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Cari negara / server...") },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = Violet) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Violet, unfocusedBorderColor = Color.Gray,
                focusedTextColor = Silver, unfocusedTextColor = Silver
            )
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = {}, label = { Text("${filtered.size} server") })
            AssistChip(onClick = {}, label = { Text("Terpilih: ${selected.country}") })
        }
        Spacer(Modifier.height(10.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered) { s ->
                GlassCard {
                    Text(s.flag, fontSize = 30.sp)
                    Text(s.country, color = Silver, fontWeight = FontWeight.Bold)
                    Text(s.ip, color = Color.Gray, fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssistChip(onClick = { selected = s }, label = { Text(s.proto) })
                        AssistChip(onClick = { selected = s }, label = { Text(s.ping) })
                    }
                    Text(s.speed, color = Violet, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun LogTab() {
    val logs by TunnelState.logs.collectAsState()
    val clipboard = LocalClipboardManager.current
    var filter by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = filter, onValueChange = { filter = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Filter log...") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Violet, unfocusedBorderColor = Color.Gray,
                    focusedTextColor = Silver, unfocusedTextColor = Silver
                )
            )
            IconButton({ clipboard.setText(AnnotatedString(logs.joinToString("\n"))) }) {
                Icon(Icons.Default.ContentCopy, null, tint = Violet)
            }
            IconButton({ TunnelState.clearLogs() }) {
                Icon(Icons.Default.Delete, null, tint = Color.Red)
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
                .background(Color.Black).padding(10.dp)
        ) {
            items(logs.filter { it.contains(filter, true) }) { line ->
                Text(line, color = Color(0xFF4ADE80),
                    fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
        }
    }
}