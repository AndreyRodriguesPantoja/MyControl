package com.example.mycontrol.data

import android.annotation.SuppressLint
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.OutputStream
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLException
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager

/** Códigos de tecla do Android usados pelo controle (vocabulário do app). */
object TvKey {
    const val HOME = 3
    const val BACK = 4
    const val DPAD_UP = 19
    const val DPAD_DOWN = 20
    const val DPAD_LEFT = 21
    const val DPAD_RIGHT = 22
    const val DPAD_CENTER = 23
    const val VOLUME_UP = 24
    const val VOLUME_DOWN = 25
    const val POWER = 26
    const val ENTER = 66
    const val VOLUME_MUTE = 164
    const val CHANNEL_UP = 166
    const val CHANNEL_DOWN = 167
}

class TvRemoteController : TvController {

    private companion object {
        const val TAG = "MyControl"
        const val REMOTE_PORT = 6466
        const val FEATURES = 622L
        const val DIRECTION_SHORT = 3L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Any()

    @Volatile private var socket: SSLSocket? = null
    private var output: OutputStream? = null
    private var readJob: Job? = null

    // Contadores do teclado, informados pela TV quando um campo de texto recebe foco
    @Volatile private var imeCounter = 0
    @Volatile private var fieldCounter = 0

    override val isConnected: Boolean
        get() = socket?.isClosed == false && readJob?.isActive == true

    @SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
    private val trustAll = object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
        override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
    }

    override suspend fun connect(tv: SavedTv): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            disconnect()
            imeCounter = 0
            fieldCounter = 0

            val context = SSLContext.getInstance("TLSv1.2")
            context.init(ClientIdentity.keyManagers(), arrayOf(trustAll), null)

            val sock = context.socketFactory.createSocket() as SSLSocket
            socket = sock
            sock.connect(InetSocketAddress(tv.ip, REMOTE_PORT), 5000)
            sock.soTimeout = 10000
            sock.startHandshake()
            Log.d(TAG, "TLS do controle conectado em ${tv.ip}")

            val inp = DataInputStream(sock.inputStream)
            output = sock.outputStream

            var ready = false
            var guard = 0
            while (!ready) {
                if (++guard > 20) throw IOException("A TV não finalizou a conexão")
                ready = handle(readMessage(inp))
            }

