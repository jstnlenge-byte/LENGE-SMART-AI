package com.lenge.smartai

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class PhoneControlService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun control(command: String): Boolean {
        return when {
            command.contains("retour") || command.contains("back") ->
                performGlobalAction(GLOBAL_ACTION_BACK)

            command.contains("accueil") || command.contains("home") ->
                performGlobalAction(GLOBAL_ACTION_HOME)

            command.contains("notifications") ->
                performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)

            command.contains("paramètres rapides") ||
            command.contains("quick settings") ->
                performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)

            command.startsWith("clique ") ||
            command.startsWith("click ") -> {
                val text = command.substringAfter(" ").trim()
                clickText(text)
            }

            else -> false
        }
    }

    private fun clickText(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val nodes = root.findAccessibilityNodeInfosByText(text)
        for (node in nodes) {
            if (clickNode(node)) return true
        }
        return false
    }

    private fun clickNode(node: AccessibilityNodeInfo?): Boolean {
        if (node == null) return false
        if (node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true
        }
        return clickNode(node.parent)
    }

    companion object {
        @Volatile
        var instance: PhoneControlService? = null
    }
}
