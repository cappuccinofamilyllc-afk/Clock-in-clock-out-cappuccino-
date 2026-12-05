package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TimeEntry
import com.example.data.payroll.PayrollCalculator
import com.example.ui.theme.BreakAmber
import com.example.ui.theme.CremaGold
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SageGreen
import com.example.ui.theme.TerracottaRed
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.max

@Composable
fun GrossNetTakeHomeChartCard(
    title: String,
    subtitle: String,
    grossPay: Double,
    federalTax: Double,
    stateTax: Double,
    ficaTax: Double,
    totalTaxes: Double,
    netTakeHomePay: Double,
    modifier: Modifier = Modifier
) {
    val safeGross = max(0.01, grossPay)
    val netRatio by animateFloatAsState(
        targetValue = (netTakeHomePay / safeGross).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.8f),
        label = "netRatio"
    )
    val fedRatio by animateFloatAsState(
        targetValue = (federalTax / safeGross).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.8f),
        label = "fedRatio"
    )
    val stateRatio by animateFloatAsState(
        targetValue = (stateTax / safeGross).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.8f),
        label = "stateRatio"
    )
    val ficaRatio by animateFloatAsState(
        targetValue = (ficaTax / safeGross).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.8f),
        label = "ficaRatio"
    )

    val takeHomePercent = if (grossPay > 0.0) ((netTakeHomePay / grossPay) * 100.0).toInt() else 0

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        text = "$takeHomePercent% Take-Home",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Donut Ring + Gross/Net/Take-Home Comparative Bars
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    modifier = Modifier.size(122.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant
                    Canvas(modifier = Modifier.size(122.dp)) {
                        val strokeWidth = 16.dp.toPx()
                        val inset = strokeWidth / 2f
                        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                        val topLeft = Offset(inset, inset)

                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth)
                        )

                        var startAngle = -90f
                        val segments = listOf(
                            SageGreen to (netRatio * 360f),
                            TerracottaRed to (fedRatio * 360f),
                            BreakAmber to (stateRatio * 360f),
                            CremaGold to (ficaRatio * 360f)
                        )
                        segments.forEach { (color, sweep) ->
                            if (sweep > 0.5f) {
                                drawArc(
                                    color = color,
                                    startAngle = startAngle,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                )
                                startAngle += sweep
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "TAKE-HOME",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = PayrollCalculator.formatCurrency(netTakeHomePay),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = SageGreen
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PayComparisonBarRow(
                        label = "Gross Pay",
                        amount = grossPay,
                        fraction = if (grossPay > 0.0) 1f else 0f,
                        barColor = CremaGold
                    )
                    PayComparisonBarRow(
                        label = "Net After Taxes",
                        amount = netTakeHomePay,
                        fraction = netRatio,
                        barColor = SageGreen
                    )
                    PayComparisonBarRow(
                        label = "Tax Withheld",
                        amount = totalTaxes,
                        fraction = (totalTaxes / safeGross).toFloat().coerceIn(0f, 1f),
                        barColor = TerracottaRed
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            // Tax Legend Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TaxChipLegend("Federal", federalTax, TerracottaRed)
                TaxChipLegend("State", stateTax, BreakAmber)
                TaxChipLegend("FICA", ficaTax, CremaGold)
            }
        }
    }
}

@Composable
private fun PayComparisonBarRow(
    label: String,
    amount: Double,
    fraction: Float,
    barColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = PayrollCalculator.formatCurrency(amount),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        val track = MaterialTheme.colorScheme.surfaceVariant
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        ) {
            drawRoundRect(
                color = track,
                size = size,
                cornerRadius = CornerRadius(4.dp.toPx())
            )
            val fillWidth = (size.width * fraction.coerceIn(0f, 1f)).coerceAtLeast(
                if (amount > 0.0) 4.dp.toPx() else 0f
            )
            drawRoundRect(
                color = barColor,
                size = Size(fillWidth, size.height),
                cornerRadius = CornerRadius(4.dp.toPx())
            )
        }
    }
}

@Composable
private fun TaxChipLegend(
    label: String,
    amount: Double,
    dotColor: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(dotColor, CircleShape)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = PayrollCalculator.formatCurrency(amount),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun BreakCountdownRing(
    elapsedBreakMillis: Long,
    scheduledMinutes: Long = 60L,
    modifier: Modifier = Modifier
) {
    val scheduledMillis = scheduledMinutes * 60_000L
    val remainingMillis = max(0L, scheduledMillis - elapsedBreakMillis)
    val progress = (elapsedBreakMillis.toFloat() / scheduledMillis.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = spring(dampingRatio = 0.85f),
        label = "breakProgress"
    )
    val isOvertimeBreak = elapsedBreakMillis > scheduledMillis
    val ringColor = if (isOvertimeBreak) TerracottaRed else BreakAmber
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Box(
        modifier = modifier.size(164.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(164.dp)) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = animatedProgress * 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (isOvertimeBreak) "BREAK ENDED" else "1-HR BREAK LEFT",
                style = MaterialTheme.typography.labelSmall,
                color = ringColor,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = PayrollCalculator.formatLiveElapsed(remainingMillis),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Taken: ${PayrollCalculator.formatLiveElapsed(elapsedBreakMillis)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun WeeklyDailyHoursBarChart(
    weekStartDate: String,
    entries: List<TimeEntry>,
    modifier: Modifier = Modifier
) {
    val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri")
    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val startCal = Calendar.getInstance().apply {
        time = parser.parse(weekStartDate) ?: time
    }

    val weekdayDates = (0..4).map { offset ->
        val c = (startCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
        parser.format(c.time)
    }
    val dailyHours = weekdayDates.map { dateStr ->
        val mins = entries.filter { it.workDate == dateStr }.sumOf { it.workedMinutes }
        mins / 60.0
    }
    val weekendHours = entries
        .filter { it.workDate !in weekdayDates }
        .sumOf { it.workedMinutes } / 60.0
    val maxHours = max(8.0, dailyHours.maxOrNull() ?: 8.0)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Daily Hours (Mon – Fri)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = String.format(Locale.US, "%.1f hrs total", dailyHours.sum() + weekendHours),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            if (weekendHours > 0.0) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = String.format(Locale.US, "Includes %.1f hrs outside Mon–Fri cycle", weekendHours),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                dailyHours.forEachIndexed { idx, hrs ->
                    val fraction = (hrs / maxHours).toFloat().coerceIn(0f, 1f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (hrs > 0.0) String.format(Locale.US, "%.1f", hrs) else "",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val barColor = if (hrs > 8.0) CremaGold else SageGreen
                        val emptyColor = MaterialTheme.colorScheme.surfaceVariant
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(68.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                drawRoundRect(
                                    color = emptyColor,
                                    size = size,
                                    cornerRadius = CornerRadius(6.dp.toPx())
                                )
                                if (hrs > 0.0) {
                                    val barHeight = (size.height * fraction).coerceAtLeast(8.dp.toPx())
                                    drawRoundRect(
                                        color = barColor,
                                        topLeft = Offset(0f, size.height - barHeight),
                                        size = Size(size.width, barHeight),
                                        cornerRadius = CornerRadius(6.dp.toPx())
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = dayLabels[idx],
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
