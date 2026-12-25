package com.kongl.callrelay.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
@Composable
fun RoleSelectScreen(onSelected: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("来电接力", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(10.dp))
        Text("vivo 手机来电，在华为平板上提醒", fontSize = 16.sp, color = Color(0xFF5B6B85))
        Spacer(Modifier.height(12.dp))
        Text("同一 WiFi 下工作，无需换号，不转接通话音频", fontSize = 13.sp, color = Color(0xFF8593AB))
        Spacer(Modifier.height(36.dp))

        RoleCard(
            title = "我是 vivo 手机",
            subtitle = "发送端 · 监听来电并推送到平板",
            tag = "手机安装并选择此项",
            accent = Color(0xFF1668FF)
        ) { onSelected("phone") }

        Spacer(Modifier.height(16.dp))

        RoleCard(
            title = "我是华为平板",
            subtitle = "接收端 · 全屏响铃提醒来电人",
            tag = "平板安装并选择此项",
            accent = Color(0xFF0F9D8A)
        ) { onSelected("tablet") }

        Spacer(Modifier.height(24.dp))
        Text(
            "同一安装包可在两台设备上都安装，分别选择角色即可。",
            fontSize = 12.sp,
            color = Color(0xFF8593AB),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun RoleCard(
    title: String,
    subtitle: String,
    tag: String,
    accent: Color,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text(tag, fontSize = 12.sp, color = accent, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, fontSize = 14.sp, color = Color(0xFF5B6B85))
        }
    }
}

fun isListenerEnabled(context: android.content.Context): Boolean {
    val enabled = androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(context)
    return enabled.contains(context.packageName)
}
