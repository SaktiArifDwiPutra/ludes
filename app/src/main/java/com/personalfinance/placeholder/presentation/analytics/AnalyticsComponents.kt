package com.personalfinance.placeholder.presentation.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.domain.analytics.CashflowTrendBucket
import com.personalfinance.placeholder.domain.analytics.CategoryBreakdownItem
import com.personalfinance.placeholder.domain.analytics.PeriodSummary
import com.personalfinance.placeholder.presentation.theme.FinanceTheme

@Composable
fun PeriodSummaryMetricsRow(
    summary: PeriodSummary,
    modifier: Modifier = Modifier
) {
    val semantic = FinanceTheme.semanticColors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SummaryMetricColumn(
                label = "Income",
                amount = summary.totalIncome,
                count = summary.incomeCount,
                color = semantic.income,
                modifier = Modifier.weight(1f)
            )
            SummaryMetricColumn(
                label = "Expense",
                amount = summary.totalExpense,
                count = summary.expenseCount,
                color = semantic.expense,
                modifier = Modifier.weight(1f)
            )
            SummaryMetricColumn(
                label = "Net",
                amount = summary.netCashflow,
                count = null,
                includePlusSign = true,
                color = when {
                    summary.netCashflow > 0L -> semantic.income
                    summary.netCashflow < 0L -> semantic.expense
                    else -> semantic.neutral
                },
                modifier = Modifier.weight(1f)
            )
        }
        if (summary.excludedTransferCount > 0) {
            Text(
                text = "${summary.excludedTransferCount} internal transfer(s) excluded from cashflow totals",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SummaryMetricColumn(
    label: String,
    amount: Long,
    count: Int?,
    color: Color,
    modifier: Modifier = Modifier,
    includePlusSign: Boolean = false
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = IdrFormatter.format(amount, includePlusSign = includePlusSign),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (count != null) {
            Text(
                text = "$count tx",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun CashflowBarChartCard(
    title: String,
    subtitle: String?,
    buckets: List<CashflowTrendBucket>,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val semantic = FinanceTheme.semanticColors
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val defaultIndex = remember(buckets) {
        val lastActive = buckets.indexOfLast { it.income > 0L || it.expense > 0L }
        if (lastActive >= 0) lastActive else (buckets.lastIndex.coerceAtLeast(0))
    }
    var selectedIndex by remember(buckets) { mutableIntStateOf(defaultIndex) }
    val safeSelectedIndex = selectedIndex.coerceIn(0, (buckets.size - 1).coerceAtLeast(0))
    val selectedBucket = buckets.getOrNull(safeSelectedIndex)
    val maxMagnitude = buckets.maxOfOrNull { maxOf(it.income, it.expense) } ?: 0L

    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = semantic.income, label = "In")
                    LegendDot(color = semantic.expense, label = "Out")
                }
            }

            if (buckets.isEmpty() || maxMagnitude == 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compact) 110.dp else 140.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No recorded income or expense activity in this period.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                val chartHeight = if (compact) 128.dp else 168.dp
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(chartHeight)
                    ) {
                        val count = buckets.size
                        val groupWidth = size.width / count.toFloat()
                        val barWidth = (groupWidth * 0.24f).coerceIn(6.dp.toPx(), 18.dp.toPx())
                        val pairGap = (groupWidth * 0.08f).coerceAtLeast(2.dp.toPx())
                        val topPad = 6.dp.toPx()
                        val usableHeight = (size.height - topPad).coerceAtLeast(1f)

                        // Baseline and mid gridlines
                        drawLine(
                            color = outlineColor,
                            start = Offset(0f, size.height),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                        drawLine(
                            color = outlineColor.copy(alpha = 0.45f),
                            start = Offset(0f, topPad + usableHeight * 0.5f),
                            end = Offset(size.width, topPad + usableHeight * 0.5f),
                            strokeWidth = 1.dp.toPx()
                        )

                        buckets.forEachIndexed { index, bucket ->
                            val centerX = groupWidth * index + groupWidth / 2f
                            if (index == safeSelectedIndex) {
                                drawRoundRect(
                                    color = outlineColor.copy(alpha = 0.22f),
                                    topLeft = Offset(groupWidth * index + 2.dp.toPx(), 0f),
                                    size = Size((groupWidth - 4.dp.toPx()).coerceAtLeast(1f), size.height),
                                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                                )
                            }

                            val incomeHeight = (bucket.income.toFloat() / maxMagnitude.toFloat()) * usableHeight
                            val expenseHeight = (bucket.expense.toFloat() / maxMagnitude.toFloat()) * usableHeight
                            val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())

                            if (incomeHeight > 0f) {
                                val h = incomeHeight.coerceAtLeast(3.dp.toPx())
                                drawRoundRect(
                                    color = semantic.income,
                                    topLeft = Offset(centerX - barWidth - pairGap / 2f, size.height - h),
                                    size = Size(barWidth, h),
                                    cornerRadius = radius
                                )
                            }
                            if (expenseHeight > 0f) {
                                val h = expenseHeight.coerceAtLeast(3.dp.toPx())
                                drawRoundRect(
                                    color = semantic.expense,
                                    topLeft = Offset(centerX + pairGap / 2f, size.height - h),
                                    size = Size(barWidth, h),
                                    cornerRadius = radius
                                )
                            }
                        }
                    }

                    // Transparent clickable columns over buckets so users can inspect any bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(chartHeight)
                    ) {
                        buckets.forEachIndexed { index, bucket ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(chartHeight)
                                    .clickable { selectedIndex = index }
                            )
                        }
                    }
                }

                // Bucket labels aligned beneath columns
                Row(modifier = Modifier.fillMaxWidth()) {
                    buckets.forEachIndexed { index, bucket ->
                        Text(
                            text = bucket.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (index == safeSelectedIndex) FontWeight.Bold else FontWeight.Normal,
                            color = if (index == safeSelectedIndex) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedIndex = index }
                        )
                    }
                }

                if (selectedBucket != null) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedBucket.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = IdrFormatter.format(selectedBucket.income, includePlusSign = true),
                                style = MaterialTheme.typography.labelMedium,
                                color = semantic.income
                            )
                            Text(
                                text = "-${IdrFormatter.format(selectedBucket.expense)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = semantic.expense
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun CategoryBreakdownList(
    items: List<CategoryBreakdownItem>,
    emptyMessage: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (items.isEmpty()) {
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            items.forEach { item ->
                val catColor = Color(item.colorHex.toInt())
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(catColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.categoryName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "(${item.transactionCount})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = item.formattedPercentage,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = IdrFormatter.format(item.amount),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        shape = RoundedCornerShape(3.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(item.shareFraction.coerceIn(0.02f, 1f))
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(catColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

