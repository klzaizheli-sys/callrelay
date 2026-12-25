package com.kongl.callrelay.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kongl.callrelay.core.Prefs
import com.kongl.callrelay.core.RelayEvent
import com.kongl.callrelay.core.RelayEventType
import com.kongl.callrelay.core.TabletState
import com.kongl.callrelay.tablet.TabletNotifier
import com.kongl.callrelay.tablet.TabletReceiverService
import java.net.Inet4Address
import java.net.NetworkInterface

@Composable
fun TabletScreen(onSwitchRole: () -> Unit) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* 结果通过通知设置页与运行日志体现 */ }
    val port = Prefs.tabletPort(context)
    val token = Prefs.tabletToken(context)
    val addresses = remember { localIPv4() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp)
    ) {
        Text("华为平板 · 接收端", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text("收到手机来电后全屏响铃提醒，并显示来电人", fontSize = 13.sp, color = Color(0xFF5B6B85))
        Spacer(Modifier.height(18.dp))

        SectionCard("1. 接收服务") {
            StatusLine("服务状态", if (TabletState.running) "运行中" else "未运行", TabletState.running)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { TabletReceiverService.start(context) }, modifier = Modifier.weight(1f)) {
                    Text("启动接收")
                }
                OutlinedButton(onClick = { TabletReceiverService.stop(context) }, modifier = Modifier.weight(1f)) {
                    Text("停止")
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "平板需连接 WiFi，并保持本应用在前台或允许后台运行；锁屏也可全屏提醒。",
                fontSize = 12.sp, color = Color(0xFF8593AB)
            )
        }
        Spacer(Modifier.height(14.dp))

        SectionCard("2. 手机端连接信息") {
            Text("平板 IP", fontSize = 13.sp, color = Color(0xFF5B6B85))
            if (addresses.isEmpty()) {
                Text("未获取到 WiFi 地址，请检查网络连接", fontSize = 14.sp, color = Color(0xFFD93025))
            } else {
                addresses.forEach { Text(it, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1668FF)) }
            }
            Spacer(Modifier.height(10.dp))
            Text("端口：$port", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("配对码（在手机端输入）", fontSize = 13.sp, color = Color(0xFF5B6B85))
            Spacer(Modifier.height(4.dp))
            Text(token, fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp, color = Color(0xFF0F9D8A))
            Spacer(Modifier.height(6.dp))
            Text("仅同一局域网内生效，配对码不一致的请求会被拒绝。", fontSize = 12.sp, color = Color(0xFF8593AB))
        }
        Spacer(Modifier.height(14.dp))

        SectionCard("3. 通知权限与测试") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                OutlinedButton(
                    onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("开启通知权限") }
                Spacer(Modifier.height(8.dp))
            }
            OutlinedButton(
                onClick = {
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    })
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("系统通知设置（开启全屏通知 / 锁屏通知）") }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val event = RelayEvent(RelayEventType.INCOMING, "10086", "测试来电", "test")
                    TabletState.setCall(event)
                    TabletNotifier.notifyIncoming(context, event)
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("在本机测试来电提醒") }
        }
        Spacer(Modifier.height(14.dp))

        SectionCard("运行日志") {
            if (TabletState.logs.isEmpty()) {
                Text("暂无日志", fontSize = 13.sp, color = Color(0xFF8593AB))
            } else {
                TabletState.logs.take(12).forEach {
                    Text(it, fontSize = 12.sp, color = Color(0xFF3B4A66))
                    Spacer(Modifier.height(3.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = onSwitchRole, modifier = Modifier.fillMaxWidth()) { Text("切换为手机端") }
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

private fun localIPv4(): List<String> = runCatching {
    NetworkInterface.getNetworkInterfaces()
        ?.toList()
        .orEmpty()
        .flatMap { it.inetAddresses.toList() }
        .filter { !it.isLoopbackAddress && it is Inet4Address && it.isSiteLocalAddress }
        .mapNotNull { it.hostAddress }
}.getOrDefault(emptyList())
