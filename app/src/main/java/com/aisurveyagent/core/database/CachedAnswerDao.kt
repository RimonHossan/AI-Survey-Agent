package com.aisurveyagent.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface CachedAnswerDao {
    @Query("SELECT * FROM cached_answers")
    suspend fun getAll(): List<CachedAnswerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: CachedAnswerEntity)

    @Query("DELETE FROM cached_answers")
    suspend fun clearAll()
}
