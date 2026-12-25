package com.kongl.callrelay.core

/** 事件类型：来电开始 / 通话结束 */
enum class RelayEventType { INCOMING, ENDED }

data class RelayEvent(
    val type: RelayEventType,
    val number: String = "",
    val contactName: String = "",
    val sourceLabel: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class DeviceInfo(
    val name: String,
    val ip: String,
    val port: Int
)

object Protocol {
    const val DISCOVER_PREFIX = "CALLRELAY_DISCOVER"
    const val DISCOVER_PORT = 48899
    const val DEFAULT_HTTP_PORT = 48765
    const val HEADER_TOKEN = "X-Relay-Token"
    const val PATH_EVENT = "/event"
}

object Channels {
    const val SERVICE = "callrelay_service"
    const val INCOMING = "callrelay_incoming"
    const val NOTIF_SERVICE = 1001
    const val NOTIF_INCOMING = 1002
}
