package com.personalfinance.placeholder.presentation.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.domain.analytics.CashflowTrendBucket
import com.personalfinance.placeholder.domain.analytics.CategoryBreakdownItem
import com.personalfinance.placeholder.domain.analytics.PeriodSummary
import com.personalfinance.placeholder.presentation.theme.FinanceTheme
import com.personalfinance.placeholder.presentation.theme.PersonalFinanceTheme

@Composable
fun PeriodSummaryMetricsRow(
    summary: PeriodSummary,
    modifier: Modifier = Modifier
) {
    val semantic = FinanceTheme.semanticColors
    val netColor = when {
        summary.netCashflow > 0L -> semantic.income
        summary.netCashflow < 0L -> semantic.expense
        else -> semantic.neutral
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val isWide = maxWidth >= 360.dp
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isWide) {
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
                        color = netColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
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
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Net Cashflow",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = IdrFormatter.format(summary.netCashflow, includePlusSign = true),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = netColor,
                        maxLines = 1,
                        softWrap = false,
                        autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 16.sp)
                    )
                }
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
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = IdrFormatter.format(amount, includePlusSign = includePlusSign),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 15.sp)
        )
        if (count != null) {
            Text(
                text = "$count tx",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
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
    val yAxisWidth = 44.dp

    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    LegendDot(color = semantic.income, label = "In")
                    LegendDot(color = semantic.expense, label = "Out")
                }
            }

            if (buckets.isEmpty() || maxMagnitude == 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compact) 112.dp else 144.dp)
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
                val chartHeight = if (compact) 144.dp else 184.dp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight),
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Compact Y-axis scale labels
                    Column(
                        modifier = Modifier
                            .width(yAxisWidth)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = formatCompactIdr(maxMagnitude),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 10.sp)
                        )
                        Text(
                            text = formatCompactIdr(maxMagnitude / 2L),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 10.sp)
                        )
                        Text(
                            text = "0",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
                        ) {
                            val count = buckets.size
                            val groupWidth = size.width / count.toFloat()
                            val barWidth = (groupWidth * 0.28f).coerceIn(5.dp.toPx(), 16.dp.toPx())
                            val pairGap = (groupWidth * 0.10f).coerceIn(2.dp.toPx(), 5.dp.toPx())
                            val topPad = 6.dp.toPx()
                            val usableHeight = (size.height - topPad).coerceAtLeast(1f)
                            val zeroStubHeight = 2.dp.toPx()
                            val minPositiveHeight = 5.dp.toPx()

                            // Top, middle, and baseline gridlines
                            drawLine(
                                color = outlineColor.copy(alpha = 0.35f),
                                start = Offset(0f, topPad),
                                end = Offset(size.width, topPad),
                                strokeWidth = 1.dp.toPx()
                            )
                            drawLine(
                                color = outlineColor.copy(alpha = 0.35f),
                                start = Offset(0f, topPad + usableHeight * 0.5f),
                                end = Offset(size.width, topPad + usableHeight * 0.5f),
                                strokeWidth = 1.dp.toPx()
                            )
                            drawLine(
                                color = outlineColor.copy(alpha = 0.85f),
                                start = Offset(0f, size.height),
                                end = Offset(size.width, size.height),
                                strokeWidth = 1.dp.toPx()
                            )

                            buckets.forEachIndexed { index, bucket ->
                                val groupStart = groupWidth * index
                                val centerX = groupStart + groupWidth / 2f
                                if (index == safeSelectedIndex) {
                                    drawRoundRect(
                                        color = outlineColor.copy(alpha = 0.24f),
                                        topLeft = Offset(groupStart + 1.5.dp.toPx(), 0f),
                                        size = Size((groupWidth - 3.dp.toPx()).coerceAtLeast(1f), size.height),
                                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                    )
                                }

                                val barRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                                val leftBarX = centerX - barWidth - pairGap / 2f
                                val rightBarX = centerX + pairGap / 2f

                                if (bucket.income > 0L) {
                                    val rawH = (bucket.income.toFloat() / maxMagnitude.toFloat()) * usableHeight
                                    val h = rawH.coerceAtLeast(minPositiveHeight).coerceAtMost(usableHeight)
                                    drawRoundRect(
                                        color = semantic.income,
                                        topLeft = Offset(leftBarX, size.height - h),
                                        size = Size(barWidth, h),
                                        cornerRadius = barRadius
                                    )
                                } else {
                                    drawRoundRect(
                                        color = outlineColor.copy(alpha = 0.55f),
                                        topLeft = Offset(leftBarX, size.height - zeroStubHeight),
                                        size = Size(barWidth, zeroStubHeight),
                                        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                                    )
                                }

                                if (bucket.expense > 0L) {
                                    val rawH = (bucket.expense.toFloat() / maxMagnitude.toFloat()) * usableHeight
                                    val h = rawH.coerceAtLeast(minPositiveHeight).coerceAtMost(usableHeight)
                                    drawRoundRect(
                                        color = semantic.expense,
                                        topLeft = Offset(rightBarX, size.height - h),
                                        size = Size(barWidth, h),
                                        cornerRadius = barRadius
                                    )
                                } else {
                                    drawRoundRect(
                                        color = outlineColor.copy(alpha = 0.55f),
                                        topLeft = Offset(rightBarX, size.height - zeroStubHeight),
                                        size = Size(barWidth, zeroStubHeight),
                                        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
                        ) {
                            buckets.forEachIndexed { index, _ ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable { selectedIndex = index }
                                )
                            }
                        }
                    }
                }

                // X-axis bucket labels strictly aligned under bar groups
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.width(yAxisWidth + 6.dp))
                    Row(modifier = Modifier.weight(1f)) {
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
                                softWrap = false,
                                autoSize = TextAutoSize.StepBased(
                                    minFontSize = 8.sp,
                                    maxFontSize = 11.sp,
                                    stepSize = 0.5.sp
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 1.dp)
                                    .clickable { selectedIndex = index }
                                    .testTag("chart_x_label_${bucket.key}")
                            )
                        }
                    }
                }

                if (selectedBucket != null) {
                    val selectedNetColor = when {
                        selectedBucket.net > 0L -> semantic.income
                        selectedBucket.net < 0L -> semantic.expense
                        else -> semantic.neutral
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chart_selected_summary"),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedBucket.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Net ${IdrFormatter.format(selectedBucket.net, includePlusSign = true)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = selectedNetColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 13.sp)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "In ${IdrFormatter.format(selectedBucket.income, includePlusSign = true)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = semantic.income,
                                    maxLines = 1,
                                    softWrap = false,
                                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 12.sp),
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Out -${IdrFormatter.format(selectedBucket.expense)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = semantic.expense,
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                    softWrap = false,
                                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 12.sp),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatCompactIdr(amount: Long): String {
    if (amount <= 0L) return "0"
    return when {
        amount >= 1_000_000_000L -> {
            val whole = amount / 1_000_000_000L
            val tenth = ((amount % 1_000_000_000L) / 100_000_000L)
            if (tenth > 0L) "${whole},${tenth}M" else "${whole}M"
        }
        amount >= 1_000_000L -> {
            val whole = amount / 1_000_000L
            val tenth = ((amount % 1_000_000L) / 100_000L)
            if (tenth > 0L) "${whole},${tenth}jt" else "${whole}jt"
        }
        amount >= 1_000L -> "${amount / 1_000L}rb"
        else -> amount.toString()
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
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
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
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "(${item.transactionCount})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.formattedPercentage,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = IdrFormatter.format(item.amount),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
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

@Preview(showBackground = true, widthDp = 360)
@Preview(showBackground = true, widthDp = 320)
@Composable
private fun CashflowBarChartCardPreview() {
    PersonalFinanceTheme(darkTheme = true) {
        CashflowBarChartCard(
            title = "6-Month Cashflow",
            subtitle = "Actual income vs. expense (transfers excluded)",
            buckets = listOf(
                CashflowTrendBucket("2026-07", "Jul 26", 0L, 0L, 1L),
                CashflowTrendBucket("2026-08", "Agu 26", 6_500_000L, 1_850_000L, 2L),
                CashflowTrendBucket("2026-09", "Sep 26", 0L, 420_000L, 3L),
                CashflowTrendBucket("2026-10", "Okt 26", 8_000_000L, 15_000L, 4L),
                CashflowTrendBucket("2026-11", "Nov 26", 7_200_000L, 4_100_000L, 5L),
                CashflowTrendBucket("2026-12", "Des 26", 9_450_000L, 3_625_000L, 6L)
            ),
            compact = true
        )
    }
}
