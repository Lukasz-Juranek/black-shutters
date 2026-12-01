package com.lj.blackshutters

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Minimal MQTT 3.1.1 client: connect with user/password, subscribe and publish at QoS 0, keep-alive.
 * That's all the app needs on a local network, so no library is pulled in.
 * [run] blocks, delivering messages to [onMessage] until the connection drops or [close] is called.
 */
class Mqtt(
    private val host: String,
    private val port: Int,
    private val user: String,
    private val password: String,
    private val clientId: String,
) {
    private var socket: Socket? = null
    private var out: OutputStream? = null
    private val writeLock = Any()

    @Volatile var closed = false
        private set

    /** Connects and returns once CONNACK says yes; throws with a readable message otherwise. */
    fun connect(timeoutMs: Int = 5000) {
        val s = Socket()
        s.tcpNoDelay = true
        s.connect(InetSocketAddress(host, port), timeoutMs)
        s.soTimeout = (KEEPALIVE + 15) * 1000
        socket = s
        out = s.getOutputStream()

        val body = ByteArrayOutputStream()
        body.str("MQTT")
        body.write(4) // protocol level 3.1.1
        var flags = 0x02 // clean session
        if (user.isNotEmpty()) flags = flags or 0x80
        if (password.isNotEmpty()) flags = flags or 0x40
        body.write(flags)
        body.write(KEEPALIVE shr 8); body.write(KEEPALIVE and 0xFF)
        body.str(clientId)
        if (user.isNotEmpty()) body.str(user)
        if (password.isNotEmpty()) body.str(password)
        send(0x10, body.toByteArray())

        val input = DataInputStream(s.getInputStream().buffered())
        this.input = input
        val (type, packet) = read(input)
        if (type != 2 || packet.size < 2) throw IOException("Unexpected reply from server")
        when (packet[1].toInt()) {
            0 -> {}
            4, 5 -> throw IOException("Wrong MQTT user or password")
            else -> throw IOException("Server refused connection (code ${packet[1]})")
        }
    }

    private var input: DataInputStream? = null
    private var nextId = 1

    fun subscribe(vararg topics: String) {
        val body = ByteArrayOutputStream()
        val id = nextId++
        body.write(id shr 8); body.write(id and 0xFF)
        for (t in topics) {
            body.str(t)
            body.write(0) // QoS 0
        }
        send(0x82, body.toByteArray())
    }

    fun publish(topic: String, payload: String, retain: Boolean = false) {
        val body = ByteArrayOutputStream()
        body.str(topic)
        body.write(payload.toByteArray(Charsets.UTF_8))
        send(0x30 or (if (retain) 1 else 0), body.toByteArray())
    }

    /** Reads until the connection ends. Pings are sent from a helper thread. */
    fun run(onMessage: (String, String) -> Unit) {
        val input = input ?: throw IOException("Not connected")
        val pinger = Thread {
            try {
                while (!closed) {
                    Thread.sleep(KEEPALIVE * 1000L / 2)
                    send(0xC0, ByteArray(0))
                }
            } catch (_: Exception) {
            }
        }.apply { isDaemon = true; start() }
        try {
            while (!closed) {
                val (type, packet) = read(input)
                if (type == 3) {
                    val tlen = ((packet[0].toInt() and 0xFF) shl 8) or (packet[1].toInt() and 0xFF)
                    val topic = String(packet, 2, tlen, Charsets.UTF_8)
                    // QoS 0 subscriptions, so no packet id follows the topic.
                    val payload = String(packet, 2 + tlen, packet.size - 2 - tlen, Charsets.UTF_8)
                    onMessage(topic, payload)
                }
            }
        } finally {
            pinger.interrupt()
            close()
        }
    }

    fun close() {
        if (closed) return
        closed = true
        try {
            synchronized(writeLock) { out?.write(byteArrayOf(0xE0.toByte(), 0)) }
        } catch (_: Exception) {
        }
        try { socket?.close() } catch (_: Exception) {}
    }

    private fun send(header: Int, body: ByteArray) {
        val packet = ByteArrayOutputStream(body.size + 5)
        packet.write(header)
        var len = body.size
        do {
            var b = len % 128
            len /= 128
            if (len > 0) b = b or 0x80
            packet.write(b)
        } while (len > 0)
        packet.write(body)
        synchronized(writeLock) {
            val o = out ?: throw IOException("Not connected")
            o.write(packet.toByteArray())
            o.flush()
        }
    }

    private fun read(input: DataInputStream): Pair<Int, ByteArray> {
        val header = input.read()
        if (header < 0) throw EOFException("Connection closed")
        var len = 0
        var mul = 1
        while (true) {
            val b = input.readUnsignedByte()
            len += (b and 0x7F) * mul
            if (b and 0x80 == 0) break
            mul *= 128
            if (mul > 128 * 128 * 128) throw IOException("Bad packet length")
        }
        val buf = ByteArray(len)
        input.readFully(buf)
        return (header shr 4) to buf
    }

    private fun ByteArrayOutputStream.str(s: String) {
        val b = s.toByteArray(Charsets.UTF_8)
        write(b.size shr 8); write(b.size and 0xFF); write(b)
    }

    private companion object {
        const val KEEPALIVE = 30
    }
}
