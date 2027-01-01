package com.aisurveyagent.core.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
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

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceScope.launch {
            autoFillCommandBus.commands.collect { cmd ->
                if (agentStateManager.state.value != AgentRunState.EMERGENCY_STOPPED) {
                    performAutoFill(cmd.answerText)
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (agentStateManager.state.value == AgentRunState.EMERGENCY_STOPPED) return
        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString() ?: return
        if (pkg == packageName) return

        val collected = StringBuilder()
        collectText(root, collected, maxChars = 400)
        if (collected.isNotBlank()) {
            screenContextHolder.update(pkg, collected.toString().trim())
        }
    }

    private fun performAutoFill(answerText: String) {
        val root = rootInActiveWindow
        val targetNode = root?.let { findEditableNode(it) }
        if (targetNode != null) {
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, answerText)
            }
            val filled = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            if (filled) return
        }
        // Fallback: Copy to clipboard if no editable field is active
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
