package com.example.mycontrol.remote

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.mycontrol.data.TvKey
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Keyboard

private val PowerRed = Color(0xFFD93025)
private val StatusGreen = Color(0xFF2E9E5B)
private val StatusAmber = Color(0xFFE0A100)

@Composable
fun RemoteScreen(
    state: RemoteState,
    tvName: String,
    onKey: (Int) -> Unit,
    onRetry: () -> Unit,
    onChangeTv: () -> Unit,
    onSendText: (String, Boolean, (String?) -> Unit) -> Unit
) {
    val enabled = state is RemoteState.Connected
    var showKeyboard by remember { mutableStateOf(false) }
    val statusColor = when (state) {
        RemoteState.Connected -> StatusGreen
        RemoteState.Connecting -> StatusAmber
        is RemoteState.Error -> MaterialTheme.colorScheme.error
    }
    val statusText = when (state) {
        RemoteState.Connected -> "Conectado"
        RemoteState.Connecting -> "Conectando..."
        is RemoteState.Error -> "Desconectado"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Barra superior: power, título com status, trocar TV
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PressKey(
                enabled = enabled,
                modifier = Modifier.size(48.dp),
                container = PowerRed.copy(alpha = 0.15f),
                onPress = { onKey(TvKey.POWER) }
            ) {
                Icon(Icons.Filled.PowerSettingsNew, contentDescription = "Ligar/desligar", tint = PowerRed)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("MyControl", style = MaterialTheme.typography.titleLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("$tvName · $statusText", style = MaterialTheme.typography.labelMedium)
                }
            }

            TextButton(onClick = onChangeTv) { Text("Trocar TV") }
        }

        if (state is RemoteState.Error) {
            Text(
                state.message,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
            Button(onClick = onRetry) { Text("Reconectar") }
        }

        // Voltar e Home
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PillButton("Voltar", Icons.AutoMirrored.Filled.ArrowBack, enabled, Modifier.weight(1f)) {
                onKey(TvKey.BACK)
            }
            PillButton("Home", Icons.Filled.Home, enabled, Modifier.weight(1f)) {
                onKey(TvKey.HOME)
            }
        }

        DPad(enabled = enabled, onKey = onKey)

        // Volume, mudo e canais
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RockerPill(
                label = "Vol",
                enabled = enabled,
                upIcon = Icons.Filled.Add,
                downIcon = Icons.Filled.Remove,
                repeat = true,
                onUp = { onKey(TvKey.VOLUME_UP) },
                onDown = { onKey(TvKey.VOLUME_DOWN) }
            )

            PressKey(
                enabled = enabled,
                modifier = Modifier.size(68.dp),
                container = MaterialTheme.colorScheme.surfaceVariant,
                onPress = { onKey(TvKey.VOLUME_MUTE) }
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = "Mudo")
            }

            RockerPill(
                label = "Canal",
                enabled = enabled,
                upIcon = Icons.Filled.KeyboardArrowUp,
                downIcon = Icons.Filled.KeyboardArrowDown,
                repeat = false,
                onUp = { onKey(TvKey.CHANNEL_UP) },
                onDown = { onKey(TvKey.CHANNEL_DOWN) }
            )
        }

        PillButton(
            label = "Digitar na TV",
            icon = Icons.Filled.Keyboard,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth()
        ) { showKeyboard = true }

        Spacer(Modifier.height(8.dp))

        if (showKeyboard) {
            KeyboardDialog(
                onSend = onSendText,
                onDismiss = { showKeyboard = false }
            )
        }
    }
}

/** Cruzeta circular com OK no centro. Segurar uma seta repete o comando. */
@Composable
private fun DPad(enabled: Boolean, onKey: (Int) -> Unit) {
    val arrowTint = MaterialTheme.colorScheme.onPrimaryContainer

    Box(
        modifier = Modifier
            .size(260.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        PressKey(
            enabled = enabled,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp)
                .size(72.dp),
            repeat = true,
            onPress = { onKey(TvKey.DPAD_UP) }
        ) {
            Icon(Icons.Filled.KeyboardArrowUp, "Cima", Modifier.size(40.dp), tint = arrowTint)
        }
        PressKey(
            enabled = enabled,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
                .size(72.dp),
            repeat = true,
            onPress = { onKey(TvKey.DPAD_DOWN) }
        ) {
            Icon(Icons.Filled.KeyboardArrowDown, "Baixo", Modifier.size(40.dp), tint = arrowTint)
        }
        PressKey(
            enabled = enabled,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 10.dp)
                .size(72.dp),
            repeat = true,
            onPress = { onKey(TvKey.DPAD_LEFT) }
        ) {
            Icon(Icons.Filled.KeyboardArrowLeft, "Esquerda", Modifier.size(40.dp), tint = arrowTint)
        }
        PressKey(
            enabled = enabled,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp)
                .size(72.dp),
            repeat = true,
            onPress = { onKey(TvKey.DPAD_RIGHT) }
        ) {
            Icon(Icons.Filled.KeyboardArrowRight, "Direita", Modifier.size(40.dp), tint = arrowTint)
        }

        PressKey(
            enabled = enabled,
            modifier = Modifier.size(100.dp),
            container = MaterialTheme.colorScheme.primary,
            onPress = { onKey(TvKey.DPAD_CENTER) }
        ) {
            Text(
                "OK",
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge
            )
        }
    }
}

/** Botão vertical em pílula (+ em cima, rótulo no meio, − embaixo). */
@Composable
private fun RockerPill(
    label: String,
    enabled: Boolean,
    upIcon: ImageVector,
    downIcon: ImageVector,
    repeat: Boolean,
    onUp: () -> Unit,
    onDown: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(84.dp)
            .height(208.dp)
            .clip(RoundedCornerShape(42.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        PressKey(
            enabled = enabled,
            modifier = Modifier.size(64.dp),
            repeat = repeat,
            onPress = onUp
        ) {
            Icon(upIcon, contentDescription = "$label mais", modifier = Modifier.size(32.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge)
        PressKey(
            enabled = enabled,
            modifier = Modifier.size(64.dp),
            repeat = repeat,
            onPress = onDown
        ) {
            Icon(downIcon, contentDescription = "$label menos", modifier = Modifier.size(32.dp))
        }
    }
}

@Composable
private fun PillButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onPress: () -> Unit
) {
    PressKey(
        enabled = enabled,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(26.dp),
        container = MaterialTheme.colorScheme.surfaceVariant,
        onPress = onPress
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * Base de todos os botões: envia o comando ao tocar, vibra de leve,
 * dá um efeito de "apertar" e, se repeat = true, repete enquanto estiver segurado.
 */
@Composable
private fun PressKey(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    repeat: Boolean = false,
    shape: Shape = CircleShape,
    container: Color = Color.Transparent,
    onPress: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val latestOnPress by rememberUpdatedState(onPress)
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, label = "press")

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.38f
            }
            .clip(shape)
            .background(container)
            .pointerInput(enabled, repeat) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        pressed = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestOnPress()
                        coroutineScope {
                            val job = if (repeat) {
                                launch {
                                    delay(400)
                                    while (true) {
                                        latestOnPress()
                                        delay(120)
                                    }
                                }
                            } else null
                            tryAwaitRelease()
                            job?.cancel()
                        }
                        pressed = false
                    }
                )
            },
        contentAlignment = Alignment.Center,
        content = content
    )
}