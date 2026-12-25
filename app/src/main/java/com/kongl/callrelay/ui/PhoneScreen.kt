package com.kongl.callrelay.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kongl.callrelay.core.DeviceInfo
import com.kongl.callrelay.core.Prefs
import com.kongl.callrelay.core.RelayBus
import com.kongl.callrelay.core.RelayEvent
import com.kongl.callrelay.core.RelayEventType
import com.kongl.callrelay.net.LanDiscovery
import com.kongl.callrelay.phone.PhoneRelayService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PhoneScreen(onSwitchRole: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var listenerEnabled by remember { mutableStateOf(isListenerEnabled(context)) }
    var ip by remember { mutableStateOf(Prefs.targetIp(context)) }
    var port by remember { mutableStateOf(Prefs.targetPort(context).toString()) }
    var token by remember { mutableStateOf(Prefs.token(context)) }
    var devices by remember { mutableStateOf(emptyList<DeviceInfo>()) }
    var scanning by remember { mutableStateOf(false) }
    var tip by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                listenerEnabled = isListenerEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp)
    ) {
        Text("vivo 手机 · 发送端", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text("检测到来电后，通过同一 WiFi 推送到华为平板", fontSize = 13.sp, color = Color(0xFF5B6B85))
        Spacer(Modifier.height(18.dp))

        SectionCard("1. 通知使用权") {
            StatusLine("来电监听权限", if (listenerEnabled) "已开启" else "未开启", listenerEnabled)
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } },
                modifier = Modifier.fillMaxWidth()
            ) { Text("去开启通知使用权（找到「来电接力」并允许）") }
            Spacer(Modifier.height(6.dp))
            Text(
                "vivo 额外设置：i管家 → 自启动管理允许本应用；电池 → 后台高耗电允许；多任务界面锁定后台。",
                fontSize = 12.sp, color = Color(0xFF8593AB)
            )
        }
        Spacer(Modifier.height(14.dp))

        SectionCard("2. 连接华为平板") {
            OutlinedButton(
                onClick = {
                    scanning = true
                    tip = "正在扫描同一 WiFi 下的平板…"
                    scope.launch {
                        val found = withContext(Dispatchers.IO) { LanDiscovery.findDevices() }
                        devices = found
                        scanning = false
                        tip = if (found.isEmpty()) "未发现设备，可手动填写平板 IP（开启 AP 隔离的网络需手动）" else "发现 ${found.size} 台设备，点击选择"
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !scanning
            ) { Text(if (scanning) "扫描中…" else "扫描局域网平板") }
            devices.forEach { device ->
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        ip = device.ip
                        port = device.port.toString()
                        Prefs.setTarget(context, device.ip, device.port)
                        tip = "已选择 ${device.name} (${device.ip})"
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("${device.name}  ·  ${device.ip}:${device.port}") }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = ip,
                onValueChange = { ip = it },
                label = { Text("平板 IP（在平板端可查看）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = port,
                    onValueChange = { port = it },
                    label = { Text("端口") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("平板显示的配对码") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val p = port.toIntOrNull()
                    if (ip.isBlank() || p == null || token.isBlank()) {
                        tip = "请填写平板 IP、端口和 6 位配对码"
                    } else {
                        Prefs.setTarget(context, ip, p)
                        Prefs.setToken(context, token)
                        tip = "已保存连接配置"
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("保存连接配置") }
            if (tip.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(tip, fontSize = 12.sp, color = Color(0xFF1668FF))
            }
        }
        Spacer(Modifier.height(14.dp))

        SectionCard("3. 转发服务") {
            StatusLine("转发服务", if (RelayBus.phoneRunning) "运行中" else "未运行", RelayBus.phoneRunning)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { PhoneRelayService.start(context) },
                    modifier = Modifier.weight(1f)
                ) { Text("启动转发") }
                OutlinedButton(
                    onClick = { PhoneRelayService.stop(context) },
                    modifier = Modifier.weight(1f)
                ) { Text("停止") }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    if (!RelayBus.phoneRunning) {
                        tip = "请先启动转发服务"
                        return@OutlinedButton
                    }
                    tip = "已发送测试来电，请查看平板"
                    scope.launch {
                        RelayBus.emit(RelayEvent(RelayEventType.INCOMING, "10086", "测试来电", "test"))
                        delay(3000)
                        RelayBus.emit(RelayEvent(RelayEventType.ENDED))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("发送测试提醒") }
        }
        Spacer(Modifier.height(14.dp))

        SectionCard("运行日志") {
            if (RelayBus.phoneLogs.isEmpty()) {
                Text("暂无日志", fontSize = 13.sp, color = Color(0xFF8593AB))
            } else {
                RelayBus.phoneLogs.take(12).forEach {
                    Text(it, fontSize = 12.sp, color = Color(0xFF3B4A66))
                    Spacer(Modifier.height(3.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = onSwitchRole, modifier = Modifier.fillMaxWidth()) { Text("切换为平板端") }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun StatusLine(label: String, value: String, ok: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$label：", fontSize = 14.sp, color = Color(0xFF5B6B85))
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (ok) Color(0xFF0F9D8A) else Color(0xFFD93025))
    }
}
