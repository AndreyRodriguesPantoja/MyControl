package com.example.mycontrol.data

import android.annotation.SuppressLint
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLException
import javax.net.ssl.X509TrustManager
import kotlin.coroutines.cancellation.CancellationException
import okhttp3.ConnectionSpec
import okhttp3.TlsVersion

/** Cliente HTTP que aceita o certificado autoassinado da TV (rede local). */
@SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
internal fun buildTrustAllClient(): OkHttpClient {
    val trustManager = object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
        override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
    }
    val sslContext = SSLContext.getInstance("TLSv1.2").apply {
        init(null, arrayOf(trustManager), SecureRandom())
    }
    val tls12Only = ConnectionSpec.Builder(ConnectionSpec.COMPATIBLE_TLS)
        .tlsVersions(TlsVersion.TLS_1_2)
        .build()
    return OkHttpClient.Builder()
        .sslSocketFactory(sslContext.socketFactory, trustManager)
        .hostnameVerifier { _, _ -> true }
        .connectionSpecs(listOf(tls12Only))
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
}

class SamsungRemoteController : TvController {

    private companion object {
        const val TAG = "MyControl"
        const val APP_NAME = "MyControl"
        const val PORT = 8002
        const val APPROVAL_TIMEOUT_MS = 35_000L

        // Nosso vocabulário de teclas (códigos Android) -> nomes de tecla da Samsung
        val KEYS = mapOf(
            TvKey.HOME to "KEY_HOME",
            TvKey.BACK to "KEY_RETURN",
            TvKey.DPAD_UP to "KEY_UP",
            TvKey.DPAD_DOWN to "KEY_DOWN",
            TvKey.DPAD_LEFT to "KEY_LEFT",
            TvKey.DPAD_RIGHT to "KEY_RIGHT",
            TvKey.DPAD_CENTER to "KEY_ENTER",
            TvKey.ENTER to "KEY_ENTER",
            TvKey.VOLUME_UP to "KEY_VOLUP",
            TvKey.VOLUME_DOWN to "KEY_VOLDOWN",
            TvKey.VOLUME_MUTE to "KEY_MUTE",
            TvKey.POWER to "KEY_POWER",
            TvKey.CHANNEL_UP to "KEY_CHUP",
            TvKey.CHANNEL_DOWN to "KEY_CHDOWN"
        )
    }

    private val client = buildTrustAllClient()

    @Volatile private var webSocket: WebSocket? = null
    @Volatile private var connected = false

    /** Chamado quando a TV entrega um token novo (para ser salvo). */
    var onToken: ((String) -> Unit)? = null

    override val isConnected: Boolean
        get() = connected && webSocket != null

    override suspend fun connect(tv: SavedTv): Result<Unit> =
        connectRaw(tv.ip, tv.token).map { newToken ->
            if (newToken != null && newToken != tv.token) onToken?.invoke(newToken)
            Unit
        }

    /**
     * Conecta na TV. Na primeira vez (sem token) a TV mostra um aviso na tela
     * e espera o usuário aceitar. Devolve o token recebido (ou null).
     */
    suspend fun connectRaw(ip: String, token: String?): Result<String?> =
        withContext(Dispatchers.IO) {
            disconnect()
            runCatching {
                // "" significa "conectou, mas a TV não enviou token"
                val result = CompletableDeferred<String>()
                val name = Base64.encodeToString(APP_NAME.toByteArray(), Base64.NO_WRAP)
                val url = HttpUrl.Builder()
                    .scheme("https")
                    .host(ip)
                    .port(PORT)
                    .addPathSegments("api/v2/channels/samsung.remote.control")
                    .addQueryParameter("name", name)
                    .apply { if (!token.isNullOrBlank()) addQueryParameter("token", token) }
                    .build()

                val listener = object : WebSocketListener() {
                    override fun onMessage(webSocket: WebSocket, text: String) {
                        val json = runCatching { JSONObject(text) }.getOrNull() ?: return
                        val event = json.optString("event")
                        Log.d(TAG, "Samsung evento=$event")
                        when (event) {
                            "ms.channel.connect" -> {
                                val newToken = json.optJSONObject("data")
                                    ?.optString("token")
                                    ?.takeIf { it.isNotBlank() }
                                connected = true
                                result.complete(newToken ?: token ?: "")
                            }
                            "ms.channel.unauthorized" -> result.completeExceptionally(
                                PairingException(
                                    "A TV Samsung recusou a conexão. Aceite o aviso na tela da TV " +
                                            "ou, se já recusou antes, remova e adicione a TV de novo."
                                )
                            )
                            "ms.channel.timeOut" -> result.completeExceptionally(
                                PairingException("Tempo esgotado. Aceite a conexão na TV mais rápido.")
                            )
                        }
                    }

                    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                        connected = false
                        webSocket.close(code, reason)
                        result.completeExceptionally(IOException("Conexão encerrada pela TV"))
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        connected = false
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        Log.w(TAG, "Samsung WebSocket falhou: ${t.message}")
                        connected = false
                        result.completeExceptionally(t)
                    }
                }

                webSocket = client.newWebSocket(Request.Builder().url(url).build(), listener)

                val value = withTimeoutOrNull(APPROVAL_TIMEOUT_MS) { result.await() }
                    ?: throw PairingException(
                        "A TV não respondeu a tempo. Aceite a conexão na tela da TV e tente de novo."
                    )
                Log.d(TAG, "Samsung conectada")
                value.ifBlank { null }
            }.recoverCatching {
                if (it is CancellationException) throw it
                Log.e(TAG, "Falha ao conectar na Samsung", it)
                disconnect()
                throw friendly(it)
            }
        }

    override suspend fun sendKey(keyCode: Int): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val key = KEYS[keyCode]
                ?: throw PairingException("Esta tecla não é suportada na TV Samsung")
            val params = JSONObject()
                .put("Cmd", "Click")
                .put("DataOfCmd", key)
                .put("Option", "false")
                .put("TypeOfRemote", "SendRemoteKey")
            sendCommand(params)
        }
    }

    override suspend fun sendText(text: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (text.isEmpty()) throw PairingException("Digite algum texto")
            val encoded = Base64.encodeToString(text.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            val params = JSONObject()
                .put("Cmd", encoded)
                .put("DataOfCmd", "base64")
                .put("TypeOfRemote", "SendInputString")
            sendCommand(params)
        }
    }

    private fun sendCommand(params: JSONObject) {
        val ws = webSocket ?: throw PairingException("Sem conexão com a TV")
        val message = JSONObject()
            .put("method", "ms.remote.control")
            .put("params", params)
            .toString()
        if (!ws.send(message)) {
            connected = false
            throw PairingException("Falha ao enviar o comando. A conexão com a TV caiu.")
        }
    }

    override fun disconnect() {
        connected = false
        runCatching { webSocket?.close(1000, null) }
        webSocket = null
    }

    override fun release() = disconnect()

    private fun friendly(e: Throwable): Exception = when (e) {
        is PairingException -> e
        is SocketTimeoutException -> PairingException("A TV não respondeu. Ela está ligada?")
        is ConnectException, is NoRouteToHostException ->
            PairingException("Não foi possível conectar. A TV está ligada e na mesma rede?")
        is SSLException -> PairingException("Falha na conexão segura com a TV.")
        is IOException -> PairingException("Falha de conexão com a TV: ${e.message}")
        else -> PairingException(e.message ?: "Erro desconhecido")
    }
}