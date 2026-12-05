package com.example.data.payroll

import com.example.data.model.ApprovalStatus
import com.example.data.model.PayBreakdown
import com.example.data.model.ShiftStatus
import com.example.data.model.TimeEntry
import com.example.data.model.WeeklyPayStub
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

object PayrollCalculator {

    private const val REGULAR_DAILY_MINUTES = 480L // 8 hours regular before 1.5x overtime

    fun calculatePayBreakdown(
        workedMinutes: Long,
        hourlyRate: Double,
        federalTaxRate: Double,
        stateTaxRate: Double,
        ficaTaxRate: Double
    ): PayBreakdown {
        val safeMinutes = max(0L, workedMinutes)
        val regularMinutes = minOf(safeMinutes, REGULAR_DAILY_MINUTES)
        val overtimeMinutes = max(0L, safeMinutes - REGULAR_DAILY_MINUTES)

        val regularPay = (regularMinutes / 60.0) * hourlyRate
        val overtimePay = (overtimeMinutes / 60.0) * hourlyRate * 1.5
        val gross = roundCurrency(regularPay + overtimePay)

        val federal = roundCurrency(gross * federalTaxRate.coerceIn(0.0, 0.5))
        val state = roundCurrency(gross * stateTaxRate.coerceIn(0.0, 0.25))
        val fica = roundCurrency(gross * ficaTaxRate.coerceIn(0.0, 0.15))
        val totalTaxes = roundCurrency(federal + state + fica)
        val netTakeHome = roundCurrency(max(0.0, gross - totalTaxes))

        return PayBreakdown(
            workedMinutes = safeMinutes,
            regularMinutes = regularMinutes,
            overtimeMinutes = overtimeMinutes,
            grossPay = gross,
            federalTax = federal,
            stateTax = state,
            ficaTax = fica,
            totalTaxes = totalTaxes,
            netTakeHomePay = netTakeHome
        )
    }

    fun buildWeeklyPayStub(
        employeeName: String,
        employeeEmail: String,
        rosterKey: String,
        hourlyRate: Double,
        weekStartDate: String,
        entries: List<TimeEntry>,
        payoutSummaryLabel: String = ""
    ): WeeklyPayStub {
        val weekEntries = entries
            .filter { it.weekStartDate == weekStartDate && it.shiftStatusEnum == ShiftStatus.CLOCKED_OUT }
            .sortedBy { it.clockInMillis }

        val totalWorked = weekEntries.sumOf { it.workedMinutes }
        val totalBreak = weekEntries.sumOf { it.breakDurationMinutes }
        val totalGross = roundCurrency(weekEntries.sumOf { it.grossPay })
        val totalFed = roundCurrency(weekEntries.sumOf { it.federalTax })
        val totalState = roundCurrency(weekEntries.sumOf { it.stateTax })
        val totalFica = roundCurrency(weekEntries.sumOf { it.ficaTax })
        val totalTaxes = roundCurrency(weekEntries.sumOf { it.totalTaxes })
        val totalNet = roundCurrency(weekEntries.sumOf { it.netTakeHomePay })
        val approved = weekEntries.count { it.approvalStatusEnum == ApprovalStatus.APPROVED }
        val pending = weekEntries.count { it.approvalStatusEnum == ApprovalStatus.PENDING }

        return WeeklyPayStub(
            employeeName = employeeName,
            employeeEmail = employeeEmail,
            rosterKey = rosterKey,
            weekStartDate = weekStartDate,
            weekRangeLabel = formatWeekRange(weekStartDate),
            hourlyRate = hourlyRate,
            totalWorkedMinutes = totalWorked,
            totalBreakMinutes = totalBreak,
            totalGrossPay = totalGross,
            totalFederalTax = totalFed,
            totalStateTax = totalState,
            totalFicaTax = totalFica,
            totalTaxes = totalTaxes,
            totalNetTakeHomePay = totalNet,
            approvedCount = approved,
            pendingCount = pending,
            entries = weekEntries,
            payoutSummaryLabel = payoutSummaryLabel
        )
    }

    fun roundCurrency(value: Double): Double =
        (value * 100.0).roundToLong() / 100.0

    fun formatCurrency(amount: Double): String {
        val formatter = NumberFormat.getCurrencyInstance(Locale.US)
        return formatter.format(amount)
    }

    fun formatHoursMinutes(totalMinutes: Long): String {
        val safe = max(0L, totalMinutes)
        val hours = safe / 60
        val mins = safe % 60
        return "${hours}h ${mins.toString().padStart(2, '0')}m"
    }

    fun formatDecimalHours(totalMinutes: Long): String {
        val hours = max(0L, totalMinutes) / 60.0
        return String.format(Locale.US, "%.2f hrs", hours)
    }

    fun formatLiveElapsed(elapsedMillis: Long): String {
        val totalSec = max(0L, elapsedMillis / 1000L)
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    fun formatClockTime(epochMillis: Long): String {
        if (epochMillis <= 0L) return "--:--"
        val fmt = SimpleDateFormat("h:mm a", Locale.US)
        return fmt.format(Date(epochMillis))
    }

    fun formatLiveDigitalClock(epochMillis: Long): String {
        val fmt = SimpleDateFormat("h:mm:ss a", Locale.US)
        return fmt.format(Date(epochMillis))
    }

    fun formatFriendlyDate(epochMillis: Long): String {
        val fmt = SimpleDateFormat("EEEE, MMM d, yyyy", Locale.US)
        return fmt.format(Date(epochMillis))
    }

    fun computeWorkDate(epochMillis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(Date(epochMillis))
    }

    fun computeWeekStartDate(epochMillis: Long): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = epochMillis
        cal.firstDayOfWeek = Calendar.MONDAY
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val daysFromMonday = when (dayOfWeek) {
            Calendar.SUNDAY -> 6
            else -> dayOfWeek - Calendar.MONDAY
        }
        cal.add(Calendar.DAY_OF_YEAR, -daysFromMonday)
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(cal.time)
    }

    fun shiftWeekStart(weekStartDate: String, weeksOffset: Int): String {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val date = parser.parse(weekStartDate) ?: Date()
        val cal = Calendar.getInstance()
        cal.time = date
        cal.add(Calendar.DAY_OF_YEAR, weeksOffset * 7)
        return parser.format(cal.time)
    }

    fun computeWeekEndFridayDate(weekStartDate: String): String {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val start = parser.parse(weekStartDate) ?: return weekStartDate
        val cal = Calendar.getInstance()
        cal.time = start
        cal.add(Calendar.DAY_OF_YEAR, 4) // Monday + 4 days = Friday
        return parser.format(cal.time)
    }

    fun formatWeekRange(weekStartDate: String): String {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val display = SimpleDateFormat("MMM d", Locale.US)
        val displayEnd = SimpleDateFormat("MMM d, yyyy", Locale.US)
        val start = parser.parse(weekStartDate) ?: return weekStartDate
        val cal = Calendar.getInstance()
        cal.time = start
        cal.add(Calendar.DAY_OF_YEAR, 4) // Pay cycle: Monday to Friday
        return "${display.format(start)} – ${displayEnd.format(cal.time)} (Mon–Fri)"
    }

    fun formatShortDayFromWorkDate(workDate: String): String {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val out = SimpleDateFormat("EEE, MMM d", Locale.US)
        val parsed = parser.parse(workDate) ?: return workDate
        return out.format(parsed)
    }
}
