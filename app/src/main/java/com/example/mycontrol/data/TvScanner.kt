package com.example.mycontrol.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class TvScanner(context: Context) {

    private val google = TvDiscovery(context)
    private val samsung = SamsungDiscovery(context)
    private val androidScan = AndroidTvScan()

    fun discover(): Flow<DiscoveredTv> = channelFlow {
        val seen: MutableSet<String> = ConcurrentHashMap.newKeySet()

        launch {
            google.discover()
                .catch { Log.w("MyControl", "Busca Google TV falhou: ${it.message}") }
                .collect {
                    seen.add(it.ip)
                    send(it)
                }
        }
        launch {
            samsung.discover()
                .catch { Log.w("MyControl", "Busca Samsung falhou: ${it.message}") }
                .collect {
                    seen.add(it.ip)
                    send(it)
                }
        }
        launch {
            delay(4000)
            androidScan.scan(seen)
                .catch { Log.w("MyControl", "Varredura Google TV falhou: ${it.message}") }
                .collect { if (seen.add(it.ip)) send(it) }
        }
    }

    /** Bloqueante: chame fora da thread principal. Devolve o nome se o IP for uma Samsung. */
    fun probeSamsung(ip: String): String? = samsung.probe(ip)
}