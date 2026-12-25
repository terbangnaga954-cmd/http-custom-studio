package com.httpcustom.studio

import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.httpcustom.studio.service.HttpCustomVpnService
import com.httpcustom.studio.ui.MainViewModel
import com.httpcustom.studio.ui.screens.MainScreen
import com.httpcustom.studio.ui.theme.HttpCustomTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            startVpnService()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HttpCustomTheme {
                MainScreen(
                    viewModel = viewModel,
                    onConnectClick = { requestVpnAndStart() },
                    onDisconnectClick = { stopVpnService() },
                    onSyncClick = {
                        viewModel.syncAndScreenServers("https://example.com/public-vpn-list.json")
                    }
                )
            }
        }
    }

    private fun requestVpnAndStart() {
        val intent = VpnService.prepare(this)
        if (intent != null) {
            vpnPermissionLauncher.launch(intent)
        } else {
            startVpnService()
        }
    }

    private fun startVpnService() {
        val intent = Intent(this, HttpCustomVpnService::class.java).apply {
            action = HttpCustomVpnService.ACTION_CONNECT
            putExtra("kill_switch", viewModel.uiState.value.killSwitchEnabled)
        }
        startForegroundService(intent)
    }

    private fun stopVpnService() {
        val intent = Intent(this, HttpCustomVpnService::class.java).apply {
            action = HttpCustomVpnService.ACTION_DISCONNECT
        }
        startService(intent)
    }
}
