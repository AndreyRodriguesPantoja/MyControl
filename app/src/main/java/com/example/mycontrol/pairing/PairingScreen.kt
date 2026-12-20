package com.example.mycontrol.pairing

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.mycontrol.data.DiscoveredTv
import com.example.mycontrol.data.TvType
import com.example.mycontrol.model.PairingState

private fun TvType.label(): String = if (this == TvType.SAMSUNG) "Samsung" else "Google TV"

@Composable
fun PairingScreen(
    state: PairingState,
    tvs: List<DiscoveredTv>,
    canCancel: Boolean,
    onStart: (ip: String, name: String, type: TvType?) -> Unit,
    onSubmitPin: (String) -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onPaired: () -> Unit
) {
    var ip by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var manual by remember { mutableStateOf(false) }

    LaunchedEffect(state) {
        if (state == PairingState.EnterIp) pin = ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("MyControl", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(24.dp))

        when (state) {
            PairingState.EnterIp -> {
                if (manual) {
                    Text(
                        "Digite o IP da TV (nas configurações de rede da TV ou no roteador). " +
                                "A marca é detectada automaticamente.",
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = ip,
                        onValueChange = { ip = it },
                        label = { Text("IP da TV") },
                        singleLine = true
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = {
                        val clean = ip.trim()
                        onStart(clean, "TV $clean", null)
                    }) { Text("Conectar") }
                    TextButton(onClick = { manual = false }) { Text("Procurar automaticamente") }
                } else {
                    Text("TVs encontradas na sua rede", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))

                    if (tvs.isEmpty()) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Procurando... Confira se a TV está ligada e no mesmo Wi-Fi. " +
                                    "Se ela não aparecer em alguns segundos, use \"Digitar o IP manualmente\" abaixo.",
                            textAlign = TextAlign.Center
                        )
                    } else {
                        tvs.forEach { tv ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clickable { onStart(tv.ip, tv.name, tv.type) }
                            ) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(tv.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${tv.type.label()} · ${tv.ip}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Toque na TV que deseja controlar",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    TextButton(onClick = { manual = true }) { Text("Digitar o IP manualmente") }
                    if (canCancel) {
                        TextButton(onClick = onCancel) { Text("Cancelar") }
                    }
                }
            }

            PairingState.Connecting, PairingState.Validating -> {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text(
                    if (state == PairingState.Connecting) "Conectando à TV..."
                    else "Validando PIN..."
                )
            }

            PairingState.WaitingApproval -> {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text(
                    "Olhe para a tela da TV e aceite a conexão com o \"MyControl\".",
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Use o controle remoto da TV para escolher \"Permitir\".",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                TextButton(onClick = onRetry) { Text("Cancelar") }
            }

            PairingState.WaitingPin -> {
                Text("Digite o código de 6 caracteres exibido na TV")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 6) pin = it },
                    label = { Text("PIN") },
                    singleLine = true
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = { onSubmitPin(pin) }) { Text("Parear") }
            }

            PairingState.Paired -> {
                Text("TV pareada com sucesso!")
                Spacer(Modifier.height(16.dp))
                Button(onClick = onPaired) { Text("Abrir controle") }
            }

            is PairingState.Error -> {
                Text(state.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Button(onClick = onRetry) { Text("Tentar novamente") }
            }
        }
    }
}

@Composable
private fun BrandButton(label: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) {
        Button(onClick = onClick) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick) { Text(label) }
    }
}