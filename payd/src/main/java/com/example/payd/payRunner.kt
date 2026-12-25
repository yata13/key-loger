package com.example.keybridge

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Path
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

object PayRunner {

    const val TARGET = "cn.tydic.ethiopay"

    @Volatile var autoOnOpen = true

    private const val REF_W = 1080f
    private const val REF_H = 2400f
    private const val COOLDOWN = 45_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    @Volatile private var lastRun = 0L

    val isRunning: Boolean get() = job?.isActive == true

    private sealed class Step {
        data class Tap(val x: Int, val y: Int) : Step()
        data class Wait(val ms: Long) : Step()
        data class Type(val text: String) : Step()
    }

    private val script = listOf(
        Step.Wait(8000),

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

    fun start(svc: KeyWatchService, force: Boolean = false) {
        if (isRunning) return
        if (!force && System.currentTimeMillis() - lastRun < COOLDOWN) return
        lastRun = System.currentTimeMillis()

        job = scope.launch {
            log(svc, "run start")
            val pm = svc.getSystemService(Context.POWER_SERVICE) as PowerManager
            @Suppress("DEPRECATION")
            val wl = pm.newWakeLock(
                PowerManager.FULL_WAKE_LOCK or
                    PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    PowerManager.ON_AFTER_RELEASE,
                "keybridge:run"
            )
            try {
                wl.acquire(240_000L)

                svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                delay(1600)
                dismissKeyguard(svc)

                if (!Launcher.ensureOpen(svc) { log(svc, it) }) {
                    log(svc, "run aborted: app not found")
                    return@launch
                }
                delay(2000)

                for (step in script) {
                    when (step) {
                        is Step.Wait -> delay(step.ms)
                        is Step.Tap -> tap(svc, step.x, step.y)
                        is Step.Type -> typeText(svc, step.text)
                    }
                }
                log(svc, "run done")
            } catch (t: Throwable) {
                log(svc, "run failed: ${t.message}")
            } finally {
                if (wl.isHeld) wl.release()
                svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                delay(600)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
                }
            }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
    }

    private suspend fun dismissKeyguard(svc: AccessibilityService) {
        val km = svc.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (!km.isKeyguardLocked) return
        val m = svc.resources.displayMetrics
        val p = Path().apply {
            moveTo(m.widthPixels * 0.5f, m.heightPixels * 0.95f)
            lineTo(m.widthPixels * 0.5f, m.heightPixels * 0.30f)
        }
        gesture(svc, p, 280)
        delay(1600)
    }

    private suspend fun tap(svc: AccessibilityService, rx: Int, ry: Int) {
        val m = svc.resources.displayMetrics
        val x = rx * m.widthPixels / REF_W
        val y = ry * m.heightPixels / REF_H
        val path = Path().apply { moveTo(x, y) }
        gesture(svc, path, 55)
        delay(140)
    }

    private suspend fun gesture(svc: AccessibilityService, path: Path, ms: Long) {
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, ms))
            .build()

        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine<Unit> { cont ->
                val cb = object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(g: GestureDescription?) {
                        if (cont.isActive) cont.resume(Unit)
                    }
                    override fun onCancelled(g: GestureDescription?) {
                        if (cont.isActive) cont.resume(Unit)
                    }
                }
                if (!svc.dispatchGesture(gesture, cb, null) && cont.isActive) cont.resume(Unit)
            }
        }
    }

    private suspend fun typeText(svc: AccessibilityService, text: String) {
        val ic = KeyboardService.instance?.currentInputConnection
        if (ic != null) {
            withContext(Dispatchers.Main) {
                ic.commitText(text, 1)
                KeyboardService.instance?.requestHideSelf(0)
            }
            delay(500)
            return
        }

        val ok = withContext(Dispatchers.Main) {
            val node = svc.rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            if (node == null) false else {
                val args = Bundle().apply {
                    putCharSequence(
                        AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text
                    )
                }
                node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            }
        }
        if (ok) { delay(300); return }

        withContext(Dispatchers.Main) {
            (svc.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                .setPrimaryClip(ClipData.newPlainText("k", text))
        }
        delay(350)
        withContext(Dispatchers.Main) {
            svc.rootInActiveWindow
                ?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                ?.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        }
        delay(350)
    }

    private fun log(ctx: Context, msg: String) {
        runCatching {
            File(ctx.filesDir, "pay.log").appendText("${System.currentTimeMillis()} $msg\n")
        }
    }
}