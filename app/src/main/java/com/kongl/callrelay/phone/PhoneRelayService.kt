package com.kongl.callrelay.phone

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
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
import com.kongl.callrelay.core.RelayBus
import com.kongl.callrelay.core.RelayEvent
import com.kongl.callrelay.core.RelayEventType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** 手机端前台服务：收到来电事件后 POST 到平板接收端 */
class PhoneRelayService : Service() {

    companion object {
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, PhoneRelayService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, PhoneRelayService::class.java))
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        startForeground(Channels.NOTIF_SERVICE, buildNotification("转发服务运行中"))
        RelayBus.phoneRunning = true
        RelayBus.log("转发服务已启动")
        scope.launch {
            RelayBus.events.collect { event -> send(event) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        RelayBus.phoneRunning = false
        RelayBus.log("转发服务已停止")
        scope.cancel()
        super.onDestroy()
    }

    private fun send(event: RelayEvent) {
        val ip = Prefs.targetIp(this)
        val port = Prefs.targetPort(this)
        val token = Prefs.token(this)
        if (ip.isBlank()) {
            RelayBus.log("未配置平板地址，请先扫描或手动填写")
            return
        }

        val body = JSONObject()
            .put("type", event.type.name)
            .put("number", event.number)
            .put("name", event.contactName)
            .put("source", event.sourceLabel)
            .put("ts", event.timestamp)
            .toString()

        var connection: HttpURLConnection? = null
        try {
            connection = (URL("http://$ip:$port${Protocol.PATH_EVENT}").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 2500
                readTimeout = 2500
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty(Protocol.HEADER_TOKEN, token)
            }
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val label = if (event.type == RelayEventType.INCOMING) "来电" else "挂断"
            if (code == 200) {
                RelayBus.log("已推送$label 到 $ip:$port")
            } else {
                RelayBus.log("推送失败 HTTP $code（检查配对码与平板服务）")
            }
        } catch (ex: Exception) {
            RelayBus.log("推送失败: ${ex.message ?: ex.javaClass.simpleName}")
        } finally {
            connection?.disconnect()
        }
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(Channels.SERVICE) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    Channels.SERVICE,
                    "后台服务",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
    }

    private fun buildNotification(text: String): Notification =
        NotificationCompat.Builder(this, Channels.SERVICE)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle("来电接力 · 手机端")
            .setContentText(text)
            .setOngoing(true)
            .build()
}
