package com.aisurveyagent.core.agent

import com.aisurveyagent.core.accessibility.AutoFillCommandBus
import com.aisurveyagent.core.accessibility.ScreenSnapshot
import com.aisurveyagent.core.accessibility.SurveyQuestionDetector
import com.aisurveyagent.core.ai.AiErrorCategory
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.ai.PiiRedactionAudit
import com.aisurveyagent.core.overlay.OverlayAction
import com.aisurveyagent.core.overlay.OverlayActionBus
import com.aisurveyagent.core.service.AgentRunState
import com.aisurveyagent.core.service.AgentStateManager
import com.aisurveyagent.domain.model.AuditLogEntry
import com.aisurveyagent.domain.model.UserProfile
import com.aisurveyagent.domain.repository.AuditLogRepository
import com.aisurveyagent.domain.repository.UserProfileRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.CopyOnWriteArraySet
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
    val sessionApprovedCount: Int = 0,
    val questionType: String = "OPEN_ENDED",
    val dailyApprovedCount: Int = 0,
    val dailyGoal: Int = 20,
    val qualityNote: String = "",
    val breakReminder: String = "",
    val privacyBadge: String = "",
    val errorNote: String = "",
    val profileId: String = "default",
    val sourcePackageName: String = "",
    val sourceWindowId: Int = -1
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
    private val pacingGuardrail: SurveyPacingGuardrail,
    private val questionTypeClassifier: QuestionTypeClassifier,
    private val dailyGoalTracker: DailyGoalTracker,
    private val breakReminder: SurveyBreakReminder
) {
    private val logScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = CopyOnWriteArraySet<Job>()

    private val _proposal = MutableStateFlow(AgentProposal())
    val proposal: StateFlow<AgentProposal> = _proposal.asStateFlow()

    init {
        agentStateManager.registerEmergencyStopListener {
            cancelAllActiveRequests()
        }
    }

    private fun isStoppedOrPaused(): Boolean {
        return agentStateManager.state.value == AgentRunState.EMERGENCY_STOPPED ||
            overlayActionBus.isPaused.value
    }

    fun resolveProfileId(profile: UserProfile?): String {
        return profile?.let { "profile_${it.id}" } ?: "default"
    }

    fun cancelAllActiveRequests() {
        val snapshot = activeJobs.toList()
        activeJobs.clear()
        snapshot.forEach { it.cancel() }
    }

    fun activeRequestCount(): Int = activeJobs.size

    suspend fun processScreen(snapshot: ScreenSnapshot) {
        if (isStoppedOrPaused()) return

        val detected = detector.detect(snapshot) ?: return
        val profile = profileRepository.observeProfile().firstOrNull()
        val activeProfileId = resolveProfileId(profile)

        if (_proposal.value.question == detected.questionText &&
            _proposal.value.profileId == activeProfileId &&
            _proposal.value.status == ProposalStatus.WAITING_APPROVAL
        ) {
            return
        }

        pacingGuardrail.recordQuestionShown()
        val qType = questionTypeClassifier.classify(detected.questionText)
        val isTrap = (qType == QuestionType.ATTENTION_CHECK)
        val count = pacingGuardrail.getSessionApprovedCount()
        val todayCount = dailyGoalTracker.getTodayCount()
        val goal = dailyGoalTracker.getDailyGoal()

        if (!isTrap) {
            val cached = answerCache.getCachedAnswer(detected.questionText, activeProfileId)
            if (cached != null) {
                if (isStoppedOrPaused()) return
                _proposal.value = AgentProposal(
                    question = detected.questionText,
                    proposedAnswer = cached,
                    source = "CACHE_HIT",
                    status = ProposalStatus.WAITING_APPROVAL,
                    isAttentionCheck = false,
                    confidence = attentionCheckDetector.confidenceFor("CACHE_HIT", false),
                    sessionApprovedCount = count,
                    questionType = qType.name,
                    dailyApprovedCount = todayCount,
                    dailyGoal = goal,
                    qualityNote = AnswerSanitizer.evaluateQualityNote(cached, qType),
                    profileId = activeProfileId,
                    sourcePackageName = snapshot.packageName,
                    sourceWindowId = snapshot.windowId
                )
                return
            }

            val ruleAnswer = quickReplyRuleEngine.match(detected.questionText)
            if (ruleAnswer != null) {
                if (isStoppedOrPaused()) return
                _proposal.value = AgentProposal(
                    question = detected.questionText,
                    proposedAnswer = ruleAnswer,
                    source = "QUICK_RULE",
                    status = ProposalStatus.WAITING_APPROVAL,
                    isAttentionCheck = false,
                    confidence = attentionCheckDetector.confidenceFor("QUICK_RULE", false),
                    sessionApprovedCount = count,
                    questionType = qType.name,
                    dailyApprovedCount = todayCount,
                    dailyGoal = goal,
                    qualityNote = AnswerSanitizer.evaluateQualityNote(ruleAnswer, qType),
                    profileId = activeProfileId,
                    sourcePackageName = snapshot.packageName,
                    sourceWindowId = snapshot.windowId
                )
                return
            }
        }

        val currentJob = currentCoroutineContext()[Job]
        if (currentJob != null) activeJobs.add(currentJob)
        try {
            if (isStoppedOrPaused()) return
            val result = hybridAiRouter.answerQuestion(detected.questionText, profile, qType)

            if (!currentCoroutineContext().isActive || isStoppedOrPaused()) return

            val cleanAnswer = AnswerSanitizer.sanitize(result.answer)
            val privacyBadge = PiiRedactionAudit.formatPrivacyBadge(result.redactedPrompt)
            val errorNote = if (result.errorCategory != AiErrorCategory.NONE) {
                result.errorCategory.userMessage
            } else {
                ""
            }

            _proposal.value = AgentProposal(
                question = detected.questionText,
                proposedAnswer = cleanAnswer,
                source = result.source,
                status = ProposalStatus.WAITING_APPROVAL,
                isAttentionCheck = isTrap,
                confidence = attentionCheckDetector.confidenceFor(result.source, isTrap),
                sessionApprovedCount = count,
                questionType = qType.name,
                dailyApprovedCount = todayCount,
                dailyGoal = goal,
                qualityNote = AnswerSanitizer.evaluateQualityNote(cleanAnswer, qType),
                privacyBadge = privacyBadge,
                errorNote = errorNote,
                profileId = activeProfileId,
                sourcePackageName = snapshot.packageName,
                    sourceWindowId = snapshot.windowId
            )
        } finally {
            if (currentJob != null) activeJobs.remove(currentJob)
        }
    }

    fun updateProposedAnswer(editedAnswer: String) {
        if (agentStateManager.state.value == AgentRunState.EMERGENCY_STOPPED) return
        val current = _proposal.value
        val qType = runCatching { QuestionType.valueOf(current.questionType) }.getOrDefault(QuestionType.OPEN_ENDED)
        _proposal.value = current.copy(
            proposedAnswer = editedAnswer,
            status = ProposalStatus.WAITING_APPROVAL,
            qualityNote = AnswerSanitizer.evaluateQualityNote(editedAnswer, qType)
        )
    }

    suspend fun regenerateCurrentProposal() {
        if (isStoppedOrPaused()) return
        val current = _proposal.value
        if (current.status == ProposalStatus.IDLE || current.question.isBlank()) return

        val currentJob = currentCoroutineContext()[Job]
        if (currentJob != null) activeJobs.add(currentJob)
        try {
            val qType = questionTypeClassifier.classify(current.question)
            val isTrap = (qType == QuestionType.ATTENTION_CHECK)
            val profile = profileRepository.observeProfile().firstOrNull()
            val activeProfileId = resolveProfileId(profile)
            val result = hybridAiRouter.answerQuestion(current.question, profile, qType)

            if (!currentCoroutineContext().isActive || isStoppedOrPaused()) return

            val cleanAnswer = AnswerSanitizer.sanitize(result.answer)
            val privacyBadge = PiiRedactionAudit.formatPrivacyBadge(result.redactedPrompt)
            val errorNote = if (result.errorCategory != AiErrorCategory.NONE) {
                result.errorCategory.userMessage
            } else {
                ""
            }

            _proposal.value = current.copy(
                proposedAnswer = cleanAnswer,
                source = result.source,
                status = ProposalStatus.WAITING_APPROVAL,
                isAttentionCheck = isTrap,
                confidence = attentionCheckDetector.confidenceFor(result.source, isTrap),
                questionType = qType.name,
                qualityNote = AnswerSanitizer.evaluateQualityNote(cleanAnswer, qType),
                privacyBadge = privacyBadge,
                errorNote = errorNote,
                profileId = activeProfileId
            )
        } finally {
            if (currentJob != null) activeJobs.remove(currentJob)
        }
    }

    fun resetSession() {
        cancelAllActiveRequests()
        pacingGuardrail.resetSession()
        breakReminder.reset()
        _proposal.value = AgentProposal(
            dailyApprovedCount = dailyGoalTracker.getTodayCount(),
            dailyGoal = dailyGoalTracker.getDailyGoal()
        )
    }

    fun applyOverlayAction(action: OverlayAction) {
        if (action == OverlayAction.EMERGENCY_STOPPED) {
            agentStateManager.emergencyStop()
            cancelAllActiveRequests()
        }
        if (agentStateManager.state.value == AgentRunState.EMERGENCY_STOPPED &&
            action == OverlayAction.APPROVED
        ) {
            return
        }

        val current = _proposal.value
        var warning = ""
        var reminderMsg = ""
        var approvedCount = current.sessionApprovedCount

        val newStatus = when (action) {
            OverlayAction.APPROVED -> {
                if (pacingGuardrail.isSpeeding()) {
                    val waitSec = pacingGuardrail.remainingSafeSeconds()
                    warning = "⚠️ Answered quickly (recommended wait: ${waitSec}s)"
                }
                if (!current.isAttentionCheck) {
                    answerCache.putApprovedAnswer(
                        question = current.question,
                        answer = current.proposedAnswer,
                        profileId = current.profileId
                    )
                }
                autoFillCommandBus.dispatch(
                    answerText = current.proposedAnswer,
                    targetPackageName = current.sourcePackageName,
                    targetWindowId = current.sourceWindowId
                )
                approvedCount = pacingGuardrail.recordApproved()
                dailyGoalTracker.recordApproval()
                reminderMsg = breakReminder.recordApprovalAndCheck()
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
            sessionApprovedCount = approvedCount,
            dailyApprovedCount = dailyGoalTracker.getTodayCount(),
            dailyGoal = dailyGoalTracker.getDailyGoal(),
            breakReminder = reminderMsg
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
