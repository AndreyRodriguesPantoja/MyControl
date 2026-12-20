package com.example.mycontrol.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class SamsungDiscovery(private val context: Context) {

    private companion object {
        const val TAG = "MyControl"
        val SEARCH_TARGETS = listOf(
            "urn:samsung.com:device:RemoteControlReceiver:1",
            "urn:dial-multiscreen-org:service:dial:1",
            "ssdp:all"
        )
    }

    private val baseClient = buildTrustAllClient()

    private val http: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(2, TimeUnit.SECONDS)
        .build()

    // Cliente rápido para a varredura da faixa de IPs
    private val scanClient: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(700, TimeUnit.MILLISECONDS)
        .readTimeout(1500, TimeUnit.MILLISECONDS)
        .build()

    /**
     * Pergunta à API da TV se aquele IP é uma Samsung.
     * Devolve o nome da TV, ou null se não for Samsung (ou não responder).
     * Bloqueante: chame fora da thread principal.
     */
    fun probe(ip: String): String? = probe(ip, http, verbose = true)

    private fun probe(ip: String, client: OkHttpClient, verbose: Boolean = false): String? {
        return try {
            client.newCall(Request.Builder().url("https://$ip:8002/api/v2/").build())
                .execute()
                .use { response ->
                    if (!response.isSuccessful) {
                        if (verbose) Log.w(TAG, "Sonda Samsung: $ip respondeu HTTP ${response.code}")
                        return@use null
                    }
                    val body = response.body?.string() ?: return@use null
                    val json = JSONObject(body)
                    val device = json.optJSONObject("device")
                    val isSamsung = json.optString("type").contains("Samsung", ignoreCase = true) ||
                            device?.optString("type")?.contains("Samsung", ignoreCase = true) == true
                    if (!isSamsung) {
                        if (verbose) Log.w(TAG, "Sonda Samsung: $ip respondeu, mas não é Samsung")
                        return@use null
                    }
                    if (verbose) Log.d(TAG, "Sonda Samsung: $ip é Samsung")
                    device?.optString("name")?.takeIf { it.isNotBlank() }
                        ?: json.optString("name").takeIf { it.isNotBlank() }
                        ?: "TV Samsung"
                }
        } catch (e: Exception) {
            if (verbose) {
                Log.w(TAG, "Sonda Samsung falhou em $ip: ${e.javaClass.simpleName}: ${e.message}")
            }
            null
        }
    }

    fun discover(): Flow<DiscoveredTv> = callbackFlow {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val lock = wifi.createMulticastLock("mycontrol-ssdp").apply {
            setReferenceCounted(false)
            acquire()
        }
        val socket = DatagramSocket().apply { soTimeout = 1000 }
        val checked: MutableSet<String> = ConcurrentHashMap.newKeySet()

        // 1) Busca por multicast (rápida quando a rede deixa passar)
        val sender = launch(Dispatchers.IO) {
            val group = InetAddress.getByName("239.255.255.250")
            repeat(3) {
                for (target in SEARCH_TARGETS) {
                    val request = (
                            "M-SEARCH * HTTP/1.1\r\n" +
                                    "HOST: 239.255.255.250:1900\r\n" +
                                    "MAN: \"ssdp:discover\"\r\n" +
                                    "MX: 2\r\n" +
                                    "ST: $target\r\n\r\n"
                            ).toByteArray()
                    try {
                        socket.send(DatagramPacket(request, request.size, group, 1900))
                    } catch (e: Exception) {
                        Log.w(TAG, "SSDP: falha ao enviar a busca: ${e.message}")
                    }
                }
                delay(2000)
            }
        }

        val receiver = launch(Dispatchers.IO) {
            val buffer = ByteArray(2048)
            while (isActive) {
                try {
                    val packet = DatagramPacket(buffer, buffer.size)
                    socket.receive(packet)
                    val ip = packet.address.hostAddress
                    if (ip != null && checked.add(ip)) {
                        launch {
                            val name = probe(ip)
                            if (name != null) trySend(DiscoveredTv(name, ip, TvType.SAMSUNG))
                        }
                    }
                } catch (e: SocketTimeoutException) {
                    // normal: volta a esperar respostas
                } catch (e: Exception) {
                    break
                }
            }
        }

        // 2) Varredura da faixa de IPs (não depende de multicast)
        val scanner = launch(Dispatchers.IO) {
            val prefix = WifiNetwork.awaitLocalPrefix() ?: return@launch
            Log.d(TAG, "Varrendo $prefix.1-254 em busca de TVs Samsung")
            val gate = Semaphore(40)
            for (host in 1..254) {
                val ip = "$prefix.$host"
                if (!checked.add(ip)) continue
                launch {
                    gate.withPermit {
                        val name = probe(ip, scanClient)
                        if (name != null) {
                            Log.d(TAG, "Samsung encontrada em $ip: $name")
                            trySend(DiscoveredTv(name, ip, TvType.SAMSUNG))
                        }
                    }
                }
            }
        }

        awaitClose {
            sender.cancel()
            receiver.cancel()
            scanner.cancel()
            runCatching { socket.close() }
            runCatching { lock.release() }
        }
    }
}