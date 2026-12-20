package com.example.mycontrol.remote

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mycontrol.data.SamsungRemoteController
import com.example.mycontrol.data.SavedTv
import com.example.mycontrol.data.TvController
import com.example.mycontrol.data.TvKey
import com.example.mycontrol.data.TvRemoteController
import com.example.mycontrol.data.TvScanner
import com.example.mycontrol.data.TvStorage
import com.example.mycontrol.data.TvType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

sealed interface RemoteState {
    data object Connecting : RemoteState
    data object Connected : RemoteState
    data class Error(val message: String) : RemoteState
}

class RemoteViewModel(
    private val google: TvRemoteController,
    private val samsung: SamsungRemoteController,
    private val scanner: TvScanner,
    private val storage: TvStorage
) : ViewModel() {

    private val _state = MutableStateFlow<RemoteState>(RemoteState.Connecting)
    val state: StateFlow<RemoteState> = _state.asStateFlow()

    private val _tvName = MutableStateFlow("")
    val tvName: StateFlow<String> = _tvName.asStateFlow()

    private var tv: SavedTv? = null
    private var controller: TvController = google
    private var connectJob: Job? = null

    init {
        // Se a TV Samsung entregar um token novo, salva
        samsung.onToken = { token ->
            tv?.let { current ->
                storage.updateToken(current.name, token)
                tv = current.copy(token = token)
            }
        }
    }

    fun connect(target: SavedTv) {
        google.disconnect()
        samsung.disconnect()
        tv = target
        controller = if (target.type == TvType.SAMSUNG) samsung else google
        _tvName.value = target.name
        reconnect()
    }

    fun reconnect() {
        val target = tv ?: return
        _state.value = RemoteState.Connecting
        connectJob?.cancel()
        connectJob = viewModelScope.launch {
            connectWithRecovery(target)
                .onSuccess { _state.value = RemoteState.Connected }
                .onFailure {
                    _state.value = RemoteState.Error(it.message ?: "Falha ao conectar na TV")
                }
        }
    }

    fun press(key: Int) {
        viewModelScope.launch {
            val target = tv ?: return@launch
            if (!ensureConnected(target)) return@launch

            controller.sendKey(key).onFailure {
                _state.value = RemoteState.Error(it.message ?: "Falha ao enviar o comando")
            }
        }
    }

    /** Digita texto na TV. onResult recebe null em caso de sucesso, ou a mensagem de erro. */
    fun sendText(text: String, submit: Boolean, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val target = tv
            if (target == null || !ensureConnected(target)) {
                onResult("Sem conexão com a TV")
                return@launch
            }
            val sent = controller.sendText(text)
            if (sent.isFailure) {
                onResult(sent.exceptionOrNull()?.message ?: "Falha ao enviar o texto")
                return@launch
            }
            if (submit) {
                delay(400)
                controller.sendKey(TvKey.ENTER)
            }
            onResult(null)
        }
    }

    private suspend fun ensureConnected(target: SavedTv): Boolean {
        if (controller.isConnected) return true
        _state.value = RemoteState.Connecting
        val result = connectWithRecovery(target)
        if (result.isFailure) {
            _state.value = RemoteState.Error(
                result.exceptionOrNull()?.message ?: "Falha ao conectar na TV"
            )
            return false
        }
        _state.value = RemoteState.Connected
        return true
    }

    /** Tenta o IP salvo; se falhar, procura a TV pelo nome (o IP pode ter mudado). */
    private suspend fun connectWithRecovery(target: SavedTv): Result<Unit> {
        val first = controller.connect(target)
        if (first.isSuccess) return first

        val found = withTimeoutOrNull(5000) {
            scanner.discover().first { it.name == target.name && it.type == target.type }
        }
        if (found != null && found.ip != target.ip) {
            Log.d("MyControl", "IP da TV mudou: ${target.ip} -> ${found.ip}")
            storage.updateIp(target.name, found.ip)
            val updated = target.copy(ip = found.ip)
            tv = updated
            return controller.connect(updated)
        }
        return first
    }

    fun disconnect() {
        google.disconnect()
        samsung.disconnect()
    }

    override fun onCleared() {
        google.release()
        samsung.release()
    }
}