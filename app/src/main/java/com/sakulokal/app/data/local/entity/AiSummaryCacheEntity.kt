package com.sakulokal.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.sakulokal.app.domain.model.AiPeriodType

@Entity(tableName = "ai_summary_cache")
data class AiSummaryCacheEntity(
    @PrimaryKey val cacheKey: String,
    val periodType: AiPeriodType,
    val rangeStartMillis: Long,
    val rangeEndMillis: Long,
    val overviewSummary: String,
    val mostExtravagantPoint: String,
    val mostFrugalPoint: String,
    val whatToKeepPoint: String,
    val whatToChangePoint: String,
    val isAiGenerated: Boolean,
    val updatedAtMillis: Long,
    val updatedDateKey: String
)
