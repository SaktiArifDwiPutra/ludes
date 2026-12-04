package com.personalfinance.placeholder.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.personalfinance.placeholder.domain.model.PlanStatus

@Entity(
    tableName = "financial_plans",
    indices = [
        Index(value = ["periodYear", "periodMonth"]),
        Index(value = ["status"]),
        Index(value = ["isPrimary"])
    ]
)
data class FinancialPlanEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val periodYear: Int,
    val periodMonth: Int,
    val startDateMillis: Long,
    val endDateMillis: Long,
    val startingFunds: Long,
    val status: PlanStatus,
    val isPrimary: Boolean,
    val parentPlanId: String?,
    val livingBudgetAmount: Long,
    val emergencyReserveAmount: Long,
    val rolloverEnabled: Boolean,
    val rolloverAmount: Long,
    val livingBudgetCategoryIdsCsv: String,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long
)

