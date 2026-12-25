package com.kongl.callrelay.core

import android.content.Context
import android.os.Build
import kotlin.random.Random

object Prefs {
    private const val FILE = "callrelay"
    private fun sp(c: Context) = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** "phone" | "tablet" | "" */
    fun role(c: Context): String = sp(c).getString("role", "") ?: ""
    fun setRole(c: Context, role: String) {
        sp(c).edit().putString("role", role).apply()
    }

    fun targetIp(c: Context): String = sp(c).getString("target_ip", "") ?: ""
    fun targetPort(c: Context): Int = sp(c).getInt("target_port", Protocol.DEFAULT_HTTP_PORT)
    fun setTarget(c: Context, ip: String, port: Int) {
        sp(c).edit().putString("target_ip", ip.trim()).putInt("target_port", port).apply()
    }

    /** 手机端保存的配对码（需与平板端一致） */
    fun token(c: Context): String = sp(c).getString("token", "") ?: ""
    fun setToken(c: Context, token: String) {
        sp(c).edit().putString("token", token.trim()).apply()
    }

    fun tabletPort(c: Context): Int = sp(c).getInt("tablet_port", Protocol.DEFAULT_HTTP_PORT)

    /** 平板端首次运行生成 6 位配对码并持久化 */
    fun tabletToken(c: Context): String {
        val s = sp(c)
        var t = s.getString("tablet_token", null)
        if (t.isNullOrBlank()) {
            t = (100000 + Random.nextInt(900000)).toString()
            s.edit().putString("tablet_token", t).apply()
        }
        return t
    }

    fun deviceName(): String = "${Build.MANUFACTURER} ${Build.MODEL}"
}
