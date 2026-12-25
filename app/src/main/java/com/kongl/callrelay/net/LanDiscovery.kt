package com.kongl.callrelay.net

import com.kongl.callrelay.core.DeviceInfo
import com.kongl.callrelay.core.Protocol
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException

/**
 * 局域网设备发现：手机端 UDP 广播，平板端应答 IP 与端口。
 * 若路由器开启 AP 隔离导致发现失败，可在手机端手动填写平板 IP。
 */
object LanDiscovery {

    fun findDevices(timeoutMs: Int = 2400): List<DeviceInfo> {
        val result = LinkedHashMap<String, DeviceInfo>()
        val socket = DatagramSocket()
        socket.broadcast = true
        socket.soTimeout = 350
        val payload = Protocol.DISCOVER_PREFIX.toByteArray(Charsets.UTF_8)
        val broadcast = InetAddress.getByName("255.255.255.255")
        val deadline = System.currentTimeMillis() + timeoutMs
        var lastSent = 0L
        try {
            while (System.currentTimeMillis() < deadline) {
                if (System.currentTimeMillis() - lastSent >= 600L) {
                    try {
                        socket.send(DatagramPacket(payload, payload.size, broadcast, Protocol.DISCOVER_PORT))
                    } catch (_: Exception) {
                        // 部分网络禁止广播，忽略并继续等待应答
                    }
                    lastSent = System.currentTimeMillis()
                }
                val buf = ByteArray(512)
                val packet = DatagramPacket(buf, buf.size)
                try {
                    socket.receive(packet)
                } catch (_: SocketTimeoutException) {
                    continue
                } catch (_: Exception) {
                    break
                }
                val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
                try {
                    val json = JSONObject(text)
                    val ip = packet.address.hostAddress ?: continue
                    val port = json.optInt("port", Protocol.DEFAULT_HTTP_PORT)
                    result[ip] = DeviceInfo(
                        name = json.optString("name", "平板"),
                        ip = ip,
                        port = port
                    )
                } catch (_: Exception) {
                    // 丢弃非本协议报文
                }
            }
        } finally {
            socket.close()
        }
        return result.values.toList()
    }

    class Responder(private val port: Int, private val name: String) {
        private val socket = DatagramSocket(null).apply {
            reuseAddress = true
            bind(InetSocketAddress(Protocol.DISCOVER_PORT))
        }
        @Volatile
        private var running = true
        private val worker = Thread({
            val buf = ByteArray(256)
            while (running) {
                try {
                    val packet = DatagramPacket(buf, buf.size)
                    socket.receive(packet)
                    val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    if (text.startsWith(Protocol.DISCOVER_PREFIX)) {
                        val reply = JSONObject()
                            .put("name", name)
                            .put("port", port)
                            .toString()
                            .toByteArray(Charsets.UTF_8)
                        socket.send(DatagramPacket(reply, reply.size, packet.address, packet.port))
                    }
                } catch (_: Exception) {
                    if (!running) break
                }
            }
        }, "callrelay-udp-responder").apply { isDaemon = true }

        init {
            worker.start()
        }

        fun stop() {
            running = false
            try {
                socket.close()
            } catch (_: Exception) {
            }
        }
    }
}
