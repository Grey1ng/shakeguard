package com.stablehand.shakeguard.config

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 全部可调项。故意做得很少：参数之间互相耦合，暴露太多只会让用户把自己调成
 * 「什么都不点」或「乱点」。
 */
data class GuardConfig(
    val enabled: Boolean = true,
    /** 开屏窗口时长：应用切到前台后允许动手的时间。 */
    val windowMillis: Long = 4_000L,
    /** 增强模式：窗口内瞬时关闭传感器（需要一次性 ADB 授权）。 */
    val shutterEnabled: Boolean = false,
    /** 误触回退：被摇进落地页时自动退回。 */
    val fallbackEnabled: Boolean = true,
    /** 详细日志：把候选节点得分打到 logcat，用于适配新广告形态。 */
    val verbose: Boolean = false,
) {
    companion object {
        val WINDOW_OPTIONS = listOf(2_000L, 4_000L, 8_000L)
    }
}

class ConfigRepository private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(load())
    val config: StateFlow<GuardConfig> = _config.asStateFlow()

    val current: GuardConfig get() = _config.value

    private fun load() = GuardConfig(
        enabled = prefs.getBoolean(KEY_ENABLED, true),
        windowMillis = prefs.getLong(KEY_WINDOW, 4_000L),
        shutterEnabled = prefs.getBoolean(KEY_SHUTTER, false),
        fallbackEnabled = prefs.getBoolean(KEY_FALLBACK, true),
        verbose = prefs.getBoolean(KEY_VERBOSE, false),
    )

    fun update(transform: (GuardConfig) -> GuardConfig) {
        val next = transform(_config.value)
        _config.value = next
        prefs.edit()
            .putBoolean(KEY_ENABLED, next.enabled)
            .putLong(KEY_WINDOW, next.windowMillis)
            .putBoolean(KEY_SHUTTER, next.shutterEnabled)
            .putBoolean(KEY_FALLBACK, next.fallbackEnabled)
            .putBoolean(KEY_VERBOSE, next.verbose)
            .apply()
    }

    companion object {
        private const val PREFS = "guard_config"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_WINDOW = "window_millis"
        private const val KEY_SHUTTER = "shutter_enabled"
        private const val KEY_FALLBACK = "fallback_enabled"
        private const val KEY_VERBOSE = "verbose"

        @Volatile
        private var instance: ConfigRepository? = null

        fun get(context: Context): ConfigRepository =
            instance ?: synchronized(this) {
                instance ?: ConfigRepository(context).also { instance = it }
            }
    }
}
