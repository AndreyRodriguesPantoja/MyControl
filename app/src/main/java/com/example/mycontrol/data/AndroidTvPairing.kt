package com.example.mycontrol.data

import android.annotation.SuppressLint
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.math.BigInteger
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLException
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager

class PairingException(message: String) : Exception(message)

class AndroidTvPairing : PairingRepository {

    private companion object {
        const val TAG = "MyControl"
        const val PAIRING_PORT = 6467
        const val PROTOCOL_VERSION = 2L
        const val STATUS_OK = 200L
        const val ENCODING_HEX = 3L
        const val SYMBOL_LENGTH = 6L
        const val ROLE_INPUT = 1L
    }

    private var socket: SSLSocket? = null
    private var input: DataInputStream? = null
    private var output: OutputStream? = null
    private var serverKey: RSAPublicKey? = null

    // A TV usa certificado autoassinado; a segurança vem da verificação do PIN
    // (o hash do PIN inclui as chaves públicas dos dois lados).
    @SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
    private val trustAll = object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
        override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
    }

    override suspend fun startPairing(ip: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            close()

            val context = SSLContext.getInstance("TLSv1.2")
            context.init(ClientIdentity.keyManagers(), arrayOf(trustAll), null)

            val sock = context.socketFactory.createSocket() as SSLSocket
            socket = sock
            sock.connect(InetSocketAddress(ip, PAIRING_PORT), 5000)
            sock.soTimeout = 10000
            sock.startHandshake()
            Log.d(TAG, "TLS conectado na TV $ip")

            serverKey = (sock.session.peerCertificates[0] as X509Certificate).publicKey as RSAPublicKey
            input = DataInputStream(sock.inputStream)
            output = sock.outputStream

            // 1) Pedido de pareamento
            send(10, ProtoWriter().string(1, "androidtvremote2").string(2, "MyControl"))
            readExpectOk("PairingRequestAck")

            // 2) Opções: código hexadecimal de 6 caracteres, nós somos o "INPUT"
            val encoding = ProtoWriter().varint(1, ENCODING_HEX).varint(2, SYMBOL_LENGTH)
            send(20, ProtoWriter().message(1, encoding).varint(3, ROLE_INPUT))
            readExpectOk("Options da TV")

            // 3) Configuração: depois dela a TV mostra o PIN
            send(30, ProtoWriter().message(1, encoding).varint(2, ROLE_INPUT))
            readExpectOk("ConfigurationAck")
            Log.d(TAG, "Aguardando PIN na TV")
            Unit
        }.recoverCatching {
            Log.e(TAG, "Falha em startPairing", it)
            close()
            throw friendly(it)
        }
    }

    override suspend fun submitPin(pin: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val code = pin.uppercase()
            val hash = computeSecret(code)

            // O primeiro byte do PIN é um checksum do hash
            if ((hash[0].toInt() and 0xFF) != code.substring(0, 2).toInt(16)) {
                throw PairingException("PIN incorreto")
            }

            send(40, ProtoWriter().bytes(1, hash))
            readExpectOk("PairingSecretAck")
            Log.d(TAG, "Pareamento concluído")
            close()
        }.recoverCatching {
            Log.e(TAG, "Falha em submitPin", it)
            close()
            throw friendly(it)
        }
    }

    // ---------- Protocolo ----------

    private fun computeSecret(code: String): ByteArray {
        val client = ClientIdentity.publicKey()
        val server = serverKey ?: throw PairingException("Sessão de pareamento não iniciada")

        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(client.modulus.toUnsignedBytes())
        digest.update(client.publicExponent.toUnsignedBytes())
        digest.update(server.modulus.toUnsignedBytes())
        digest.update(server.publicExponent.toUnsignedBytes())
        digest.update(hexToBytes(code.substring(2)))
        return digest.digest()
    }

    private fun send(bodyField: Int, body: ProtoWriter) {
        val message = ProtoWriter()
            .varint(1, PROTOCOL_VERSION)
            .varint(2, STATUS_OK)
            .message(bodyField, body)
            .toByteArray()

        val out = output ?: throw PairingException("Sem conexão com a TV")
        out.write(varintBytes(message.size))
        out.write(message)
        out.flush()
    }

    private fun readExpectOk(step: String) {
        val inp = input ?: throw PairingException("Sem conexão com a TV")
        val length = readVarint(inp)
        val buffer = ByteArray(length)
        inp.readFully(buffer)

        val fields = ProtoReader.parse(buffer)
        val status = fields[2]?.firstOrNull() as? Long ?: -1L
        Log.d(TAG, "$step: status=$status campos=${fields.keys}")

        when (status) {
            STATUS_OK -> Unit
            402L -> throw PairingException("PIN incorreto")
            else -> throw PairingException("A TV recusou o pareamento (status $status em $step)")
        }
    }

    // ---------- Utilidades ----------

    private fun readVarint(stream: InputStream): Int {
        var result = 0
        var shift = 0
        while (true) {
            val b = stream.read()
            if (b < 0) throw IOException("Conexão encerrada pela TV")
            result = result or ((b and 0x7F) shl shift)
            if (b and 0x80 == 0) return result
            shift += 7
        }
    }

    private fun varintBytes(value: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        var v = value
        while (v and 0x7F.inv() != 0) {
            out.write((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        out.write(v)
        return out.toByteArray()
    }

    private fun BigInteger.toUnsignedBytes(): ByteArray {
        val bytes = toByteArray()
        return if (bytes.size > 1 && bytes[0] == 0.toByte()) bytes.copyOfRange(1, bytes.size) else bytes
    }

    private fun hexToBytes(hex: String): ByteArray =
        hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun friendly(e: Throwable): Exception = when (e) {
        is PairingException -> e
        is SocketTimeoutException ->
            if (e.message?.contains("connect", ignoreCase = true) == true)
                PairingException("Não foi possível alcançar a TV. Confira o IP e se a TV está ligada na mesma rede.")
            else
                PairingException("A TV conectou, mas não respondeu ao pareamento.")
        is ConnectException, is NoRouteToHostException ->
            PairingException("Não foi possível conectar. A TV está ligada e na mesma rede Wi-Fi?")
        is SSLException ->
            PairingException("Falha na conexão segura com a TV.")
        else -> PairingException(e.message ?: "Erro desconhecido")
    }

    fun close() {
        runCatching { socket?.close() }
        socket = null
        input = null
        output = null
        serverKey = null
    }
}