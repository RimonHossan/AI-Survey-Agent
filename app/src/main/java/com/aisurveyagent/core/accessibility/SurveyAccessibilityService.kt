package com.aisurveyagent.core.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.aisurveyagent.core.overlay.OverlayAction
import com.aisurveyagent.core.overlay.OverlayActionBus
import com.aisurveyagent.core.service.AgentRunState
import com.aisurveyagent.core.service.AgentStateManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SurveyAccessibilityService : AccessibilityService() {

    @Inject lateinit var screenContextHolder: ScreenContextHolder
    @Inject lateinit var agentStateManager: AgentStateManager
    @Inject lateinit var autoFillCommandBus: AutoFillCommandBus
    @Inject lateinit var appAllowlist: SurveyAppAllowlist
    @Inject lateinit var eventDebouncer: ScreenEventDebouncer
    @Inject lateinit var overlayActionBus: OverlayActionBus

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceScope.launch {
            autoFillCommandBus.commands.collect { cmd ->
                if (agentStateManager.state.value != AgentRunState.EMERGENCY_STOPPED) {
                    performAutoFillOrClick(cmd.answerText)
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (agentStateManager.state.value == AgentRunState.EMERGENCY_STOPPED) return
        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString() ?: return
        if (pkg == packageName) return
        if (SensitiveAppShield.isSensitivePackage(pkg)) {
            if (!overlayActionBus.isPaused.value) {
                overlayActionBus.emit(OverlayAction.PAUSED)
            }
            return
        }
        if (!appAllowlist.isAllowed(pkg)) return

        val collected = StringBuilder()
        collectText(root, collected, maxChars = 400)
        val extracted = collected.toString().trim()
        if (eventDebouncer.shouldProcess(pkg, extracted)) {
            screenContextHolder.update(pkg, extracted)
        }
    }

    private fun performAutoFillOrClick(answerText: String) {
        val root = rootInActiveWindow
        if (root != null) {
            val editableNode = findEditableNode(root)
            if (editableNode != null) {
                val args = Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, answerText)
                }
                if (editableNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) return
            }

            val matchingOption = findMatchingClickableNode(root, answerText.lowercase())
            if (matchingOption != null) {
                if (matchingOption.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return
            }
        }

        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("AI Survey Answer", answerText))
    }

    private fun findEditableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable && node.isFocusable) return node
        for (i in 0 until node.childCount) {
            val found = findEditableNode(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    private fun findMatchingClickableNode(node: AccessibilityNodeInfo?, targetLower: String): AccessibilityNodeInfo? {
        if (node == null) return null
        val text = node.text?.toString()?.lowercase() ?: ""
        if (text.isNotBlank() && (text == targetLower || text.contains(targetLower) || targetLower.contains(text))) {
            var clickable: AccessibilityNodeInfo? = node
            while (clickable != null && !clickable.isClickable) {
                clickable = clickable.parent
            }
            if (clickable != null) return clickable
        }
        for (i in 0 until node.childCount) {
            val found = findMatchingClickableNode(node.getChild(i), targetLower)
            if (found != null) return found
        }
        return null
    }

    private fun collectText(node: AccessibilityNodeInfo?, sb: StringBuilder, maxChars: Int) {
        if (node == null || sb.length >= maxChars) return
        node.text?.toString()?.takeIf { it.isNotBlank() }?.let {
            if (sb.isNotEmpty()) sb.append(" | ")
            sb.append(it)
        }
        for (i in 0 until node.childCount) {
            if (sb.length >= maxChars) break
            collectText(node.getChild(i), sb, maxChars)
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
