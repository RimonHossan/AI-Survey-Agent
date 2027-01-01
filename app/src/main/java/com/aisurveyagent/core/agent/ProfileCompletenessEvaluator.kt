package com.aisurveyagent.core.agent

import com.aisurveyagent.domain.model.UserProfile

data class ProfileCompleteness(
    val filledFields: Int,
    val totalFields: Int,
    val percent: Int,
    val missingFields: List<String>
)

object ProfileCompletenessEvaluator {
    fun evaluate(profile: UserProfile?): ProfileCompleteness {
        val missing = buildList {
            if (profile?.fullName.isNullOrBlank()) add("Full Name")
            if (profile?.age.isNullOrBlank()) add("Age")
            if (profile?.occupation.isNullOrBlank()) add("Occupation")
            if (profile?.country.isNullOrBlank()) add("Country")
        }
        val total = 4
        val filled = total - missing.size
        val percent = (filled * 100) / total
        return ProfileCompleteness(
            filledFields = filled,
            totalFields = total,
            percent = percent,
            missingFields = missing
        )
    }
}
