package com.stablehand.shakeguard.engine

/**
 * 「开屏窗口」：应用切到前台后的一小段时间内才允许动手，其余时间完全静默。
 * 这是整个工具不误伤的前提。
 */
class WindowScheduler {

    var pkg: String? = null
        private set

    var rootActivity: String? = null
        private set

    var openedAt: Long = 0L
        private set

    var expiresAt: Long = 0L
        private set

    /** 窗口内用户自己点过屏幕，则放弃「误触回退」判定。 */
    var userTouched: Boolean = false

    var clicks: Int = 0
    val clickedKeys = HashSet<String>()

    fun open(pkg: String, rootActivity: String?, durationMillis: Long, now: Long) {
        this.pkg = pkg
        this.rootActivity = rootActivity
        this.openedAt = now
        this.expiresAt = now + durationMillis
        this.userTouched = false
        this.clicks = 0
        this.clickedKeys.clear()
    }

    fun isActive(now: Long): Boolean = pkg != null && now <= expiresAt

    /** 窗口结束后还留 3 秒观察期，用于捕捉延迟到达的摇一摇跳转。 */
    fun canFallback(now: Long): Boolean = pkg != null && now <= expiresAt + FALLBACK_GRACE

    fun close() {
        pkg = null
        rootActivity = null
        openedAt = 0L
        expiresAt = 0L
        userTouched = false
        clicks = 0
        clickedKeys.clear()
    }

    private companion object {
        const val FALLBACK_GRACE = 3_000L
    }
}
