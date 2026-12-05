package com.example.data.payroll

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.BankDetails
import com.example.data.model.CappuccinoRosterDefaults
import com.example.data.model.WeeklyPayStub
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AdminBankPayoutRow(
    val stub: WeeklyPayStub,
    val bankDetails: BankDetails?
)

object PayStubExporter {

    private fun getExportDir(context: Context): File {
        val dir = File(context.cacheDir, "paystubs")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun exportWeeklyPayStubPdf(context: Context, stub: WeeklyPayStub): Result<File> {
        return try {
            val pdf = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            val espresso = Color.rgb(44, 26, 17)
            val crema = Color.rgb(196, 122, 60)
            val sage = Color.rgb(37, 122, 84)
            val terracotta = Color.rgb(184, 59, 50)
            val parchment = Color.rgb(250, 246, 241)
            val muted = Color.rgb(107, 83, 68)

            // Header Banner
            val bannerPaint = Paint().apply { color = espresso }
            canvas.drawRect(0f, 0f, 595f, 110f, bannerPaint)

            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 22f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                isAntiAlias = true
            }
            val subTitlePaint = Paint().apply {
                color = Color.rgb(230, 169, 114)
                textSize = 12f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            }
            canvas.drawText(CappuccinoRosterDefaults.COMPANY_NAME, 36f, 48f, titlePaint)
            canvas.drawText("WEEKLY PAY STUB STATEMENT • MON – FRI PAY CYCLE", 36f, 70f, subTitlePaint)

            val periodPaint = Paint().apply {
                color = Color.rgb(245, 238, 230)
                textSize = 11f
                isAntiAlias = true
            }
            canvas.drawText("Pay Period: ${stub.weekRangeLabel}", 36f, 92f, periodPaint)
            val generatedDate = SimpleDateFormat("MMM d, yyyy h:mm a", Locale.US).format(Date())
            canvas.drawText("Generated: $generatedDate", 365f, 92f, periodPaint)

            // Employee Summary Box
            var y = 132f
            val cardPaint = Paint().apply { color = parchment }
            canvas.drawRoundRect(36f, y, 559f, y + 84f, 10f, 10f, cardPaint)

            val labelPaint = Paint().apply {
                color = muted
                textSize = 10f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            }
            val valuePaint = Paint().apply {
                color = espresso
                textSize = 13f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            }

            canvas.drawText("EMPLOYEE", 52f, y + 20f, labelPaint)
            canvas.drawText(stub.employeeName, 52f, y + 38f, valuePaint)
            canvas.drawText(stub.employeeEmail.ifBlank { "Gmail Pending Link" }, 52f, y + 54f, labelPaint)
            if (stub.payoutSummaryLabel.isNotBlank()) {
                canvas.drawText("Payout: ${stub.payoutSummaryLabel}", 52f, y + 70f, labelPaint)
            }

            canvas.drawText("HOURLY RATE", 280f, y + 20f, labelPaint)
            canvas.drawText("${PayrollCalculator.formatCurrency(stub.hourlyRate)}/hr", 280f, y + 38f, valuePaint)

            canvas.drawText("TOTAL HOURS", 420f, y + 20f, labelPaint)
            canvas.drawText(PayrollCalculator.formatDecimalHours(stub.totalWorkedMinutes), 420f, y + 38f, valuePaint)
            canvas.drawText("Break: ${stub.totalBreakMinutes}m", 420f, y + 54f, labelPaint)

            // Gross / Taxes / Net Summary Strip
            y += 102f
            val boxWidth = 166f
            drawKpiBox(
                canvas, 36f, y, boxWidth, 64f,
                "GROSS PAY", PayrollCalculator.formatCurrency(stub.totalGrossPay), crema
            )
            drawKpiBox(
                canvas, 36f + boxWidth + 12f, y, boxWidth, 64f,
                "TAX DEDUCTIONS", "-${PayrollCalculator.formatCurrency(stub.totalTaxes)}", terracotta
            )
            drawKpiBox(
                canvas, 36f + (boxWidth + 12f) * 2f, y, boxWidth, 64f,
                "NET TAKE-HOME", PayrollCalculator.formatCurrency(stub.totalNetTakeHomePay), sage
            )

            // Tax Withholding Breakdown
            y += 88f
            val sectionPaint = Paint().apply {
                color = espresso
                textSize = 13f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            }
            canvas.drawText("Tax Withholding Breakdown", 36f, y, sectionPaint)
            y += 18f

            val bodyPaint = Paint().apply {
                color = espresso
                textSize = 11f
                isAntiAlias = true
            }
            val linePaint = Paint().apply {
                color = Color.rgb(220, 206, 194)
                strokeWidth = 1f
            }

            val taxRows = listOf(
                "Federal Income Tax" to PayrollCalculator.formatCurrency(stub.totalFederalTax),
                "State Income Tax" to PayrollCalculator.formatCurrency(stub.totalStateTax),
                "FICA (Social Security & Medicare)" to PayrollCalculator.formatCurrency(stub.totalFicaTax),
                "Total Taxes Withheld" to PayrollCalculator.formatCurrency(stub.totalTaxes)
            )
            taxRows.forEach { (name, amt) ->
                canvas.drawText(name, 44f, y, bodyPaint)
                canvas.drawText(amt, 470f, y, bodyPaint)
                y += 16f
            }
            canvas.drawLine(36f, y, 559f, y, linePaint)

            // Daily Shift Table
            y += 26f
            canvas.drawText("Daily Time Clock Ledger", 36f, y, sectionPaint)
            y += 20f

            val colX = floatArrayOf(36f, 128f, 206f, 272f, 344f, 412f, 488f)
            val headers = listOf("Date", "Clock In", "1h Break", "Clock Out", "Worked", "Net Pay", "Status")
            headers.forEachIndexed { idx, h ->
                canvas.drawText(h, colX[idx], y, labelPaint)
            }
            y += 6f
            canvas.drawLine(36f, y, 559f, y, linePaint)
            y += 16f

            if (stub.entries.isEmpty()) {
                canvas.drawText("No completed shifts recorded for this pay week.", 36f, y, labelPaint)
            } else {
                stub.entries.take(14).forEach { entry ->
                    canvas.drawText(entry.workDate, colX[0], y, bodyPaint)
                    canvas.drawText(PayrollCalculator.formatClockTime(entry.clockInMillis), colX[1], y, bodyPaint)
                    canvas.drawText("${entry.breakDurationMinutes}m", colX[2], y, bodyPaint)
                    canvas.drawText(PayrollCalculator.formatClockTime(entry.clockOutMillis), colX[3], y, bodyPaint)
                    canvas.drawText(PayrollCalculator.formatHoursMinutes(entry.workedMinutes), colX[4], y, bodyPaint)
                    canvas.drawText(PayrollCalculator.formatCurrency(entry.netTakeHomePay), colX[5], y, bodyPaint)
                    canvas.drawText(entry.approvalStatus, colX[6], y, bodyPaint)
                    y += 18f
                }
            }

            // Footer
            val footerPaint = Paint().apply {
                color = muted
                textSize = 9.5f
                isAntiAlias = true
            }
            canvas.drawLine(36f, 796f, 559f, 796f, linePaint)
            canvas.drawText(
                "Cappuccino Family LLC Payroll System • Verified Time Clock Record • Approved Shifts: ${stub.approvedCount} / ${stub.entries.size}",
                36f,
                814f,
                footerPaint
            )

            pdf.finishPage(page)

            val safeName = stub.employeeName.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")
            val file = File(getExportDir(context), "paystub_${safeName}_${stub.weekStartDate}.pdf")
            FileOutputStream(file).use { out ->
                pdf.writeTo(out)
            }
            pdf.close()
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportTeamWeeklyPayrollCsv(
        context: Context,
        weekStartDate: String,
        stubs: List<WeeklyPayStub>
    ): Result<File> {
        return try {
            val weekEndFriday = PayrollCalculator.computeWeekEndFridayDate(weekStartDate)
            val sb = StringBuilder()
            sb.appendLine("Company,PayCycle,PayWeekMonday,PayWeekFriday,PayPeriod,EmployeeName,Gmail,HourlyRate,WorkedHours,BreakMinutes,GrossPay,FederalTax,StateTax,FicaTax,TotalTaxes,NetTakeHomePay,ApprovedShifts,PendingShifts")
            stubs.forEach { stub ->
                val hours = String.format(Locale.US, "%.2f", stub.totalWorkedMinutes / 60.0)
                sb.appendLine(
                    listOf(
                        escapeCsv(CappuccinoRosterDefaults.COMPANY_NAME),
                        escapeCsv("Mon-Fri"),
                        escapeCsv(stub.weekStartDate),
                        escapeCsv(weekEndFriday),
                        escapeCsv(stub.weekRangeLabel),
                        escapeCsv(stub.employeeName),
                        escapeCsv(stub.employeeEmail),
                        String.format(Locale.US, "%.2f", stub.hourlyRate),
                        hours,
                        stub.totalBreakMinutes.toString(),
                        String.format(Locale.US, "%.2f", stub.totalGrossPay),
                        String.format(Locale.US, "%.2f", stub.totalFederalTax),
                        String.format(Locale.US, "%.2f", stub.totalStateTax),
                        String.format(Locale.US, "%.2f", stub.totalFicaTax),
                        String.format(Locale.US, "%.2f", stub.totalTaxes),
                        String.format(Locale.US, "%.2f", stub.totalNetTakeHomePay),
                        stub.approvedCount.toString(),
                        stub.pendingCount.toString()
                    ).joinToString(",")
                )
            }
            val file = File(getExportDir(context), "cappuccino_payroll_mon_fri_${weekStartDate}.csv")
            file.writeText(sb.toString())
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Admin-only weekly bank payout export formatted for direct import into bank/payroll ACH tools.
     */
    fun exportAdminBankPayoutImportCsv(
        context: Context,
        weekStartDate: String,
        rows: List<AdminBankPayoutRow>
    ): Result<File> {
        return try {
            val weekEndFriday = PayrollCalculator.computeWeekEndFridayDate(weekStartDate)
            val sb = StringBuilder()
            sb.appendLine("Company,PayCycle,PayWeekMonday,PayWeekFriday,EmployeeName,Gmail,PayoutMethod,AccountHolderName,BankName,AccountType,RoutingNumber,AccountNumber,ZelleContact,VerifiedByAdmin,WorkedHours,GrossPay,TotalTaxes,NetPayoutUSD")
            rows.forEach { row ->
                val stub = row.stub
                val bank = row.bankDetails
                val hours = String.format(Locale.US, "%.2f", stub.totalWorkedMinutes / 60.0)
                sb.appendLine(
                    listOf(
                        escapeCsv(CappuccinoRosterDefaults.COMPANY_NAME),
                        escapeCsv("Mon-Fri"),
                        escapeCsv(stub.weekStartDate),
                        escapeCsv(weekEndFriday),
                        escapeCsv(stub.employeeName),
                        escapeCsv(stub.employeeEmail),
                        escapeCsv(bank?.payoutMethodEnum?.label ?: "Not Submitted"),
                        escapeCsv(bank?.accountHolderName.orEmpty()),
                        escapeCsv(bank?.bankName.orEmpty()),
                        escapeCsv(bank?.accountTypeEnum?.label.orEmpty()),
                        escapeCsv(bank?.routingNumber.orEmpty()),
                        escapeCsv(bank?.accountNumber.orEmpty()),
                        escapeCsv(bank?.zelleContact.orEmpty()),
                        if (bank?.verifiedByAdmin == true) "YES" else "NO",
                        hours,
                        String.format(Locale.US, "%.2f", stub.totalGrossPay),
                        String.format(Locale.US, "%.2f", stub.totalTaxes),
                        String.format(Locale.US, "%.2f", stub.totalNetTakeHomePay)
                    ).joinToString(",")
                )
            }
            val file = File(getExportDir(context), "cappuccino_bank_payout_import_${weekStartDate}.csv")
            file.writeText(sb.toString())
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareExportedFile(context: Context, file: File, mimeType: String, subject: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, subject).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun drawKpiBox(
        canvas: android.graphics.Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        label: String,
        value: String,
        accentColor: Int
    ) {
        val bgPaint = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val borderPaint = Paint().apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(left, top, left + width, top + height, 8f, 8f, bgPaint)
        canvas.drawRoundRect(left, top, left + width, top + height, 8f, 8f, borderPaint)

        val labelPaint = Paint().apply {
            color = Color.rgb(107, 83, 68)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val valPaint = Paint().apply {
            color = accentColor
            textSize = 17f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText(label, left + 12f, top + 22f, labelPaint)
        canvas.drawText(value, left + 12f, top + 48f, valPaint)
    }

    private fun escapeCsv(value: String): String {
        val safe = if (value.isNotEmpty() && value.first() in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$value"
        } else {
            value
        }
        val escaped = safe.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
