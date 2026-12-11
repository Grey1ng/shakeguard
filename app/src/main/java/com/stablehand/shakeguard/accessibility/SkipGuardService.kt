package com.stablehand.shakeguard.accessibility

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.stablehand.shakeguard.config.ConfigRepository
import com.stablehand.shakeguard.data.HitLog
import com.stablehand.shakeguard.data.HitRecord
import com.stablehand.shakeguard.data.PackageGuard
import com.stablehand.shakeguard.engine.JumpRule
import com.stablehand.shakeguard.engine.NodeHunter
import com.stablehand.shakeguard.engine.WindowScheduler
import com.stablehand.shakeguard.sensor.SensorShutter

/**
 * 核心服务：前台切换 → 开窗 → 窗口内打分找跳过 → 点击 / 误触回退。
 *
 * 只在窗口内工作，窗口一过立刻静默，所以不需要监听所有事件内容。
 */
class SkipGuardService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private val scheduler = WindowScheduler()

    private lateinit var config: ConfigRepository
    private lateinit var hunter: NodeHunter

    private var foregroundPkg: String? = null
    private var backAttempts = 0
    private var scanPending = false

    /** 刚试过退回、但仍停在前台的应用；本轮窗口内不再对它做任何事。 */
    private var suppressedPkg: String? = null
    private var suppressedUntil = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        config = ConfigRepository.get(this)
        HitLog.init(this)
        hunter = NodeHunter(this)
        // 上一次运行如果没收尾，这里先复位，绝不把传感器留在关闭状态
        SensorShutter.restoreIfArmed(this)
        running = true
        Log.i(TAG, "connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        if (!this::hunter.isInitialized) return

        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return

        val now = SystemClock.uptimeMillis()
        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                if (scheduler.isActive(now)) scheduler.userTouched = true
            }

            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                handleWindowState(pkg, event.className?.toString(), now)
            }

            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                if (scheduler.isActive(now)) scheduleScan()
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        super.onDestroy()
        running = false
        handler.removeCallbacksAndMessages(null)
        SensorShutter.restore(this)
        scheduler.close()
        Log.i(TAG, "destroyed")
    }

    // ---------------------------------------------------------------- 窗口调度

    private fun handleWindowState(pkg: String, activity: String?, now: Long) {
        val cfg = config.current

        if (!cfg.enabled) {
            scheduler.close()
            foregroundPkg = pkg
            return
        }

        // 1) 跨应用跳转：窗口内被摇到另一个应用 → 只对「像广告落地页」的目标按一次返回
        //
        // 这里刻意不做「连按两次」：第三方应用（尤其是浏览器）会把返回键吃在内部，
        // 连按只会把用户的浏览器翻来翻去，并不能真的退回来。按一次，然后收手。
        // 也刻意不「换应用就退」：窗口内用户自己点开的应用不该被弹回去。
        if (cfg.fallbackEnabled &&
            pkg != foregroundPkg &&
            scheduler.pkg != null &&
            pkg != scheduler.pkg &&
            scheduler.canFallback(now) &&
            !scheduler.userTouched &&
            !PackageGuard.isBuiltInExempt(pkg) &&
            !PackageGuard.isExempt(this, pkg) &&
            backAttempts < CROSS_APP_BACK_ATTEMPTS &&
            JumpRule.looksLikeAdJump(pkg, activity)
        ) {
            backAttempts++
            if (performGlobalAction(GLOBAL_ACTION_BACK)) {
                // 无论退没退回去，这个应用在本轮窗口内都不再让工具插手
                suppressedPkg = pkg
                suppressedUntil = now + SUPPRESS_MILLIS
                record(pkg, activity?.substringAfterLast('.') ?: "外部应用", now, ACTION_BACK)
                return
            }
        }

        // 2) 前台应用切换 → 开新窗口
        if (pkg != foregroundPkg) {
            val sameWindowApp = pkg == scheduler.pkg && scheduler.canFallback(now)
            foregroundPkg = pkg
            if (!sameWindowApp) {
                scheduler.close()
                backAttempts = 0
                // 刚从这儿退回失败的应用，本轮不再给它开窗口，
                // 否则就会在别人的浏览器/商店里找「跳过」点
                if (pkg == suppressedPkg && now < suppressedUntil) return
                if (PackageGuard.isExempt(this, pkg)) return
                scheduler.open(pkg, activity, cfg.windowMillis, now)
                if (cfg.shutterEnabled) SensorShutter.arm(this, cfg.windowMillis)
                scheduleScan()
                return
            }
            scheduleScan()
            return
        }

        // 3) 同一应用内页面切换 → 判断是不是广告落地页
        if (cfg.fallbackEnabled) maybeSameAppFallback(pkg, activity, now)
        scheduleScan()
    }

    private fun maybeSameAppFallback(pkg: String, activity: String?, now: Long) {
        if (!scheduler.canFallback(now)) return
        if (scheduler.userTouched) return
        if (activity == null || activity == scheduler.rootActivity) return
        if (backAttempts >= MAX_BACK_ATTEMPTS) return

        val lower = activity.lowercase()
        if (JumpRule.AD_MARKERS.none { lower.contains(it) }) return

        backAttempts++
        if (performGlobalAction(GLOBAL_ACTION_BACK)) {
            record(pkg, activity.substringAfterLast('.'), now, ACTION_BACK)
        }
    }

    // ---------------------------------------------------------------- 扫描与点击

    private fun scheduleScan() {
        if (scanPending) return
        scanPending = true
        handler.postDelayed({
            scanPending = false
            scanNow()
        }, SCAN_DELAY_MILLIS)
    }

    private fun scanNow() {
        val cfg = config.current
        val now = SystemClock.uptimeMillis()
        if (!cfg.enabled || !scheduler.isActive(now)) return
        if (scheduler.clicks >= MAX_CLICKS_PER_WINDOW) return

        val root: AccessibilityNodeInfo? = try {
            rootInActiveWindow
        } catch (_: Throwable) {
            null
        }
        if (root == null) return

        val node = hunter.findBest(root, cfg.verbose) ?: run {
            if (cfg.verbose) Log.d(TAG, "no candidate\n${hunter.lastDebug}")
            return
        }

        val rect = Rect()
        node.getBoundsInScreen(rect)
        val text = (node.text ?: node.contentDescription)?.toString()?.trim().orEmpty()
        val key = "$text@${rect.left},${rect.top}"
        if (!scheduler.clickedKeys.add(key)) return
        if (scheduler.clickedKeys.size > MAX_CLICKS_PER_WINDOW * 3) return

        scheduler.clicks++
        val clicked = hunter.click(node)
        if (cfg.verbose) {
            Log.d(TAG, "candidate \"$text\" clicked=$clicked\n${hunter.lastDebug}")
        }
        if (clicked) {
            record(scheduler.pkg ?: "", text.take(24), now, ACTION_SKIP)
        }
    }

    private fun record(pkg: String, text: String, now: Long, action: String) {
        HitLog.add(
            this,
            HitRecord(
                time = System.currentTimeMillis(),
                pkg = pkg,
                text = text,
                latencyMs = (now - scheduler.openedAt).coerceAtLeast(0),
                action = action,
            ),
        )
    }

    companion object {
        private const val TAG = "ShakeGuard"
        private const val SCAN_DELAY_MILLIS = 100L
        private const val MAX_CLICKS_PER_WINDOW = 3

        /** 同应用内最多退两次（第二次只在页面又跳了一层时才用）。 */
        private const val MAX_BACK_ATTEMPTS = 2

        /** 跨应用只退一次：第三方应用会把返回键吃在内部，连按只会越帮越忙。 */
        private const val CROSS_APP_BACK_ATTEMPTS = 1

        /** 退回失败后的静默期，期间不给该应用开窗口。 */
        private const val SUPPRESS_MILLIS = 5_000L

        private const val ACTION_SKIP = "跳过"
        private const val ACTION_BACK = "回退"

        @Volatile
        var running: Boolean = false
            private set
    }
}
