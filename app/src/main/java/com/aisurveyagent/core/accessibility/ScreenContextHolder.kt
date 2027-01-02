package com.aisurveyagent.core.accessibility

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class ScreenSnapshot(
    val packageName: String = "",
    val extractedText: String = "No screen captured yet",
    val windowId: Int = -1,
    val accessibleElements: List<AccessibleSurveyElement> = emptyList()
)

@Singleton
class ScreenContextHolder @Inject constructor() {
    private val _snapshot = MutableStateFlow(ScreenSnapshot())
    val snapshot: StateFlow<ScreenSnapshot> = _snapshot.asStateFlow()

    fun update(
        packageName: String,
        text: String,
        windowId: Int = -1,
        accessibleElements: List<AccessibleSurveyElement> = emptyList()
    ) {
        if (packageName.isBlank() || text.isBlank() || windowId < 0) {
            clear()
            return
        }
        _snapshot.value = ScreenSnapshot(
            packageName = packageName,
            extractedText = text.take(400),
            windowId = windowId,
            accessibleElements = accessibleElements.take(100)
        )
    }

    fun clear() {
        _snapshot.value = ScreenSnapshot()
    }
}
