package com.aisurveyagent.core.accessibility

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class ScreenSnapshot(
    val packageName: String = "",
    val extractedText: String = "No screen captured yet"
)

@Singleton
class ScreenContextHolder @Inject constructor() {
    private val _snapshot = MutableStateFlow(ScreenSnapshot())
    val snapshot: StateFlow<ScreenSnapshot> = _snapshot.asStateFlow()

    fun update(packageName: String, text: String) {
        _snapshot.value = ScreenSnapshot(packageName, text)
    }
}
