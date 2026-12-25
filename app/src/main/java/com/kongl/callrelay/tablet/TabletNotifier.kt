package com.kongl.callrelay.tablet

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.kongl.callrelay.R
import com.kongl.callrelay.core.Channels
import com.kongl.callrelay.core.RelayBus
import com.kongl.callrelay.core.RelayEvent

/** 平板端来电提醒：高优先级通知 + 全屏意图 + 铃声振动 */
object TabletNotifier {

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(Channels.SERVICE) == null) {
            manager.createNotificationChannel(
                NotificationChannel(Channels.SERVICE, "后台服务", NotificationManager.IMPORTANCE_LOW)
            )
        }
        if (manager.getNotificationChannel(Channels.INCOMING) == null) {
            val channel = NotificationChannel(
                Channels.INCOMING,
                "来电提醒",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "vivo 手机来电转发提醒"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 900, 400, 900)
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE), attrs)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun notifyIncoming(context: Context, event: RelayEvent) {
        ensureChannels(context)
        val intent = Intent(context, IncomingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("number", event.number)
            putExtra("name", event.contactName)
            putExtra("ts", event.timestamp)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val fullScreenIntent = PendingIntent.getActivity(context, Channels.NOTIF_INCOMING, intent, flags)

        val caller = when {
            event.contactName.isNotBlank() && event.number.isNotBlank() -> "${event.contactName}  ${event.number}"
            event.contactName.isNotBlank() -> event.contactName
            event.number.isNotBlank() -> event.number
            else -> "未知号码"
        }

        val notification = NotificationCompat.Builder(context, Channels.INCOMING)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle("$caller 来电")
            .setContentText("来自 vivo 手机的来电提醒")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenIntent, true)
            .setContentIntent(fullScreenIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(Channels.NOTIF_INCOMING, notification)
        }.onFailure {
            RelayBus.log("通知发送失败，请检查通知权限: ${it.message}")
        }

        // 部分 ROM 允许前台服务直接拉起提醒页，失败时由全屏通知兜底
        runCatching { context.startActivity(intent) }
    }

    fun cancel(context: Context) {
        // 取消通知即可停止渠道铃声与振动
        NotificationManagerCompat.from(context).cancel(Channels.NOTIF_INCOMING)
    }
}
