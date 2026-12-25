package com.kongl.callrelay.phone

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.kongl.callrelay.core.RelayBus
import com.kongl.callrelay.core.RelayEvent
import com.kongl.callrelay.core.RelayEventType

/**
 * 通过系统「通知使用权」捕获来电通知，不读取通话音频，也不接管拨号。
 * 兼容 vivo (OriginOS) 原生拨号器的来电通知；若机型通知内容格式不同，
 * 可把实际通知标题/内容补充到 DIALER_PACKAGES 或调整识别词。
 */
class IncomingCallListener : NotificationListenerService() {

    companion object {
        private val DIALER_PACKAGES = setOf(
            "com.android.dialer",
            "com.vivo.dialer",
            "com.vivo.contacts",
            "com.iqoo.dialer",
            "com.google.android.dialer",
            "com.android.contacts"
        )
        private val PHONE_REGEX = Regex("\\+?\\d[\\d\\-\\s]{4,}\\d")
        private val END_WORDS = listOf("未接", "已拒接", "已挂断", "已取消", "通话结束", "missed", "declined")
    }

    /** 当前是否有一次已上报的通话，避免通知刷新造成重复提醒 */
    private var active: Boolean = false
    private var activePackage: String = ""

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val notification = sbn.notification ?: return
        if (sbn.packageName == packageName) return

        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val allText = "$title $text $bigText"

        val extraNumber = extras.getString("android.telecom.extra.INCOMING_CALL_ADDRESS")
            ?: extras.getString("android.intent.extra.PHONE_NUMBER")
            ?: extras.getString("android.telecom.extra.CALL_BACK_NUMBER")

        val isCallCategory = notification.category == Notification.CATEGORY_CALL
        val isDialer = sbn.packageName in DIALER_PACKAGES
        val looksLikeCall = allText.contains("来电") ||
            allText.contains("通话中") ||
            allText.contains("正在通话") ||
            allText.contains("incoming call", ignoreCase = true)
        val hasPhone = extraNumber != null || PHONE_REGEX.containsMatchIn(allText)

        if (!isCallCategory && !((isDialer || hasPhone) && looksLikeCall)) return

        if (END_WORDS.any { allText.contains(it, ignoreCase = true) }) {
            finishActive()
            return
        }
        if (active) return

        active = true
        activePackage = sbn.packageName

        val number = extraNumber?.takeIf { it.isNotBlank() } ?: extractNumber(allText)
        val contactName = when {
            number.isNullOrBlank() -> title
            title.isNotBlank() && title != number -> title
            else -> ""
        }.trim()

        RelayBus.emit(
            RelayEvent(
                type = RelayEventType.INCOMING,
                number = number.orEmpty(),
                contactName = contactName,
                sourceLabel = sbn.packageName,
                timestamp = notification.`when`.takeIf { it > 0 } ?: System.currentTimeMillis()
            )
        )
        RelayBus.log("捕获来电: ${contactName.ifBlank { number ?: "未知号码" }}")
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (active && sbn.packageName == activePackage) {
            finishActive()
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        requestRebind(android.content.ComponentName(this, IncomingCallListener::class.java))
    }

    private fun finishActive() {
        if (!active) return
        active = false
        activePackage = ""
        RelayBus.emit(RelayEvent(type = RelayEventType.ENDED))
        RelayBus.log("通话结束")
    }

    private fun extractNumber(text: String): String? {
        val match = PHONE_REGEX.find(text) ?: return null
        return match.value.replace(Regex("[\\s\\-]"), "")
    }
}
