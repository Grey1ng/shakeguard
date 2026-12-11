package com.stablehand.shakeguard.engine

/**
 * 一个候选节点。刻意不依赖任何 Android 类型，这样打分逻辑可以纯 JVM 单测。
 */
data class Candidate(
    val text: String,
    val clickable: Boolean,
    val className: String?,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val screenWidth: Int,
    val screenHeight: Int,
    val visible: Boolean = true,
)

data class ScoreResult(val total: Int, val reasons: List<String>) {
    val shouldClick: Boolean get() = total >= NodeScorer.THRESHOLD
}

/**
 * 多信号打分。单看文案会被应用内的普通链接骗到，单看位置会点到「了解详情」，
 * 所以几个信号必须同时成立：文案像、可点击、位置像、尺寸像。
 */
object NodeScorer {

    const val THRESHOLD = 60

    private val STRONG_KEYWORDS = listOf(
        "跳过广告", "跳过", "跳過", "跳过此广告", "skip ad", "skip",
    )

    private val WEAK_KEYWORDS = listOf(
        "关闭广告", "关闭", "關閉", "close",
    )

    private val SYMBOL_KEYWORDS = setOf("×", "x", "✕", "✖", "╳")

    private val COUNTDOWN = Regex(
        """(\d{1,2}\s*(s|秒|sec|seconds?))|(跳过\s*\d{1,2})|(\d{1,2}\s*$)|(\d{1,2}\s*[|｜])""",
        RegexOption.IGNORE_CASE,
    )

    fun score(c: Candidate): ScoreResult {
        val raw = c.text.trim()
        if (raw.isEmpty()) return ScoreResult(0, emptyList())
        // 看不见的节点一律不点，不给任何分数补偿的机会
        if (!c.visible) return ScoreResult(0, listOf("不可见"))
        val lower = raw.lowercase()
        val reasons = mutableListOf<String>()
        var total = 0

        val strong = STRONG_KEYWORDS.any { lower.contains(it) }
        val weak = !strong && (WEAK_KEYWORDS.any { lower.contains(it) } || lower in SYMBOL_KEYWORDS)

        if (strong) {
            total += 55
            reasons += "文案含跳过"
        } else if (weak) {
            total += 22
            reasons += "文案含关闭"
        }

        if (COUNTDOWN.containsMatchIn(raw)) {
            total += 22
            reasons += "含倒计时"
        }

        // 广告标题往往很长，跳过按钮往往很短
        if (raw.length <= 10) total += 5 else total -= 12

        if (c.clickable) {
            total += 14
            reasons += "可点击"
        }

        if (!c.visible) {
            total -= 30
            reasons += "不可见"
        }

        val w = (c.right - c.left).coerceAtLeast(0)
        val h = (c.bottom - c.top).coerceAtLeast(0)
        if (w == 0 || h == 0) {
            total -= 20
            reasons += "无边界"
        } else {
            val inTop = c.bottom <= c.screenHeight / 3
            val inCorner = c.left >= c.screenWidth / 2 && c.top <= c.screenHeight / 5
            val small = w <= c.screenWidth * 0.45f && h <= c.screenHeight * 0.18f
            if (inTop) {
                total += 12
                reasons += "居上"
            }
            if (inCorner) {
                total += 14
                reasons += "右上角"
            }
            if (small) {
                total += 8
                reasons += "小尺寸"
            }
        }

        if (c.className?.contains("Button") == true) {
            total += 4
        }

        if (strong || weak) {
            // 没有文案特征的一律不点，避免把整块广告图当成按钮
        } else {
            total = 0
            reasons.clear()
            reasons += "无关键词"
        }

        return ScoreResult(total.coerceIn(0, 100), reasons)
    }
}
