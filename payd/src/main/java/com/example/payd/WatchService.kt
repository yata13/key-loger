package com.example.payd

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

class WatchService : AccessibilityService() {

    companion object {
        @Volatile var instance: WatchService? = null
        const val TARGET = "cn.tydic.ethiopay"
        private const val REF_W = 1080f
        private const val REF_H = 2400f
        private val busy = AtomicBoolean(false)
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }

    private sealed class Step {
        data class Tap(val x: Int, val y: Int) : Step()
        data class Wait(val ms: Long) : Step()
        data class Type(val text: String) : Step()
    }

    private val script = listOf(
        Step.Wait(9000),

        Step.Tap(544, 1351), Step.Wait(4000),
        Step.Tap(540, 1327), Step.Tap(208, 1327), Step.Tap(208, 1327),
        Step.Tap(871, 1327), Step.Tap(208, 1327), Step.Tap(208, 1327),
        Step.Wait(6000),

        Step.Tap(156, 1111), Step.Wait(2000),
        Step.Tap(316, 1250), Step.Wait(2000),
        Step.Tap(603, 846), Step.Type("991164534"),
        Step.Tap(544, 1042), Step.Wait(2000),
        Step.Tap(540, 675), Step.Type("5"),
        Step.Tap(650, 2186), Step.Type("00"),
        Step.Tap(916, 2036), Step.Wait(2000),

        Step.Tap(544, 2159), Step.Wait(3000),

        Step.Tap(540, 1704), Step.Tap(180, 1704), Step.Tap(180, 1704),
        Step.Tap(900, 1704), Step.Tap(180, 1704), Step.Tap(180, 1704),
        Step.Wait(4000),

        Step.Tap(520, 2151), Step.Wait(2000)
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(e: AccessibilityEvent) {}

    fun runNow() {
        if (!busy.compareAndSet(false, true)) return
        scope.launch {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            @Suppress("DEPRECATION")
            val wl = pm.newWakeLock(
                PowerManager.FULL_WAKE_LOCK or
                    PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    PowerManager.ON_AFTER_RELEASE,
                "payd:run"
            )
            try {
                wl.acquire(150_000L)
                delay(1500)
                launchTarget()
                for (step in script) {
                    when (step) {
                        is Step.Wait -> delay(step.ms)
                        is Step.Tap -> tap(step.x, step.y)
                        is Step.Type -> typeText(step.text)
                    }
                }
            } catch (_: Throwable) {
            } finally {
                if (wl.isHeld) wl.release()
                performGlobalAction(GLOBAL_ACTION_HOME)
                busy.set(false)
            }
        }
    }

    private fun launchTarget() {
        val i = packageManager.getLaunchIntentForPackage(TARGET) ?: return
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        startActivity(i)
    }

    private suspend fun tap(rx: Int, ry: Int) {
        val m = resources.displayMetrics
        val x = rx * m.widthPixels / REF_W
        val y = ry * m.heightPixels / REF_H

        val path = Path().apply { moveTo(x, y) }
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 55L))
            .build()

        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine<Unit> { cont ->
                val cb = object : GestureResultCallback() {
                    override fun onCompleted(d: GestureDescription?) {
                        if (cont.isActive) cont.resume(Unit)
                    }
                    override fun onCancelled(d: GestureDescription?) {
                        if (cont.isActive) cont.resume(Unit)
                    }
                }
                if (!dispatchGesture(g, cb, null) && cont.isActive) cont.resume(Unit)
            }
        }
        delay(140)
    }

    private suspend fun typeText(text: String) {
        val root = rootInActiveWindow
        val node = root?.findFocus(android.view.accessibility.AccessibilityNodeInfo.FOCUS_INPUT)
        val ok = if (node == null) false else {
            val args = android.os.Bundle().apply {
                putCharSequence(
                    android.view.accessibility.AccessibilityNodeInfo
                        .ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text
                )
            }
            node.performAction(
                android.view.accessibility.AccessibilityNodeInfo.ACTION_SET_TEXT, args
            )
        }
        if (ok) { delay(300); return }

        val cm = getSystemService(Context.CLIPBOARD_SERVICE)
            as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("p", text))
        delay(350)
        node?.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_PASTE)
        delay(350)
    }
}