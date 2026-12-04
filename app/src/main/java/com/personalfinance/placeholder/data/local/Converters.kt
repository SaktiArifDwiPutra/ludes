package com.personalfinance.placeholder.data.local

import androidx.room.TypeConverter
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.model.CandidateStatus
import com.personalfinance.placeholder.domain.model.CategoryType
import com.personalfinance.placeholder.domain.model.NotificationClassification
import com.personalfinance.placeholder.domain.model.OwnershipConfidence
import com.personalfinance.placeholder.domain.model.PlanStatus
import com.personalfinance.placeholder.domain.model.PlannedItemKind
import com.personalfinance.placeholder.domain.model.PlannedItemStatus
import com.personalfinance.placeholder.domain.model.PlannedPriority
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.model.TransferDirection

class Converters {

    @TypeConverter
    fun fromAccountType(value: AccountType): String = value.name

    @TypeConverter
    fun toAccountType(value: String): AccountType = AccountType.valueOf(value)

    @TypeConverter
    fun fromBalanceMode(value: BalanceMode): String = value.name

    @TypeConverter
    fun toBalanceMode(value: String): BalanceMode = BalanceMode.valueOf(value)

    @TypeConverter
    fun fromCategoryType(value: CategoryType): String = value.name

    @TypeConverter
    fun toCategoryType(value: String): CategoryType = CategoryType.valueOf(value)

    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType = TransactionType.valueOf(value)

    @TypeConverter
    fun fromTransferDirection(value: TransferDirection?): String? = value?.name

    @TypeConverter
    fun toTransferDirection(value: String?): TransferDirection? =
        value?.let { TransferDirection.valueOf(it) }

    @TypeConverter
    fun fromTransactionSource(value: TransactionSource): String = value.name

    @TypeConverter
    fun toTransactionSource(value: String): TransactionSource = TransactionSource.valueOf(value)

    @TypeConverter
    fun fromReviewStatus(value: ReviewStatus): String = value.name

    @TypeConverter
    fun toReviewStatus(value: String): ReviewStatus = ReviewStatus.valueOf(value)

    @TypeConverter
    fun fromNotificationClassification(value: NotificationClassification): String = value.name

    @TypeConverter
    fun toNotificationClassification(value: String): NotificationClassification =
        NotificationClassification.valueOf(value)

    @TypeConverter
    fun fromOwnershipConfidence(value: OwnershipConfidence): String = value.name

    @TypeConverter
    fun toOwnershipConfidence(value: String): OwnershipConfidence =
        OwnershipConfidence.valueOf(value)

    @TypeConverter
    fun fromCandidateStatus(value: CandidateStatus): String = value.name

    @TypeConverter
    fun toCandidateStatus(value: String): CandidateStatus = CandidateStatus.valueOf(value)

    @TypeConverter
    fun fromPlanStatus(value: PlanStatus): String = value.name

    @TypeConverter
    fun toPlanStatus(value: String): PlanStatus = PlanStatus.valueOf(value)

    @TypeConverter
    fun fromPlannedItemKind(value: PlannedItemKind): String = value.name

    @TypeConverter
    fun toPlannedItemKind(value: String): PlannedItemKind = PlannedItemKind.valueOf(value)

    @TypeConverter
    fun fromPlannedPriority(value: PlannedPriority): String = value.name

    @TypeConverter
    fun toPlannedPriority(value: String): PlannedPriority = PlannedPriority.valueOf(value)

    @TypeConverter
    fun fromPlannedItemStatus(value: PlannedItemStatus): String = value.name

    @TypeConverter
    fun toPlannedItemStatus(value: String): PlannedItemStatus = PlannedItemStatus.valueOf(value)
}

