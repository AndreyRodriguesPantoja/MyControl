package com.example.mycontrol.data

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.net.Inet4Address

data class DiscoveredTv(val name: String, val ip: String, val type: TvType = TvType.GOOGLE)

class TvDiscovery(context: Context) {

    private val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager

    fun discover(): Flow<DiscoveredTv> = callbackFlow {
        val lock = Any()
        val queue = ArrayDeque<NsdServiceInfo>()
        var busy = false

        // O Android só resolve um serviço por vez, então usamos uma fila
        fun resolveNext() {
            val next = synchronized(lock) {
                if (busy || queue.isEmpty()) null
                else { busy = true; queue.removeFirst() }
            } ?: return

            nsd.resolveService(next, object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                    synchronized(lock) { busy = false }
                    resolveNext()
                }

                override fun onServiceResolved(info: NsdServiceInfo) {
                    val host = info.host
                    if (host is Inet4Address && host.hostAddress != null) {
                        trySend(DiscoveredTv(info.serviceName, host.hostAddress!!))
                    }
                    synchronized(lock) { busy = false }
                    resolveNext()
                }
            })
        }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onServiceFound(info: NsdServiceInfo) {
                synchronized(lock) { queue.addLast(info) }
                resolveNext()
            }
            override fun onServiceLost(info: NsdServiceInfo) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) { close() }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }

        nsd.discoverServices("_androidtvremote2._tcp.", NsdManager.PROTOCOL_DNS_SD, listener)
        awaitClose { runCatching { nsd.stopServiceDiscovery(listener) } }
    }
}