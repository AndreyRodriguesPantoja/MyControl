package com.example.mycontrol

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.mycontrol.data.AndroidTvPairing
import com.example.mycontrol.data.SamsungRemoteController
import com.example.mycontrol.data.SavedTv
import com.example.mycontrol.data.TvRemoteController
import com.example.mycontrol.data.TvScanner
import com.example.mycontrol.data.TvStorage
import com.example.mycontrol.pairing.PairingScreen
import com.example.mycontrol.pairing.PairingViewModel
import com.example.mycontrol.remote.RemoteScreen
import com.example.mycontrol.remote.RemoteViewModel
import com.example.mycontrol.remote.TvSwitcherDialog
import com.example.mycontrol.ui.theme.MyControlTheme
import com.example.mycontrol.data.WifiNetwork

class MainActivity : ComponentActivity() {

    private companion object {
        // Android 17 (API 37) em diante: acesso à rede local exige esta permissão
        const val LOCAL_NETWORK_PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"
    }

    private var localNetworkOk by mutableStateOf(true)

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            localNetworkOk = granted
        }

    private val storage by lazy { TvStorage(applicationContext) }

    private val pairingViewModel: PairingViewModel by viewModels {
        viewModelFactory {
            initializer {
                PairingViewModel(
                    AndroidTvPairing(),
                    SamsungRemoteController(),
                    TvScanner(applicationContext)
                )
            }
        }
    }

    private val remoteViewModel: RemoteViewModel by viewModels {
        viewModelFactory {
            initializer {
                RemoteViewModel(
                    TvRemoteController(),
                    SamsungRemoteController(),
                    TvScanner(applicationContext),
                    storage
                )
            }
        }
    }

    private fun hasLocalNetworkAccess(): Boolean =
        Build.VERSION.SDK_INT < 37 ||
                ContextCompat.checkSelfPermission(this, LOCAL_NETWORK_PERMISSION) ==
                PackageManager.PERMISSION_GRANTED

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        localNetworkOk = hasLocalNetworkAccess()
        if (!localNetworkOk) permissionLauncher.launch(LOCAL_NETWORK_PERMISSION)

        WifiNetwork.start(applicationContext)

        setContent {
            MyControlTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                        val wifiOk by WifiNetwork.available.collectAsStateWithLifecycle()
                        if (!localNetworkOk) {
                            LocalNetworkPermissionScreen(
                                onAllow = { permissionLauncher.launch(LOCAL_NETWORK_PERMISSION) },
                                onSettings = {
                                    startActivity(
                                        Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.parse("package:$packageName")
                                        )
                                    )
                                }
                            )
                        } else if (!wifiOk) {
                            NoWifiScreen(
                                onOpenSettings = {
                                    startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                                }
                            )
                        } else {
                            var tvs by remember { mutableStateOf(storage.getAll()) }
                            var active by remember { mutableStateOf(storage.getActive()) }
                            var adding by remember { mutableStateOf(false) }
                            var showSwitcher by remember { mutableStateOf(false) }

                            val current = active

                            if (current == null || adding) {
                                // ---------- Pareamento (nova TV) ----------
                                LaunchedEffect(Unit) { pairingViewModel.reset() }

                                val state by pairingViewModel.state.collectAsStateWithLifecycle()
                                val found by pairingViewModel.tvs.collectAsStateWithLifecycle()

                                PairingScreen(
                                    state = state,
                                    tvs = found,
                                    canCancel = current != null,
                                    onStart = pairingViewModel::startPairing,
                                    onSubmitPin = pairingViewModel::submitPin,
                                    onRetry = pairingViewModel::reset,
                                    onCancel = {
                                        pairingViewModel.cancel()
                                        adding = false
                                    },
                                    onPaired = {
                                        storage.save(
                                            SavedTv(
                                                name = pairingViewModel.lastName,
                                                ip = pairingViewModel.lastIp,
                                                type = pairingViewModel.lastType,
                                                token = pairingViewModel.lastToken
                                            )
                                        )
                                        tvs = storage.getAll()
                                        active = storage.getActive()
                                        adding = false
                                    }
                                )
                            } else {
                                // ---------- Controle ----------
                                val state by remoteViewModel.state.collectAsStateWithLifecycle()
                                val tvName by remoteViewModel.tvName.collectAsStateWithLifecycle()

                                LaunchedEffect(current.name) { remoteViewModel.connect(current) }

                                RemoteScreen(
                                    state = state,
                                    tvName = tvName,
                                    onKey = remoteViewModel::press,
                                    onRetry = remoteViewModel::reconnect,
                                    onChangeTv = { showSwitcher = true },
                                    onSendText = remoteViewModel::sendText
                                )

                                if (showSwitcher) {
                                    TvSwitcherDialog(
                                        tvs = tvs,
                                        activeName = current.name,
                                        onSelect = { tv ->
                                            storage.setActive(tv.name)
                                            active = storage.getActive()
                                            showSwitcher = false
                                        },
                                        onDelete = { tv ->
                                            if (tv.name == current.name) remoteViewModel.disconnect()
                                            storage.remove(tv.name)
                                            tvs = storage.getAll()
                                            active = storage.getActive()
                                            if (active == null) showSwitcher = false
                                        },
                                        onAdd = {
                                            showSwitcher = false
                                            adding = true
                                        },
                                        onDismiss = { showSwitcher = false }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Se o usuário liberou a permissão pelas configurações, atualiza a tela
        localNetworkOk = hasLocalNetworkAccess()
    }
}

@Composable
private fun LocalNetworkPermissionScreen(onAllow: () -> Unit, onSettings: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("MyControl", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(24.dp))
        Text(
            "Para encontrar e controlar a sua TV, o app precisa de permissão para acessar " +
                    "dispositivos da rede local (a mesma rede Wi-Fi da TV).",
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onAllow) { Text("Permitir") }
        TextButton(onClick = onSettings) { Text("Abrir configurações do app") }
    }
}
@Composable
private fun NoWifiScreen(onOpenSettings: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("MyControl", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(24.dp))
        Text(
            "Sem Wi-Fi. O MyControl controla a TV pela rede local, então o celular precisa " +
                    "estar no mesmo Wi-Fi da TV (ou em uma VPN para a sua casa). " +
                    "Só os dados móveis não alcançam a TV.",
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onOpenSettings) { Text("Abrir configurações de Wi-Fi") }
    }
}