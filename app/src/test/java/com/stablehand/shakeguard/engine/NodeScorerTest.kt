package com.stablehand.shakeguard.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NodeScorerTest {

    private val screenWidth = 1080
    private val screenHeight = 2400

    private fun candidate(
        text: String,
        clickable: Boolean = true,
        left: Int = 880,
        top: Int = 120,
        right: Int = 1040,
        bottom: Int = 220,
        visible: Boolean = true,
    ) = Candidate(
        text = text,
        clickable = clickable,
        className = "android.widget.TextView",
        left = left,
        top = top,
        right = right,
        bottom = bottom,
        screenWidth = screenWidth,
        screenHeight = screenHeight,
        visible = visible,
    )

    @Test
    fun `右上角带倒计时的跳过按钮应当被点击`() {
        val result = NodeScorer.score(candidate("跳过 3"))
        assertTrue("score=${result.total} ${result.reasons}", result.shouldClick)
    }

    @Test
    fun `纯跳过文案也应当被点击`() {
        val result = NodeScorer.score(candidate("跳过"))
        assertTrue("score=${result.total}", result.shouldClick)
    }

    @Test
    fun `英文跳过按钮应当被点击`() {
        val result = NodeScorer.score(candidate("Skip Ad"))
        assertTrue("score=${result.total}", result.shouldClick)
    }

    @Test
    fun `广告标题不应被当成跳过按钮`() {
        val result = NodeScorer.score(
            candidate("双十一全场五折起 立即抢购 了解详情", clickable = false, top = 900, bottom = 1400)
        )
        assertFalse("score=${result.total}", result.shouldClick)
    }

    @Test
    fun `屏幕中下方的大块关闭按钮不应被点击`() {
        val result = NodeScorer.score(
            candidate("关闭", clickable = true, left = 200, top = 1500, right = 880, bottom = 1700)
        )
        assertFalse("score=${result.total} ${result.reasons}", result.shouldClick)
    }

    @Test
    fun `不可见节点不应被点击`() {
        val result = NodeScorer.score(candidate("跳过广告", visible = false))
        assertFalse("score=${result.total}", result.shouldClick)
    }

    @Test
    fun `空文案得分为零`() {
        val result = NodeScorer.score(candidate("   "))
        assertTrue(result.total == 0)
    }
}
