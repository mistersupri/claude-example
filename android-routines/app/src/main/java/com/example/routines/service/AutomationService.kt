package com.example.routines.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.routines.engine.Engine
import kotlinx.coroutines.delay

/**
 * Accessibility service: powers "App opened/closed" triggers and the actions that need to press
 * system buttons or tap other apps' UI (force stop, Gemini send, lock screen, screenshot...).
 */
class AutomationService : AccessibilityService() {
    private var current: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == current || pkg == packageName || pkg == "com.android.systemui" || pkg.contains("inputmethod") || pkg.contains("keyboard")) return
        val prev = current
        current = pkg
        if (prev != null) Engine.fire(this, "app_closed", mapOf("app" to prev))
        Engine.fire(this, "app_opened", mapOf("app" to pkg))
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    /** Polls the active window until a node whose text/description matches one of [labels] is clicked. */
    suspend fun clickText(labels: List<String>, timeoutMs: Long): Boolean {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            val root = rootInActiveWindow
            if (root != null) {
                for (label in labels) {
                    val hit = root.findAccessibilityNodeInfosByText(label).firstOrNull { n ->
                        n.isEnabled && (n.text?.toString().equals(label, true) || n.contentDescription?.toString().equals(label, true))
                    } ?: continue
                    var n: AccessibilityNodeInfo? = hit
                    while (n != null && !n.isClickable) n = n.parent
                    if (n?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) return true
                }
            }
            delay(250)
        }
        return false
    }

    companion object {
        @Volatile var instance: AutomationService? = null
    }
}
