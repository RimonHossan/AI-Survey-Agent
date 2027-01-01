package com.aisurveyagent.core.agent

import com.aisurveyagent.core.accessibility.AutoFillCommandBus
import com.aisurveyagent.core.accessibility.ScreenSnapshot
import com.aisurveyagent.core.accessibility.SurveyQuestionDetector
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.overlay.OverlayAction
import com.aisurveyagent.core.overlay.OverlayActionBus
import com.aisurveyagent.core.service.AgentRunState
import com.aisurveyagent.core.service.AgentStateManager
import com.aisurveyagent.domain.model.AuditLogEntry
import com.aisurveyagent.domain.repository.AuditLogRepository
import com.aisurveyagent.domain.repository.UserProfileRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

enum class ProposalStatus {
    IDLE,
    WAITING_APPROVAL,
    APPROVED,
    REJECTED,
    EDIT_REQUESTED
}

data class AgentProposal(
    val question: String = "Waiting for survey question...",
    val proposedAnswer: String = "",
    val source: String = "",
    val status: ProposalStatus = ProposalStatus.IDLE,
    val isAttentionCheck: Boolean = false,
    val confidence: String = "NORMAL",
    val pacingWarning: String = "",
    val sessionApprovedCount: Int = 0
)

@Singleton
class SurveyAgentOrchestrator @Inject constructor(
    private val detector: SurveyQuestionDetector,
    private val hybridAiRouter: HybridAiRouter,
    private val profileRepository: UserProfileRepository,
    private val auditLogRepository: AuditLogRepository,
    private val agentStateManager: AgentStateManager,
    private val overlayActionBus: OverlayActionBus,
    private val autoFillCommandBus: AutoFillCommandBus,
    private val answerCache: SurveyAnswerCache,
    private val quickReplyRuleEngine: QuickReplyRuleEngine,
    private val attentionCheckDetector: AttentionCheckDetector,
    private val pacingGuardrail: SurveyPacingGuardrail
) {
    private val logScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _proposal = MutableStateFlow(AgentProposal())
    val proposal: StateFlow<AgentProposal> = _proposal.asStateFlow()

    suspend fun processScreen(snapshot: ScreenSnapshot) {
        if (agentStateManager.state.value == AgentRunState.EMERGENCY_STOPPED) return
        if (overlayActionBus.isPaused.value) return

        val detected = detector.detect(snapshot) ?: return
        if (_proposal.value.question == detected.questionText &&
            _proposal.value.status == ProposalStatus.WAITING_APPROVAL
        ) {
            return
        }

        pacingGuardrail.recordQuestionShown()
        val isTrap = attentionCheckDetector.isAttentionCheck(detected.questionText)
        val count = pacingGuardrail.getSessionApprovedCount()

        if (!isTrap) {
            val cached = answerCache.getCachedAnswer(detected.questionText)
            if (cached != null) {
                _proposal.value = AgentProposal(
                    question = detected.questionText,
                    proposedAnswer = cached,
                    source = "CACHE_HIT",
                    status = ProposalStatus.WAITING_APPROVAL,
                    isAttentionCheck = false,
                    confidence = attentionCheckDetector.confidenceFor("CACHE_HIT", false),
                    sessionApprovedCount = count
                )
                return
            }

            val ruleAnswer = quickReplyRuleEngine.match(detected.questionText)
            if (ruleAnswer != null) {
                _proposal.value = AgentProposal(
                    question = detected.questionText,
                    proposedAnswer = ruleAnswer,
                    source = "QUICK_RULE",
                    status = ProposalStatus.WAITING_APPROVAL,
                    isAttentionCheck = false,
                    confidence = attentionCheckDetector.confidenceFor("QUICK_RULE", false),
                    sessionApprovedCount = count
                )
                return
            }
        }

        val profile = profileRepository.observeProfile().firstOrNull()
        val result = hybridAiRouter.answerQuestion(detected.questionText, profile)

        _proposal.value = AgentProposal(
            question = detected.questionText,
            proposedAnswer = result.answer,
            source = result.source,
            status = ProposalStatus.WAITING_APPROVAL,
            isAttentionCheck = isTrap,
            confidence = attentionCheckDetector.confidenceFor(result.source, isTrap),
            sessionApprovedCount = count
        )
    }

    fun updateProposedAnswer(editedAnswer: String) {
        _proposal.value = _proposal.value.copy(
            proposedAnswer = editedAnswer,
            status = ProposalStatus.WAITING_APPROVAL
        )
    }

    fun applyOverlayAction(action: OverlayAction) {
        val current = _proposal.value
        var warning = ""
        var approvedCount = current.sessionApprovedCount

        val newStatus = when (action) {
            OverlayAction.APPROVED -> {
                if (pacingGuardrail.isSpeeding()) {
                    val waitSec = pacingGuardrail.remainingSafeSeconds()
                    warning = "⚠️ Answered quickly (recommended wait: ${waitSec}s)"
                }
                if (!current.isAttentionCheck) {
                    answerCache.putApprovedAnswer(current.question, current.proposedAnswer)
                }
                autoFillCommandBus.dispatch(current.proposedAnswer)
                approvedCount = pacingGuardrail.recordApproved()
                ProposalStatus.APPROVED
            }
            OverlayAction.REJECTED -> ProposalStatus.REJECTED
            OverlayAction.EDIT_REQUESTED -> ProposalStatus.EDIT_REQUESTED
            OverlayAction.EMERGENCY_STOPPED -> ProposalStatus.IDLE
            else -> current.status
        }
        _proposal.value = current.copy(
            status = newStatus,
            pacingWarning = warning,
            sessionApprovedCount = approvedCount
        )

        if (action in listOf(
                OverlayAction.APPROVED,
                OverlayAction.REJECTED,
                OverlayAction.EDIT_REQUESTED,
                OverlayAction.EMERGENCY_STOPPED
            )
        ) {
            logScope.launch {
                auditLogRepository.recordLog(
                    AuditLogEntry(
                        question = current.question,
                        proposedAnswer = current.proposedAnswer.ifBlank { "-" },
                        action = action.name,
                        source = current.source.ifBlank { "SYSTEM" }
                    )
                )
            }
        }
    }
}
