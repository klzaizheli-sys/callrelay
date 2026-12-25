package com.kongl.callrelay.core

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 手机端：来电监听服务 -> 转发服务 的事件总线 */
object RelayBus {
    private val _events = MutableSharedFlow<RelayEvent>(
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events = _events.asSharedFlow()

    var phoneRunning by mutableStateOf(false)
    val phoneLogs = mutableStateListOf<String>()

    fun emit(event: RelayEvent) {
        _events.tryEmit(event)
    }

    fun log(message: String) {
        Handler(Looper.getMainLooper()).post {
            phoneLogs.add(0, "${now()}  $message")
            if (phoneLogs.size > 40) phoneLogs.removeAt(phoneLogs.lastIndex)
        }
    }
}

/** 平板端：接收服务 -> 提醒页 的状态 */
object TabletState {
    private val _currentCall = MutableStateFlow<RelayEvent?>(null)
    val currentCall: StateFlow<RelayEvent?> = _currentCall

    var running by mutableStateOf(false)
    val logs = mutableStateListOf<String>()

    fun setCall(event: RelayEvent?) {
        _currentCall.tryEmit(event)
    }

    fun log(message: String) {
        Handler(Looper.getMainLooper()).post {
            logs.add(0, "${now()}  $message")
            if (logs.size > 40) logs.removeAt(logs.lastIndex)
        }
    }
}

private fun now(): String =
    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
