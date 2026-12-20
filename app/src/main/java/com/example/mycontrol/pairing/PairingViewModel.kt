package com.example.mycontrol.pairing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mycontrol.data.DiscoveredTv
import com.example.mycontrol.data.PairingRepository
import com.example.mycontrol.data.SamsungRemoteController
import com.example.mycontrol.data.TvScanner
import com.example.mycontrol.data.TvType
import com.example.mycontrol.model.PairingState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
class PairingViewModel(
    private val repository: PairingRepository,
    private val samsung: SamsungRemoteController,
    private val scanner: TvScanner
) : ViewModel() {

    private val _state = MutableStateFlow<PairingState>(PairingState.EnterIp)
    val state: StateFlow<PairingState> = _state.asStateFlow()

    private val _tvs = MutableStateFlow<List<DiscoveredTv>>(emptyList())
    val tvs: StateFlow<List<DiscoveredTv>> = _tvs.asStateFlow()

    var lastIp: String = ""
        private set
    var lastName: String = ""
        private set
    var lastType: TvType = TvType.GOOGLE
        private set
    var lastToken: String? = null
        private set

    private var discoveryJob: Job? = null
    private var pairingJob: Job? = null

    private fun startDiscovery() {
        discoveryJob?.cancel()
        _tvs.value = emptyList()
        discoveryJob = viewModelScope.launch {
            scanner.discover().collect { tv ->
                _tvs.update { list ->
                    if (list.any { it.ip == tv.ip }) list else list + tv
                }
            }
        }
    }

    private fun stopDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = null
    }

    fun startPairing(ip: String, name: String, type: TvType?) {
        if (!ip.matches(Regex("""^(\d{1,3}\.){3}\d{1,3}$"""))) {
            _state.value = PairingState.Error("IP inválido. Exemplo: 192.168.0.15")
            return
        }
        stopDiscovery()
        pairingJob?.cancel()
        lastIp = ip
        lastToken = null

        pairingJob = viewModelScope.launch {
            val resolvedType: TvType
            val resolvedName: String

            if (type != null) {
                resolvedType = type
                resolvedName = name
            } else {
                // IP digitado à mão: descobre a marca consultando a TV
                _state.value = PairingState.Connecting
                val samsungName = withContext(Dispatchers.IO) { scanner.probeSamsung(ip) }
                if (samsungName != null) {
                    resolvedType = TvType.SAMSUNG
                    resolvedName = samsungName
                } else {
                    resolvedType = TvType.GOOGLE
                    resolvedName = name
                }
            }
            lastType = resolvedType
            lastName = resolvedName

            when (resolvedType) {
                TvType.GOOGLE -> {
                    _state.value = PairingState.Connecting

                    repository.startPairing(ip)
                        .onSuccess { _state.value = PairingState.WaitingPin }
                        .onFailure {
                            val message = if (type == null) {
                                "Não consegui falar com a TV em $ip, nem como Samsung nem como " +
                                        "Google TV. Confira se ela está ligada e na mesma rede. " +
                                        "(${it.message})"
                            } else {
                                it.message ?: "Falha ao conectar na TV"
                            }
                            _state.value = PairingState.Error(message)
                        }
                }
                TvType.SAMSUNG -> {
                    // Sem PIN: a TV mostra um aviso e o usuário aceita com o controle da TV
                    _state.value = PairingState.WaitingApproval
                    samsung.connectRaw(ip, null)
                        .onSuccess { token ->
                            lastToken = token
                            samsung.disconnect()
                            _state.value = PairingState.Paired
                        }
                        .onFailure {
                            _state.value = PairingState.Error(it.message ?: "Falha ao conectar na TV")
                        }
                }
            }
        }
    }

    fun submitPin(pin: String) {
        if (!pin.matches(Regex("^[0-9A-Fa-f]{6}$"))) {
            _state.value = PairingState.Error("O PIN tem 6 caracteres (0-9 e A-F)")
            return
        }
        _state.value = PairingState.Validating
        pairingJob = viewModelScope.launch {
            repository.submitPin(pin.uppercase())
                .onSuccess { _state.value = PairingState.Paired }
                .onFailure { _state.value = PairingState.Error(it.message ?: "PIN incorreto") }
        }
    }

    /** Volta ao início e (re)começa a procurar TVs. */
    fun reset() {
        pairingJob?.cancel()
        samsung.disconnect()
        _state.value = PairingState.EnterIp
        startDiscovery()
    }

    /** Sai da tela de pareamento sem parear. */
    fun cancel() {
        pairingJob?.cancel()
        samsung.disconnect()
        stopDiscovery()
        _state.value = PairingState.EnterIp
    }

    override fun onCleared() {
        samsung.release()
    }
}