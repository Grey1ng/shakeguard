package com.stablehand.shakeguard.engine

/**
 * 判断「这次前台变化像不像广告把用户拽走了」。
 *
 * 这是误触回退里最容易误伤的一环：只要窗口内换了应用就按返回，会把用户自己刚点的应用
 * （QQ、微信、地图……）弹回去。所以跨应用回退只对**像广告落地页的目标**生效：
 * 广告 Activity 命名特征、浏览器、应用商店下载页。
 *
 * 纯函数，不碰 Android 框架，便于单元测试。
 */
object JumpRule {

    /** 广告页常见的 Activity 命名特征。 */
    val AD_MARKERS = listOf(
        "adactivity",
        "splashad",
        "adlanding",
        "advert",
        "landingpage",
        "downloadapp",
    )

    /** 广告最爱跳的浏览器（包名或 Activity 名里带这些词就算）。 */
    private val BROWSER_HINTS = listOf(
        "browser",
        "chrome",
        "firefox",
        "ucmobile",
        "quark",
        "explorer",
        "searchbox",
        "sogou",
        "mibrowser",
    )

    /** 应用商店的详情/下载页。 */
    private val STORE_HINTS = listOf(
        ".appdetail",
        "appstore",
        ".market",
        "download",
    )

    fun looksLikeAdActivity(activity: String?): Boolean {
        val lower = activity?.lowercase() ?: return false
        return AD_MARKERS.any { lower.contains(it) }
    }

    /**
     * 跨应用跳转是否值得按一次返回。
     *
     * 只有目标页面具备「广告落地页」特征才动手；用户自己打开的正常应用一律不碰。
     */
    fun looksLikeAdJump(pkg: String, activity: String?): Boolean {
        if (looksLikeAdActivity(activity)) return true
        val pkgLower = pkg.lowercase()
        val actLower = activity?.lowercase().orEmpty()
        if (BROWSER_HINTS.any { pkgLower.contains(it) }) return true
        if (BROWSER_HINTS.any { actLower.contains(it) }) return true
        return STORE_HINTS.any { actLower.contains(it) }
    }
}
