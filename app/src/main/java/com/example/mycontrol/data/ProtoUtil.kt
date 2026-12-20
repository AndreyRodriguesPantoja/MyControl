package com.example.mycontrol.data

import java.io.ByteArrayOutputStream
import java.io.IOException

class ProtoWriter {
    private val out = ByteArrayOutputStream()

    private fun writeVarint(value: Long) {
        var v = value
        while (v and 0x7FL.inv() != 0L) {
            out.write(((v and 0x7F) or 0x80).toInt())
            v = v ushr 7
        }
        out.write(v.toInt())
    }

    fun varint(field: Int, value: Long): ProtoWriter {
        writeVarint((field.toLong() shl 3) or 0)
        writeVarint(value)
        return this
    }

    fun bytes(field: Int, value: ByteArray): ProtoWriter {
        writeVarint((field.toLong() shl 3) or 2)
        writeVarint(value.size.toLong())
        out.write(value)
        return this
    }

    fun string(field: Int, value: String) = bytes(field, value.toByteArray(Charsets.UTF_8))

    fun message(field: Int, inner: ProtoWriter) = bytes(field, inner.toByteArray())

    fun toByteArray(): ByteArray = out.toByteArray()
}

object ProtoReader {
    /** Lê uma mensagem e devolve campo -> lista de valores (Long para varint, ByteArray para o resto). */
    fun parse(data: ByteArray): Map<Int, List<Any>> {
        val result = mutableMapOf<Int, MutableList<Any>>()
        var pos = 0

        fun readVarint(): Long {
            var r = 0L
            var shift = 0
            while (true) {
                if (pos >= data.size) throw IOException("Mensagem incompleta")
                val b = data[pos++].toInt() and 0xFF
                r = r or ((b and 0x7F).toLong() shl shift)
                if (b and 0x80 == 0) return r
                shift += 7
            }
        }

        while (pos < data.size) {
            val tag = readVarint()
            val field = (tag shr 3).toInt()
            val value: Any = when ((tag and 7).toInt()) {
                0 -> readVarint()
                2 -> {
                    val len = readVarint().toInt()
                    if (pos + len > data.size) throw IOException("Mensagem incompleta")
                    val b = data.copyOfRange(pos, pos + len)
                    pos += len
                    b
                }
                1 -> { pos += 8; 0L }
                5 -> { pos += 4; 0L }
                else -> throw IOException("Formato de mensagem inválido")
            }
            result.getOrPut(field) { mutableListOf() }.add(value)
        }
        return result
    }
}