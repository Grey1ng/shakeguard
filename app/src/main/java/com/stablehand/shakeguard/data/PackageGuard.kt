package com.stablehand.shakeguard.data

import android.content.Context

/**
 * 「绝不干预」清单。命中的包名：不点跳过、不回退、不关传感器。
 *
 * 内置部分只放一类东西——误操作的代价远大于多看几秒广告的：系统设置、权限管理、
 * 桌面、输入法、支付与银行。
 */
object PackageGuard {

    private const val PREFS = "exempt_list"
    private const val KEY_USER = "user_exempt"

    val BUILT_IN: Set<String> = setOf(
        // 系统
        "com.android.settings",
        "com.android.systemui",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.vending",
        "com.android.phone",
        "com.android.server.telecom",
        // 桌面
        "com.miui.home",
        "com.huawei.android.launcher",
        "com.android.launcher3",
        "com.oppo.launcher",
        "com.vivo.launcher",
        "com.bbk.launcher2",
        "com.google.android.apps.nexuslauncher",
        // 输入法
        "com.sohu.inputmethod.sogou",
        "com.iflytek.inputmethod",
        "com.baidu.input",
        "com.google.android.inputmethod.latin",
        "com.tencent.wetype",
        // 支付与金融
        "com.eg.android.AlipayGphone",
        "com.tencent.mm",
        "com.unionpay",
        "com.icbc",
        "com.chinamworld.main",
        "com.ccb.longjiLife",
        "com.bankcomm.Bankcomm",
        "com.cmbchina.ccd.pluto.cmbActivity",
        "com.pingan.paces.ccms",
        "com.antfortune.wealth",
        "com.taobao.idlefish", // 闲鱼：交易场景，误点代价高
    )

    /**
     * 厂商系统组件的包名前缀。这类应用会弹系统级对话框（升级提示、权限询问、SIM 服务等），
     * 里面也常带「跳过」按钮，但点它们的代价和点广告完全不是一回事，一律不碰。
     */
    private val SYSTEM_PREFIXES = listOf(
        "com.vivo.", "com.bbk.", "com.miui.", "com.xiaomi.", "com.huawei.", "com.hihonor.",
        "com.oppo.", "com.coloros.", "com.heytap.", "com.oplus.", "com.realme.",
        "com.samsung.android.", "com.oneplus.", "com.meizu.", "com.android.internal.",
    )

    fun isBuiltInExempt(pkg: String): Boolean =
        pkg in BUILT_IN || SYSTEM_PREFIXES.any { pkg.startsWith(it) }

    fun userExempt(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_USER, emptySet())?.toSet() ?: emptySet()

    fun isExempt(context: Context, pkg: String): Boolean {
        if (pkg == context.packageName) return true
        if (isBuiltInExempt(pkg)) return true
        return pkg in userExempt(context)
    }

    fun setUserExempt(context: Context, pkg: String, exempt: Boolean) {
        val current = userExempt(context).toMutableSet()
        if (exempt) current.add(pkg) else current.remove(pkg)
        prefs(context).edit().putStringSet(KEY_USER, current).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
