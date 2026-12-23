package com.climatedata.android.query

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Instrumentation
import android.os.Bundle
import android.os.Build
import android.os.SystemClock
import android.graphics.Rect
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import java.util.concurrent.TimeoutException

/** Shared platform driver; all interaction remains real accessibility actions on Compose nodes. */
class PlatformUi(private val instrumentation: Instrumentation) {
    fun prepare() {
        val info = instrumentation.uiAutomation.serviceInfo
        info.flags = info.flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        instrumentation.uiAutomation.serviceInfo = info
    }
    fun <T> main(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return requireNotNull(result).getOrThrow()
    }
    fun nodes(node: AccessibilityNodeInfo?): List<AccessibilityNodeInfo> =
        if (node == null) emptyList() else listOf(node) + (0 until node.childCount).flatMap { nodes(node.getChild(it)) }
    fun allNodes(): List<AccessibilityNodeInfo> {
        if (Build.VERSION.SDK_INT >= 34) instrumentation.uiAutomation.clearCache()
        return nodes(instrumentation.uiAutomation.rootInActiveWindow)
    }
    // A native picker may keep scheduling frames: global main-looper idleness is not a
    // prerequisite for an observable UI condition. Never let settling block its deadline.
    fun settle() {
        try { instrumentation.uiAutomation.waitForIdle(50, 250) }
        catch (_: TimeoutException) { /* Callers verify the actual UI/state, not idleness. */ }
    }
    private fun matches(node: AccessibilityNodeInfo, tag: String) = node.viewIdResourceName == tag || node.viewIdResourceName?.endsWith("/$tag") == true
    private fun swipe(forward: Boolean) {
        val bounds = Rect()
        // Dialog dismissal/activity recreation may briefly leave no active window.
        val root = instrumentation.uiAutomation.rootInActiveWindow ?: return
        if (root.packageName?.toString() != instrumentation.targetContext.packageName) return
        root.getBoundsInScreen(bounds)
        val x = bounds.left + bounds.width() * 0.85f
        val from = bounds.top + bounds.height() * if (forward) 0.75f else 0.25f
        val to = bounds.top + bounds.height() * if (forward) 0.25f else 0.75f
        val down = SystemClock.uptimeMillis()
        fun event(action: Int, y: Float) {
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0)
            try { instrumentation.sendPointerSync(event) } finally { event.recycle() }
        }
        event(MotionEvent.ACTION_DOWN, from)
        for (step in 1..6) { SystemClock.sleep(20); event(MotionEvent.ACTION_MOVE, from + (to - from) * step / 6) }
        SystemClock.sleep(120) // End with no fling, so the next accessibility snapshot is stable.
        event(MotionEvent.ACTION_UP, to)
        settle()
    }
    fun scrollForward() = swipe(forward = true)

    fun selectTab(tag: String, forward: Boolean) {
        repeat(12) {
            val bar = find("comparison_metric_tabs")
            val target = allNodes().firstOrNull { matches(it, tag) && it.isVisibleToUser }
            if (target != null && nodes(target).any { it.isVisibleToUser }) {
                val clickable = nodes(target).firstOrNull { it.isClickable } ?: target
                if (clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) { settle(); return }
            }
            val bounds = Rect().also { bar.getBoundsInScreen(it) }
            val from = bounds.left + bounds.width() * if (forward) 0.85f else 0.15f
            val to = bounds.left + bounds.width() * if (forward) 0.15f else 0.85f
            val y = bounds.exactCenterY()
            val down = SystemClock.uptimeMillis()
            fun event(action: Int, x: Float) {
                val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0)
                try { instrumentation.sendPointerSync(event) } finally { event.recycle() }
            }
            event(MotionEvent.ACTION_DOWN, from)
            for (step in 1..8) { SystemClock.sleep(20); event(MotionEvent.ACTION_MOVE, from + (to - from) * step / 8) }
            event(MotionEvent.ACTION_UP, to)
            settle()
        }
        error("Tab not reachable: $tag")
    }

    private fun seek(tag: String, accepts: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo {
        var backwards = true
        val trace = mutableListOf<String>()
        repeat(80) { attempt ->
            settle()
            val all = allNodes()
            if (all.none { it.packageName?.toString() == instrumentation.targetContext.packageName }) {
                SystemClock.sleep(100)
                return@repeat
            }
            val target = all.firstOrNull { matches(it, tag) }
            if (attempt % 3 == 0) trace += "$attempt target=${target?.text}/${target?.isVisibleToUser} visible=${all.filter { it.isVisibleToUser && it.text != null }.map { it.viewIdResourceName to it.text }.take(12)}"
            if (target != null && nodes(target).any { it.isVisibleToUser } && accepts(target)) return target
            if (attempt >= 12) backwards = false
            swipe(forward = !backwards)
        }
        error("Visible UI content not found inside $tag; trace=$trace; nodes=${allNodes().map { "${it.viewIdResourceName}:${it.text}" }}")
    }
    fun find(tag: String): AccessibilityNodeInfo = seek(tag) { true }
    fun click(tag: String) {
        val node = find(tag)
        val clickable = nodes(node).firstOrNull { it.isClickable } ?: node
        check(clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) { "UI click failed: $tag" }
        settle()
    }
    fun edit(tag: String, text: String) {
        val node = find(tag)
        val editable = nodes(node).firstOrNull { it.isEditable } ?: node
        check(editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        })) { "UI edit failed: $tag" }
        settle()
        if (instrumentation.uiAutomation.windows.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }) {
            instrumentation.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            settle()
        }
        await {
            val current = allNodes().firstOrNull { matches(it, tag) }
            nodes(current).any { it.isEditable && it.text?.toString() == text }
        }
    }
    fun await(condition: () -> Boolean) {
        val end = SystemClock.uptimeMillis() + 15_000
        while (!condition()) {
            check(SystemClock.uptimeMillis() < end) { "UI condition timed out; nodes=${allNodes().map { "${it.viewIdResourceName}: text=${it.text}, description=${it.contentDescription}, clickable=${it.isClickable}" }}" }
            SystemClock.sleep(50)
        }
    }
    fun text(tag: String, expected: String) {
        seek(tag) { target -> nodes(target).any { it.isVisibleToUser && (it.text?.contains(expected) == true || it.contentDescription?.contains(expected) == true) } }
    }
}
