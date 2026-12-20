package com.example.mycontrol.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Inet4Address

/**
 * Acompanha o Wi-Fi (e uma eventual VPN) do celular e prende o app ao Wi-Fi,
 * para o tráfego da rede local não sair pelos dados móveis.
 */
object WifiNetwork {

    private const val TAG = "MyControl"

    private val _available = MutableStateFlow(true)

    /** true quando há Wi-Fi ou VPN ativos. */
    val available: StateFlow<Boolean> = _available.asStateFlow()

    @Volatile private var wifi: Network? = null
    @Volatile private var vpnActive = false
    private var started = false
    private var connectivity: ConnectivityManager? = null

    private fun refresh() {
        _available.value = wifi != null || vpnActive
    }

    fun start(context: Context) {
        if (started) return
        started = true

        val cm = context.applicationContext
            .getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        connectivity = cm

        val wifiRequest = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        cm.registerNetworkCallback(wifiRequest, object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                wifi = network
                runCatching { cm.bindProcessToNetwork(network) }
                Log.d(TAG, "Wi-Fi disponível; app preso a essa rede")
                refresh()
            }

            override fun onLost(network: Network) {
                if (wifi == network) {
                    wifi = null
                    runCatching { cm.bindProcessToNetwork(null) }
                    Log.d(TAG, "Wi-Fi perdido")
                    refresh()
                }
            }
        })

        val vpnRequest = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        cm.registerNetworkCallback(vpnRequest, object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                vpnActive = true
                refresh()
            }

            override fun onLost(network: Network) {
                vpnActive = false
                refresh()
            }
        })

        // Se nenhum Wi-Fi/VPN aparecer logo após iniciar, passa a valer "sem Wi-Fi"
        Handler(Looper.getMainLooper()).postDelayed({ refresh() }, 1500)
    }

    /** Ex.: celular em 192.168.0.104 -> "192.168.0". Só vale para o Wi-Fi. */
    fun localPrefix(): String? {
        val network = wifi ?: return null
        val props = connectivity?.getLinkProperties(network) ?: return null
        val address = props.linkAddresses
            .map { it.address }
            .firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
            ?.hostAddress ?: return null
        val parts = address.split(".")
        return if (parts.size == 4) "${parts[0]}.${parts[1]}.${parts[2]}" else null
    }

    /** Espera o Wi-Fi ficar disponível (útil logo ao abrir o app). */
    suspend fun awaitLocalPrefix(timeoutMs: Long = 3000): String? {
        val start = SystemClock.elapsedRealtime()
        while (SystemClock.elapsedRealtime() - start < timeoutMs) {
            localPrefix()?.let { return it }
            delay(200)
        }
        return null
    }
}