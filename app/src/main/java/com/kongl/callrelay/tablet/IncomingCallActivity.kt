package com.kongl.callrelay.tablet

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kongl.callrelay.core.RelayEvent
import com.kongl.callrelay.core.TabletState
import com.kongl.callrelay.ui.RelayTheme

/** 平板端全屏来电提醒页 */
class IncomingCallActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val initialNumber = intent.getStringExtra("number").orEmpty()
        val initialName = intent.getStringExtra("name").orEmpty()
        val initialTs = intent.getLongExtra("ts", System.currentTimeMillis())
        if (TabletState.currentCall.value == null && (initialName.isNotBlank() || initialNumber.isNotBlank())) {
            TabletState.setCall(RelayEvent(
                type = com.kongl.callrelay.core.RelayEventType.INCOMING,
                number = initialNumber,
                contactName = initialName,
                timestamp = initialTs
            ))
        }

        setContent {
            val call by TabletState.currentCall.collectAsState()
            RelayTheme {
                if (call == null) {
                    LaunchedEffect(Unit) { finish() }
                } else {
                    IncomingCallScreen(call!!, onDismiss = { dismiss(this) })
                }
            }
        }
    }

    override fun onDestroy() {
        // 若服务未主动结束通话，用户离开页面时仅停止提醒，不改写来电状态
        super.onDestroy()
    }

    private fun dismiss(context: Context) {
        TabletNotifier.cancel(context)
        TabletState.setCall(null)
        finish()
    }
}

@Composable
private fun IncomingCallScreen(event: RelayEvent, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(Unit) {
        haptic.performHapticFeedback(HapticFeedbackType.LONG_PRESS)
    }

    val caller = event.contactName.ifBlank { event.number.ifBlank { "未知号码" } }
    val subtitle = if (event.contactName.isNotBlank() && event.number.isNotBlank()) event.number else "来自 vivo 手机的来电"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0B1F48), Color(0xFF1668FF))))
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("来电提醒", color = Color(0xFFB8D4FF), fontSize = 18.sp)
        Spacer(Modifier.height(24.dp))
        Text(
            text = "电",
            color = Color.White,
            fontSize = 44.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .size(112.dp)
                .clip(CircleShape)
                .background(Color(0x33FFFFFF)),
            textAlign = TextAlign.Center,
            lineHeight = 112.sp
        )
        Spacer(Modifier.height(28.dp))
        Text(caller, color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(subtitle, color = Color(0xFFDCE8FF), fontSize = 20.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(12.dp))
        Text("vivo 手机正在来电，请前往手机接听", color = Color(0xFFB8D4FF), fontSize = 15.sp)
        Spacer(Modifier.height(48.dp))
        Button(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0B1F48))
        ) {
            Text("知道了 · 停止响铃", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(14.dp))
        OutlinedButton(
            onClick = { TabletNotifier.cancel(context) },
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(48.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
        ) {
            Text("仅静音", fontSize = 16.sp)
        }
    }
}
