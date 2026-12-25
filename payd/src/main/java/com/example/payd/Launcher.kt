package com.example.payd

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Opens Telebirr wherever it lives: intent -> drawer search -> drawer paging + scrolling.
 * Coordinates are screen fractions so any resolution works.
 */
object Launcher {

    const val TARGET = "cn.tydic.ethiopay"

    private val keys = listOf("telebirr", "tele birr", "tele-birr", "ethiopay", "ethio pay")
    private val searchHints = listOf("search", "find", "all apps")

    fun foreground(svc: AccessibilityService): String =
        svc.rootInActiveWindow?.packageName?.toString() ?: ""

    fun isOpen(svc: AccessibilityService): Boolean = foreground(svc) == TARGET

    suspend fun ensureOpen(svc: AccessibilityService, log: (String) -> Unit): Boolean {
        if (isOpen(svc)) return true

        val intent = svc.packageManager.getLaunchIntentForPackage(TARGET)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            svc.startActivity(intent)
            delay(4000)
            if (isOpen(svc)) { log("open: intent"); return true }
            log("intent did not open it (fg=${foreground(svc)})")
        } else {
            log("no launch intent")
        }

        if (drawerSearch(svc, log)) return true
        log("could not find the app")
        return false
    }

    private suspend fun drawerSearch(svc: AccessibilityService, log: (String) -> Unit): Boolean {
        openDrawer(svc)

        val box = findSearch(svc)
        if (box != null) {
            log("search box found")
            tap(svc, box)
            delay(1200)
            typeText(svc, "telebirr")
            delay(1800)
            val hit = find(svc) { n -> matches(n, keys) && hasBounds(n) }
            if (hit != null) {
                tap(svc, hit)
                delay(4500)
                if (isOpen(svc)) { log("open: search result"); return true }
                log("result tapped, fg=${foreground(svc)}")
            } else {
                log("search returned nothing")
            }
        } else {
            log("no search box")
        }

        repeat(8) { page ->
            openDrawer(svc)
            val hit = find(svc) { n -> matches(n, keys) && hasBounds(n) }
            if (hit != null) {
                tap(svc, hit)
                delay(4500)
                if (isOpen(svc)) { log("open: page $page"); return true }
            }
            swipe(svc, 0.85f, 0.5f, 0.15f, 0.5f, 220)
            delay(800)
            val hit2 = find(svc) { n -> matches(n, keys) && hasBounds(n) }
            if (hit2 != null) {
                tap(svc, hit2)
                delay(4500)
                if (isOpen(svc)) { log("open: page $page alt"); return true }
            }
            swipe(svc, 0.5f, 0.78f, 0.5f, 0.32f, 260)
            delay(800)
        }
        return false
    }

    private suspend fun openDrawer(svc: AccessibilityService) {
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        delay(1300)
        swipe(svc, 0.5f, 0.93f, 0.5f, 0.28f, 260)
        delay(1400)
    }

    private fun findSearch(svc: AccessibilityService): AccessibilityNodeInfo? {
        val root = svc.rootInActiveWindow ?: return null
        for (hint in searchHints) {
            val hits = root.findAccessibilityNodeInfosByText(hint) ?: continue
            for (n in hits) {
                val target = if (n.isClickable) n else clickableAncestor(n)
                if (target != null && hasBounds(target)) return target
            }
        }
        return null
    }

    private fun clickableAncestor(start: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var n: AccessibilityNodeInfo? = start
        var depth = 0
        while (n != null && depth < 6) {
            if (n.isClickable) return n
            n = n.parent
            depth++
        }
        return null
    }

    private fun find(svc: AccessibilityService, pred: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        val root = svc.rootInActiveWindow ?: return null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var guard = 0
        while (queue.isNotEmpty() && guard++ < 5000) {
            val n = queue.removeFirst()
            if (pred(n)) return n
            for (i in 0 until n.childCount) n.getChild(i)?.let { queue.add(it) }
        }
        return null
    }

    private fun matches(n: AccessibilityNodeInfo, list: List<String>): Boolean {
        val t = (n.text ?: n.contentDescription)?.toString()?.lowercase() ?: return false
        return list.any { t.contains(it) }
    }

    private fun hasBounds(n: AccessibilityNodeInfo): Boolean {
        val r = Rect(); n.getBoundsInScreen(r)
        return r.width() > 0 && r.height() > 0
    }

    private suspend fun tap(svc: AccessibilityService, node: AccessibilityNodeInfo) {
        val r = Rect(); node.getBoundsInScreen(r)
        val p = Path().apply { moveTo(r.exactCenterX(), r.exactCenterY()) }
        gesture(svc, p, 55)
        delay(150)
    }

    private suspend fun swipe(svc: AccessibilityService, fx1: Float, fy1: Float, fx2: Float, fy2: Float, ms: Long) {
        val m = svc.resources.displayMetrics
        val p = Path().apply {
            moveTo(fx1 * m.widthPixels, fy1 * m.heightPixels)
            lineTo(fx2 * m.widthPixels, fy2 * m.heightPixels)
        }
        gesture(svc, p, ms)
        delay(130)
    }

    private suspend fun typeText(svc: AccessibilityService, text: String) {
        val node = svc.rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (node != null) {
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            }
            if (node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) { delay(400); return }
        }
        val cm = svc.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("q", text))
        delay(300)
        svc.rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        delay(500)
    }

    private suspend fun gesture(svc: AccessibilityService, path: Path, ms: Long) {
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, ms))
            .build()
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine<Unit> { cont ->
                val cb = object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(d: GestureDescription?) { if (cont.isActive) cont.resume(Unit) }
                    override fun onCancelled(d: GestureDescription?) { if (cont.isActive) cont.resume(Unit) }
                }
                if (!svc.dispatchGesture(g, cb, null) && cont.isActive) cont.resume(Unit)
            }
        }
    }
}