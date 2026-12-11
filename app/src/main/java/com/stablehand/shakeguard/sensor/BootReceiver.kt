package com.stablehand.shakeguard.sensor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 最后一道保险：万一在关闭传感器期间进程被系统杀掉，开机会自动复位。
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED -> SensorShutter.restoreIfArmed(context)
        }
    }
}