            sock.soTimeout = 0
            readJob = scope.launch {
                try {
                    while (isActive) handle(readMessage(inp))
                } catch (e: Exception) {
                    if (isActive) Log.w(TAG, "Conexão de controle encerrada: ${e.message}")
                }
            }
            Log.d(TAG, "Controle pronto")
            Unit
        }.recoverCatching {
            Log.e(TAG, "Falha ao conectar no controle", it)
            disconnect()
            throw friendly(it)
        }
    }

    override suspend fun sendKey(keyCode: Int): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!isConnected) throw PairingException("Sem conexão com a TV")
            val key = ProtoWriter()
                .varint(1, keyCode.toLong())
                .varint(2, DIRECTION_SHORT)
            send(ProtoWriter().message(10, key))
        }
    }

    /**
     * Digita texto no campo que estiver em foco na TV (o teclado da TV precisa estar aberto).
     * Mensagem RemoteImeBatchEdit (campo 21): contadores + edit_info { insert, text_field_status }.
     */
    override suspend fun sendText(text: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!isConnected) throw PairingException("Sem conexão com a TV")
            if (text.isEmpty()) throw PairingException("Digite algum texto")

            val textStatus = ProtoWriter()
                .varint(1, text.length.toLong())   // start (cursor depois do texto)
                .varint(2, text.length.toLong())   // end
                .string(3, text)                    // value
            val editInfo = ProtoWriter()
                .varint(1, 1)                       // insert
                .message(2, textStatus)
            val batch = ProtoWriter()
                .varint(1, imeCounter.toLong())
                .varint(2, fieldCounter.toLong())
                .message(3, editInfo)

            Log.d(TAG, "Enviando texto (ime=$imeCounter field=$fieldCounter, ${text.length} caracteres)")
            send(ProtoWriter().message(21, batch))
        }
    }

    override fun disconnect() {
        readJob?.cancel()
        readJob = null
        runCatching { socket?.close() }
        socket = null
        output = null
    }

    override fun release() {
        disconnect()
        scope.cancel()
    }

    // ---------- Protocolo ----------

    /** Trata uma mensagem da TV. Devolve true quando o handshake terminou. */
    private fun handle(message: ByteArray): Boolean {
        val fields = ProtoReader.parse(message)
        Log.d(TAG, "TV enviou campos=${fields.keys}")

        when {
            fields.containsKey(1) -> sendConfigure()
            fields.containsKey(2) -> {
                send(ProtoWriter().message(2, ProtoWriter().varint(1, FEATURES)))
                return true
            }
            fields.containsKey(8) -> {
                val inner = ProtoReader.parse(fields[8]!!.first() as ByteArray)
                val value = inner[1]?.firstOrNull() as? Long ?: 0L
                send(ProtoWriter().message(9, ProtoWriter().varint(1, value)))
            }
            fields.containsKey(20) -> trackImeKeyInject(fields[20]!!.first() as ByteArray)
            fields.containsKey(22) -> trackImeShowRequest(fields[22]!!.first() as ByteArray)
            fields.containsKey(3) ->
                throw PairingException("A TV recusou o controle. Tente parear novamente.")
        }
        return false
    }

    private fun readCounter(bytes: ByteArray?): Int? =
        bytes?.let { (ProtoReader.parse(it)[1]?.firstOrNull() as? Long)?.toInt() }

    // remote_ime_key_inject (20): app_info { counter }, text_field_status { counter_field }
    private fun trackImeKeyInject(data: ByteArray) {
        val msg = ProtoReader.parse(data)
        readCounter(msg[1]?.firstOrNull() as? ByteArray)?.let { imeCounter = it }
        readCounter(msg[2]?.firstOrNull() as? ByteArray)?.let { fieldCounter = it }
        Log.d(TAG, "Teclado da TV: ime=$imeCounter field=$fieldCounter")
    }

    // remote_ime_show_request (22): remote_text_field_status { counter_field }
    private fun trackImeShowRequest(data: ByteArray) {
        val msg = ProtoReader.parse(data)
        readCounter(msg[2]?.firstOrNull() as? ByteArray)?.let { fieldCounter = it }
        Log.d(TAG, "Campo de texto aberto na TV: field=$fieldCounter")
    }

    private fun sendConfigure() {
        val device = ProtoWriter()
            .string(1, "MyControl")
            .string(2, "MyControl")
            .varint(3, 1)
            .string(4, "1")
            .string(5, "com.example.mycontrol")
            .string(6, "1.0.0")
        val configure = ProtoWriter()
            .varint(1, FEATURES)
            .message(2, device)
        send(ProtoWriter().message(1, configure))
    }

    private fun send(message: ProtoWriter) {
        val bytes = message.toByteArray()
        val out = output ?: throw PairingException("Sem conexão com a TV")
        synchronized(writeLock) {
            out.write(varintBytes(bytes.size))
            out.write(bytes)
            out.flush()
        }
    }

    private fun readMessage(inp: DataInputStream): ByteArray {
        var length = 0
        var shift = 0
        while (true) {
            val b = inp.read()
            if (b < 0) throw IOException("Conexão encerrada pela TV")
            length = length or ((b and 0x7F) shl shift)
            if (b and 0x80 == 0) break
            shift += 7
        }
        val buffer = ByteArray(length)
        inp.readFully(buffer)
        return buffer
    }

    private fun varintBytes(value: Int): ByteArray {
        val out = ByteArrayOutputStream()
        var v = value
        while (v and 0x7F.inv() != 0) {
            out.write((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        out.write(v)
        return out.toByteArray()
    }

    private fun friendly(e: Throwable): Exception = when (e) {
        is PairingException -> e
        is SocketTimeoutException -> PairingException("A TV não respondeu. Ela está ligada?")
        is ConnectException, is NoRouteToHostException ->
            PairingException("Não foi possível conectar. A TV está ligada e na mesma rede Wi-Fi?")
        is SSLException ->
            PairingException("Falha na conexão segura. Pode ser necessário parear de novo.")
        else -> PairingException(e.message ?: "Erro desconhecido")
    }
}