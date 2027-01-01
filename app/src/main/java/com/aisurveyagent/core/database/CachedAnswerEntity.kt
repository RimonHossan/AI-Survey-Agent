package com.aisurveyagent.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_answers")
data class CachedAnswerEntity(
    @PrimaryKey val normalizedQuestion: String,
    val answer: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)
