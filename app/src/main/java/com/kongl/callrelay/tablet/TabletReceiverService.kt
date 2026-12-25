package com.kongl.callrelay.tablet

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.kongl.callrelay.core.Channels
import com.kongl.callrelay.R
import com.kongl.callrelay.core.Prefs
import com.kongl.callrelay.core.Protocol
import com.kongl.callrelay.core.TabletState
import com.kongl.callrelay.core.RelayEvent
import com.kongl.callrelay.core.RelayEventType
import com.kongl.callrelay.net.LanDiscovery
import fi.iki.elonen.NanoHTTPD
import org.json.JSONObject

/** 平板端前台服务：局域网 HTTP 接收 + UDP 设备发现应答 */
class TabletReceiverService : Service() {

    companion object {
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, TabletReceiverService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TabletReceiverService::class.java))
        }
    }

    private var httpServer: EventServer? = null
    private var responder: LanDiscovery.Responder? = null

    override fun onCreate() {
        super.onCreate()
        TabletNotifier.ensureChannels(this)
        startForeground(Channels.NOTIF_SERVICE, buildNotification())
        TabletState.running = true
        startServers()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        TabletState.running = false
        TabletState.setCall(null)
        TabletNotifier.cancel(this)
        responder?.stop()
        responder = null
        httpServer?.stop()
        httpServer = null
        TabletState.log("接收服务已停止")
        super.onDestroy()
    }

    private fun startServers() {
        val port = Prefs.tabletPort(this)
        try {
            val server = EventServer(port)
            server.start()
            httpServer = server
            responder = LanDiscovery.Responder(port, Prefs.deviceName())
            TabletState.log("接收服务已启动，端口 $port，配对码 ${Prefs.tabletToken(this)}")
        } catch (ex: Exception) {
            TabletState.log("服务启动失败：${ex.message ?: ex.javaClass.simpleName}")
            stopSelf()
        }
    }

    private fun handleEvent(event: RelayEvent) {
        when (event.type) {
            RelayEventType.INCOMING -> {
                TabletState.setCall(event)
                TabletState.log("收到来电：${event.contactName.ifBlank { event.number.ifBlank { "未知号码" } }}")
                TabletNotifier.notifyIncoming(this, event)
            }
            RelayEventType.ENDED -> {
                TabletState.setCall(null)
                TabletNotifier.cancel(this)
                TabletState.log("手机端通话已结束，提醒已关闭")
            }
        }
    }

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, Channels.SERVICE)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle("来电接力 · 平板端")
            .setContentText("正在接收手机来电提醒")
            .setOngoing(true)
            .build()

    private inner class EventServer(port: Int) : NanoHTTPD(port) {
        override fun serve(session: IHTTPSession): Response {
            if (session.method != Method.POST || session.uri != Protocol.PATH_EVENT) {
                return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "not found")
            }
            val providedToken = session.headers.entries
                .firstOrNull { it.key.equals(Protocol.HEADER_TOKEN, ignoreCase = true) }
                ?.value
            if (providedToken != Prefs.tabletToken(this@TabletReceiverService)) {
                TabletState.log("拒绝一次配对码不匹配的请求")
                return newFixedLengthResponse(Response.Status.UNAUTHORIZED, MIME_PLAINTEXT, "bad token")
            }
            val files = HashMap<String, String>()
            return try {
                session.parseBody(files)
                val body = files["postData"].orEmpty()
                val json = JSONObject(body)
                val type = when (json.optString("type")) {
                    RelayEventType.INCOMING.name -> RelayEventType.INCOMING
                    RelayEventType.ENDED.name -> RelayEventType.ENDED
                    else -> return newFixedLengthResponse(Response.Status.BAD_REQUEST, MIME_PLAINTEXT, "bad type")
                }
                val event = RelayEvent(
                    type = type,
                    number = json.optString("number"),
                    contactName = json.optString("name"),
                    sourceLabel = json.optString("source"),
                    timestamp = json.optLong("ts", System.currentTimeMillis())
                )
                handleEvent(event)
                newFixedLengthResponse(Response.Status.OK, "application/json", """{"ok":true}""")
            } catch (ex: Exception) {
                TabletState.log("收到无效请求：${ex.message}")
                newFixedLengthResponse(Response.Status.BAD_REQUEST, MIME_PLAINTEXT, "bad request")
            }
        }
    }
}
