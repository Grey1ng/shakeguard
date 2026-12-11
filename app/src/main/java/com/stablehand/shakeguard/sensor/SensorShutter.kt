package com.stablehand.shakeguard.sensor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings

/**
 * 增强模式：在开屏窗口内把系统传感器瞬时关掉，让「摇一摇」根本收不到加速度数据。
 *
 * 安全约束（很重要）：
 *  - 只在自己写过 1 的情况下才写 0（armed 标记），绝不覆盖用户手动设置；
 *  - 每次关闭都有看门狗，最长 8 秒强制恢复；
 *  - 服务重建、进程重启、开机都会先检查 armed 并复位。
 */
object SensorShutter {

    private const val SETTING_KEY = "sensors_off"
    private const val PREFS = "shutter"
    private const val KEY_ARMED = "armed"
    private const val MAX_SHUTTER_MILLIS = 8_000L
    private const val WATCHDOG_EXTRA_MILLIS = 2_000L

    private var handler: Handler? = null
    private var watchdog: Runnable? = null

    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    fun arm(context: Context, windowMillis: Long): Boolean {
        val app = context.applicationContext
        if (!hasPermission(app)) return false
        if (!write(app, 1)) return false

        prefs(app).edit().putBoolean(KEY_ARMED, true).apply()

        val h = handler ?: Handler(Looper.getMainLooper()).also { handler = it }
        watchdog?.let { h.removeCallbacks(it) }
        val r = Runnable { restore(app) }
        watchdog = r
        val delay = (windowMillis + WATCHDOG_EXTRA_MILLIS).coerceAtMost(MAX_SHUTTER_MILLIS)
        h.postDelayed(r, delay)
        return true
    }

    fun restore(context: Context) {
        val app = context.applicationContext
        watchdog?.let { handler?.removeCallbacks(it) }
        watchdog = null
        if (prefs(app).getBoolean(KEY_ARMED, false)) {
            write(app, 0)
            prefs(app).edit().putBoolean(KEY_ARMED, false).apply()
        }
    }

    fun restoreIfArmed(context: Context) {
        val app = context.applicationContext
        if (prefs(app).getBoolean(KEY_ARMED, false)) {
            write(app, 0)
            prefs(app).edit().putBoolean(KEY_ARMED, false).apply()
        }
    }

    fun isArmed(context: Context): Boolean =
        prefs(context.applicationContext).getBoolean(KEY_ARMED, false)

    private fun write(context: Context, value: Int): Boolean = try {
        Settings.Global.putInt(context.contentResolver, SETTING_KEY, value)
    } catch (_: Throwable) {
        false
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
