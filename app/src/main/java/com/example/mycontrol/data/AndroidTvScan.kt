package com.example.mycontrol.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.net.InetSocketAddress
import java.net.Socket

/** Procura Google TV / Android TV varrendo a faixa de IPs (não depende de mDNS). */
class AndroidTvScan {

    private companion object {
        const val TAG = "MyControl"
        const val PAIRING_PORT = 6467
    }

    fun scan(seen: Set<String>): Flow<DiscoveredTv> = channelFlow {
        val prefix = WifiNetwork.awaitLocalPrefix() ?: return@channelFlow
        Log.d(TAG, "Varrendo $prefix.1-254 em busca de Google TV")
        val gate = Semaphore(40)
        for (host in 1..254) {
            val ip = "$prefix.$host"
            if (ip in seen) continue
            launch(Dispatchers.IO) {
                gate.withPermit {
                    if (isPortOpen(ip)) {
                        Log.d(TAG, "Google TV encontrada por varredura em $ip")
                        send(DiscoveredTv("Google TV $ip", ip, TvType.GOOGLE))
                    }
                }
            }
        }
    }

    private fun isPortOpen(ip: String): Boolean = try {
        Socket().use { it.connect(InetSocketAddress(ip, PAIRING_PORT), 600) }
        true
    } catch (e: Exception) {
        false
    }
}

