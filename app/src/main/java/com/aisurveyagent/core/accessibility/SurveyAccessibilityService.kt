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
import kotlinx.coroutines.Job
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
    @Inject lateinit var autoFillExecutionPolicy: AutoFillExecutionPolicy
    @Inject lateinit var overlayActionBus: OverlayActionBus

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var commandCollectionJob: Job? = null
    private var pauseStateCollectionJob: Job? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        eventDebouncer.reset()
        screenContextHolder.clear()
        pauseStateCollectionJob?.cancel()
        pauseStateCollectionJob = serviceScope.launch {
            overlayActionBus.isPaused.collect { paused ->
                if (paused) {
                    screenContextHolder.clear()
                    eventDebouncer.reset()
                }
            }
        }
        commandCollectionJob?.cancel()
        commandCollectionJob = serviceScope.launch {
            autoFillCommandBus.commands.collect { cmd ->
                val stoppedBeforeWindowRead =
                    agentStateManager.state.value == AgentRunState.EMERGENCY_STOPPED
                if (!AutoFillCommandObservationPolicy.shouldReadActiveWindow(
                        isPaused = overlayActionBus.isPaused.value,
                        emergencyStopped = stoppedBeforeWindowRead
                    )
                ) return@collect

                // Do not even obtain the active accessibility window for a command
                // received while Pause or Emergency Stop is active.
                val root = rootInActiveWindow ?: return@collect
                val activePackage = root.packageName?.toString().orEmpty()
                if (!autoFillExecutionPolicy.canExecute(
                        command = cmd,
                        activePackageName = activePackage,
                        activeWindowId = root.windowId,
                        nowMillis = System.currentTimeMillis(),
                        emergencyStopped = agentStateManager.state.value == AgentRunState.EMERGENCY_STOPPED
                    )
                ) return@collect

                // Recheck immediately before touching any target nodes. This keeps
                // the final action fail-closed if control state changed meanwhile.
                if (!AutoFillCommandObservationPolicy.shouldReadActiveWindow(
                        isPaused = overlayActionBus.isPaused.value,
                        emergencyStopped = agentStateManager.state.value == AgentRunState.EMERGENCY_STOPPED
                    )
                ) return@collect
                performAutoFillOrClick(root, cmd.answerText)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!AccessibilityObservationPolicy.shouldObserve(
                isPaused = overlayActionBus.isPaused.value,
                emergencyStopped = agentStateManager.state.value == AgentRunState.EMERGENCY_STOPPED
            )
        ) {
            screenContextHolder.clear()
            eventDebouncer.reset()
            return
        }
        val root = rootInActiveWindow
        if (root == null) {
            screenContextHolder.clear()
            eventDebouncer.reset()
            return
        }
        val pkg = root.packageName?.toString().orEmpty()
        if (pkg.isBlank() || pkg == packageName) {
            screenContextHolder.clear()
            eventDebouncer.reset()
            return
        }
        if (SensitiveAppShield.isSensitivePackage(pkg)) {
            screenContextHolder.clear()
            eventDebouncer.reset()
            if (!overlayActionBus.isPaused.value) overlayActionBus.emit(OverlayAction.PAUSED)
            return
        }
        if (!appAllowlist.isAllowed(pkg)) {
            screenContextHolder.clear()
            eventDebouncer.reset()
            return
        }

        val collected = StringBuilder()
        val elements = mutableListOf<AccessibleSurveyElement>()
        collectAccessibleContext(root, collected, elements)
        val extracted = collected.toString().trim()
        if (eventDebouncer.shouldProcess(pkg, extracted, windowId = root.windowId)) {
            screenContextHolder.update(pkg, extracted, root.windowId, elements)
        } else {
            val previous = screenContextHolder.snapshot.value
            if (previous.packageName != pkg || previous.windowId != root.windowId ||
                previous.extractedText != extracted
            ) screenContextHolder.clear()
        }
    }

    private fun performAutoFillOrClick(root: AccessibilityNodeInfo, answerText: String) {
        val editableNodes = mutableListOf<AccessibilityNodeInfo>()
        collectEditableNodes(root, editableNodes)

        // Never reinterpret a failed or ambiguous text-field route as an
        // option-selection request. Option matching is allowed only when the
        // active tree contains no editable target at all.
        if (editableNodes.isNotEmpty()) {
            if (AutoFillTargetPolicy.shouldUseEditableTarget(editableNodes.size)) {
                val args = Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, answerText)
                }
                editableNodes.single().performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            }
            return
        }

        if (!AutoFillTargetPolicy.shouldSearchOptionFallback(editableNodes.size)) return
        val matchingOption = findMatchingClickableNode(root, answerText.lowercase())
        if (matchingOption != null) matchingOption.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun collectEditableNodes(
        node: AccessibilityNodeInfo?,
        matches: MutableList<AccessibilityNodeInfo>
    ) {
        if (node == null || matches.size > 1) return
        if (node.isEditable && node.isFocusable) matches += node
        for (index in 0 until node.childCount) {
            if (matches.size > 1) return
            collectEditableNodes(node.getChild(index), matches)
        }
    }

    private fun findMatchingClickableNode(
        node: AccessibilityNodeInfo?,
        targetLower: String
    ): AccessibilityNodeInfo? {
        if (node == null) return null
        val text = node.text?.toString()?.lowercase().orEmpty()
        if (text.isNotBlank() && OptionMatcher.isSafeMatch(text, targetLower)) {
            var clickable: AccessibilityNodeInfo? = node
            var checkableFound = node.isCheckable
            while (clickable != null && !clickable.isClickable) {
                clickable = clickable.parent
                if (clickable?.isCheckable == true) checkableFound = true
            }
            if (clickable != null &&
                AutoFillTargetPolicy.shouldClickOption(isCheckable = checkableFound, isClickable = true)
            ) return clickable
        }
        for (index in 0 until node.childCount) {
            val found = findMatchingClickableNode(node.getChild(index), targetLower)
            if (found != null) return found
        }
        return null
    }

    private fun collectAccessibleContext(
        node: AccessibilityNodeInfo?,
        text: StringBuilder,
        elements: MutableList<AccessibleSurveyElement>,
        depth: Int = 0
    ) {
        if (node == null || depth > MAX_ACCESSIBILITY_DEPTH ||
            text.length >= MAX_SCREEN_TEXT_CHARS || elements.size >= MAX_ACCESSIBILITY_ELEMENTS
        ) return

        val nodeText = node.text?.toString().orEmpty()
        if (nodeText.isNotBlank()) {
            if (text.isNotEmpty()) text.append(" | ")
            text.append(nodeText.take(MAX_SCREEN_TEXT_CHARS - text.length))
        }
        val description = node.contentDescription?.toString().orEmpty()
        val hint = node.hintText?.toString().orEmpty()
        val className = node.className?.toString().orEmpty()
        val resourceId = node.viewIdResourceName.orEmpty()
        if (nodeText.isNotBlank() || description.isNotBlank() || hint.isNotBlank() ||
            node.isEditable || node.isCheckable || node.isClickable
        ) {
            elements += AccessibleSurveyElement(
                text = nodeText.take(MAX_ELEMENT_TEXT_CHARS),
                contentDescription = description.take(MAX_ELEMENT_TEXT_CHARS),
                hintText = hint.take(MAX_ELEMENT_TEXT_CHARS),
                className = className.take(MAX_ELEMENT_TEXT_CHARS),
                viewIdResourceName = resourceId.take(MAX_ELEMENT_TEXT_CHARS),
                isEditable = node.isEditable,
                isCheckable = node.isCheckable,
                isClickable = node.isClickable,
                isScrollable = node.isScrollable
            )
        }
        for (index in 0 until node.childCount) {
            if (text.length >= MAX_SCREEN_TEXT_CHARS || elements.size >= MAX_ACCESSIBILITY_ELEMENTS) break
            collectAccessibleContext(node.getChild(index), text, elements, depth + 1)
        }
    }

    override fun onInterrupt() {
        screenContextHolder.clear()
        eventDebouncer.reset()
    }

    override fun onDestroy() {
        screenContextHolder.clear()
        eventDebouncer.reset()
        commandCollectionJob?.cancel()
        commandCollectionJob = null
        pauseStateCollectionJob?.cancel()
        pauseStateCollectionJob = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val MAX_ACCESSIBILITY_DEPTH = 10
        const val MAX_ACCESSIBILITY_ELEMENTS = 100
        const val MAX_SCREEN_TEXT_CHARS = 400
        const val MAX_ELEMENT_TEXT_CHARS = 160
    }
}
