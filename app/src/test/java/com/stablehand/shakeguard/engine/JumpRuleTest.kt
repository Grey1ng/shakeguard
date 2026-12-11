package com.stablehand.shakeguard.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JumpRuleTest {

    @Test
    fun `广告落地页会被认出来`() {
        assertTrue(JumpRule.looksLikeAdJump("com.taobao.taobao", "com.taobao.tao.AdActivity"))
        assertTrue(JumpRule.looksLikeAdJump("com.x", "com.x.SplashAdActivity"))
        assertTrue(JumpRule.looksLikeAdJump("com.x", "com.x.AdLandingActivity"))
    }

    @Test
    fun `浏览器算广告跳转目标`() {
        assertTrue(JumpRule.looksLikeAdJump("com.vivo.browser", "com.vivo.browser.BrowserActivity"))
        assertTrue(JumpRule.looksLikeAdJump("com.tencent.mtt", "com.tencent.mtt.BrowserActivity"))
        assertTrue(JumpRule.looksLikeAdJump("com.android.chrome", "org.chromium.chrome.browser.ChromeTabbedActivity"))
    }

    @Test
    fun `用户自己打开的正常应用不该被回退`() {
        // 真机上踩过的坑：QQ 冷启动被当成广告跳转，按返回直接弹回桌面
        assertFalse(JumpRule.looksLikeAdJump("com.tencent.mobileqq", "com.tencent.mobileqq.activity.SplashActivity"))
        assertFalse(JumpRule.looksLikeAdJump("com.tencent.mm", "com.tencent.mm.ui.LauncherUI"))
        assertFalse(JumpRule.looksLikeAdJump("com.ss.android.ugc.aweme", "com.ss.android.ugc.aweme.splash.SplashActivity"))
        assertFalse(JumpRule.looksLikeAdJump("com.autonavi.minimap", "com.autonavi.minimap.MainMapActivity"))
    }

    @Test
    fun `应用商店详情页算广告跳转目标`() {
        assertTrue(JumpRule.looksLikeAdJump("com.x", "com.x.AppDetailActivity"))
        assertTrue(JumpRule.looksLikeAdJump("com.x", "com.x.downloadapp.DownloadActivity"))
    }

    @Test
    fun `Activity 名为空时不乱判`() {
        assertFalse(JumpRule.looksLikeAdJump("com.tencent.mobileqq", null))
    }
}
