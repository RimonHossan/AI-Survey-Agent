package com.aisurveyagent.core.accessibility

import android.accessibilityservice.AccessibilityService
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
                if (agentStateManager.state.value == AgentRunState.EMERGENCY_STOPPED) return@collect
                val root = rootInActiveWindow
                val activePackage = root?.packageName?.toString().orEmpty()
                if (root == null || !cmd.isValidFor(activePackage, System.currentTimeMillis())) return@collect
                if (SensitiveAppShield.isSensitivePackage(activePackage) || !appAllowlist.isAllowed(activePackage)) return@collect
                performAutoFillOrClick(root, cmd.answerText)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (agentStateManager.state.value == AgentRunState.EMERGENCY_STOPPED) {
            screenContextHolder.clear()
            return
        }
        val root = rootInActiveWindow
        if (root == null) {
            screenContextHolder.clear()
            return
        }
        val pkg = root.packageName?.toString().orEmpty()
        if (pkg.isBlank() || pkg == packageName) {
            screenContextHolder.clear()
            return
        }
        if (SensitiveAppShield.isSensitivePackage(pkg)) {
            screenContextHolder.clear()
            if (!overlayActionBus.isPaused.value) overlayActionBus.emit(OverlayAction.PAUSED)
            return
        }
        if (!appAllowlist.isAllowed(pkg)) {
            screenContextHolder.clear()
            return
        }

        val collected = StringBuilder()
        collectText(root, collected, maxChars = 400)
        val extracted = collected.toString().trim()
        if (eventDebouncer.shouldProcess(pkg, extracted)) {
            screenContextHolder.update(pkg, extracted)
        }
    }

    private fun performAutoFillOrClick(root: AccessibilityNodeInfo, answerText: String) {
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
        if (text.isNotBlank() && OptionMatcher.isSafeMatch(text, targetLower)) {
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

    override fun onInterrupt() {
        screenContextHolder.clear()
    }

    override fun onDestroy() {
        screenContextHolder.clear()
        serviceScope.cancel()
        super.onDestroy()
    }
}
