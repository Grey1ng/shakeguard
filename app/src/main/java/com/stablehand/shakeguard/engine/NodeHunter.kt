package com.stablehand.shakeguard.engine

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

/**
 * 在无障碍节点树里找分数最高的「跳过」候选，并执行点击。
 *
 * 点击优先用 ACTION_CLICK（最准，不依赖坐标），失败再退回坐标手势。
 */
class NodeHunter(private val service: AccessibilityService) {

    private val screenWidth: Int by lazy { service.resources.displayMetrics.widthPixels }
    private val screenHeight: Int by lazy { service.resources.displayMetrics.heightPixels }

    var lastDebug: String = ""
        private set

    fun findBest(root: AccessibilityNodeInfo?, verbose: Boolean): AccessibilityNodeInfo? {
        if (root == null) return null

        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.add(root to 0)

        var visited = 0
        var best: AccessibilityNodeInfo? = null
        var bestScore = 0
        val debug = StringBuilder()

        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val (node, depth) = queue.removeFirst()
            visited++

            val text = node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                ?: node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }

            if (text != null) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                val candidate = Candidate(
                    text = text,
                    clickable = node.isClickable,
                    className = node.className?.toString(),
                    left = rect.left,
                    top = rect.top,
                    right = rect.right,
                    bottom = rect.bottom,
                    screenWidth = screenWidth,
                    screenHeight = screenHeight,
                    visible = node.isVisibleToUser,
                )
                val result = NodeScorer.score(candidate)
                if (verbose && result.total > 0) {
                    debug.append("\"$text\" ${result.total} ${result.reasons}\n")
                }
                if (result.total > bestScore) {
                    bestScore = result.total
                    best = node
                }
            }

            if (depth < MAX_DEPTH) {
                for (i in 0 until node.childCount) {
                    val child = node.getChild(i) ?: continue
                    queue.add(child to depth + 1)
                }
            }
        }

        lastDebug = debug.toString()
        return if (bestScore >= NodeScorer.THRESHOLD) best else null
    }

    fun click(node: AccessibilityNodeInfo): Boolean {
        // 1) 自己和最近的可点击祖先
        var current: AccessibilityNodeInfo? = node
        var hops = 0
        while (current != null && hops < 4) {
            if (current.isClickable && current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
            current = current.parent
            hops++
        }

        // 2) 坐标手势兜底
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (rect.width() <= 0 || rect.height() <= 0) return false

        val path = Path().apply { moveTo(rect.exactCenterX(), rect.exactCenterY()) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 60L))
            .build()
        return service.dispatchGesture(gesture, null, null)
    }

    private companion object {
        const val MAX_NODES = 400
        const val MAX_DEPTH = 18
    }
}
