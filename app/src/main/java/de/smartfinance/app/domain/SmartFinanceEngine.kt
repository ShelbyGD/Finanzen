package de.smartfinance.app.domain

import de.smartfinance.app.core.AppHelpRegistry
import de.smartfinance.app.data.local.BillingInterval
import de.smartfinance.app.data.local.CategoryTabEntity
import de.smartfinance.app.data.local.CategoryType
import de.smartfinance.app.data.local.InstallmentEntity
import de.smartfinance.app.data.local.SavingsGoalEntity
import de.smartfinance.app.data.local.TransactionEntity
import de.smartfinance.app.data.local.TransactionType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class DayLoadPoint(
    val dayOfMonth: Int,
    val settledAmount: Double,
    val upcomingFixedAmount: Double,
    val totalLoad: Double,
    val isToday: Boolean,
    val isPastOrToday: Boolean,
    val isPeak: Boolean,
    val items: List<String>
)

data class UpcomingDebitItem(
    val title: String,
    val categoryName: String,
    val iconKey: String,
    val dueDayOfMonth: Int,
    val dueDateFormatted: String,
    val daysUntilDue: Int,
    val amount: Double
)

data class SmoothedAnnualItem(
    val title: String,
    val categoryName: String,
    val originalAmount: Double,
    val billingInterval: String,
    val monthlyShare: Double
)

enum class AlertSeverity { WARNING, CRITICAL }

data class RadarAnomalyAlert(
    val categoryId: Long,
    val categoryName: String,
    val currentSpent: Double,
    val referenceAmount: Double,
    val percentageExceeded: Int,
    val title: String,
    val detail: String,
    val severity: AlertSeverity
)

data class ContractExpiryAlert(
    val categoryId: Long,
    val categoryName: String,
    val expiryDateFormatted: String,
    val daysRemaining: Int,
    val contractAmount: Double?
)

data class SavingsGoalProgress(
    val goal: SavingsGoalEntity,
    val totalSaved: Double,
    val targetAmount: Double,
    val progressFraction: Float,
    val remainingAmount: Double,
    val effectiveMonthlyRate: Double,
    val estimatedMonthsRemaining: Int,
    val estimatedCompletionText: String
)

enum class TrafficLightStatus(val label: String) {
    GREEN("GRÜN – Unbedenklich machbar"),
    YELLOW("GELB – Machbar mit Tagesbudget-Kürzung"),
    RED("ROT – Kritisch für Fixkosten / Monatsende")
}

data class WhatIfSimulationResult(
    val requestedAmount: Double,
    val status: TrafficLightStatus,
    val workHoursText: String,
    val hourlyWage: Double,
    val currentDailyBudget: Double,
    val newDailyBudgetAfterPurchase: Double,
    val remainingFreeMonthBudgetAfter: Double,
    val openFixedCostsProtected: Double,
    val explanation: String
)

data class InstallmentState(
    val installment: InstallmentEntity,
    val monthsPassed: Int,
    val paidSoFar: Double,
    val remainingAmount: Double,
    val remainingMonths: Int,
    val progressFraction: Float,
    val isFullyPaid: Boolean,
    val statusText: String
)

enum class TimeRangeMode(val label: String) {
    WEEK("Woche"),
    MONTH("Monat"),
    YEAR("Jahr")
}

data class DashboardAnalysisSnapshot(
    val selectedYearMonth: YearMonth,
    val monthTitleFormatted: String,
    val periodRangeFormatted: String,
    val isCurrentMonth: Boolean,
    val isFutureForecastMonth: Boolean,
    val billingStartDay: Int,
    val actualIncome: Double,
    val targetIncome: Double,
    val actualExpensesRaw: Double,
    val effectiveOperatingExpenses: Double,
    val targetExpenses: Double,
    val bookedFixedExpenses: Double,
    val variableExpensesSoFar: Double,
    val savingsThisMonth: Double,
    val smoothedMonthlyReserveTotal: Double,
    val smoothedItems: List<SmoothedAnnualItem>,
    val openUpcomingFixedTotal: Double,
    val upcomingDebits: List<UpcomingDebitItem>,
    val nextDebitHeadline: String,
    val nextDebitSubline: String,
    val remainingFreeBudgetMonth: Double,
    val fixedCostsTotal: Double = 0.0,
    val additionalExpensesTotal: Double = 0.0,
    val baseDailyBudget: Double,
    val dynamicDailyBudgetToday: Double,
    val rolloverDeltaPerDay: Double,
    val remainingDaysInMonth: Int,
    val avgWindowMonths: Int,
    val historicalAvgIncome: Double,
    val historicalAvgExpense: Double,
    val weekdayBurnRate: Double,
    val weekendBurnRate: Double,
    val projectedEndOfMonthBalance: Double,
    val dayLoadPoints: List<DayLoadPoint>,
    val loadStartThird: Double,
    val loadMiddleThird: Double,
    val loadEndThird: Double,
    val peakPeriodDescription: String,
    val radarAlerts: List<RadarAnomalyAlert>,
    val contractAlerts: List<ContractExpiryAlert>,
    val savingsProgress: SavingsGoalProgress?,
    val savingsProgressList: List<SavingsGoalProgress> = emptyList(),
    val categoryTotalsThisMonth: Map<Long, Double>,
    val categoryHistoricalAvg3M: Map<Long, Double>,
    val timeRangeMode: TimeRangeMode = TimeRangeMode.MONTH,
    val periodStartEpoch: Long = 0L,
    val periodEndEpoch: Long = 0L,
    val activeInstallmentsRateTotal: Double = 0.0,
    val openInstallmentsDebtTotal: Double = 0.0
)

/**
 * 100 % lokale, rechensichere Smart Finance Hybrid-KI & Analyse-Engine.
 * Alle Ausgabetexte sind frei von rohen Markdown-Sternchen (**), damit sie in Compose
 * sauber und direkt lesbar dargestellt werden.
 */
object SmartFinanceEngine {

    private val germanMonthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.GERMAN)
    private val shortYearDateFormatter = DateTimeFormatter.ofPattern("dd.MM.yy", Locale.GERMAN)
    private val dayMonthFormatter = DateTimeFormatter.ofPattern("dd.MM.", Locale.GERMAN)

    fun calculateMonthsPassed(
        startDate: LocalDate,
        dueDayOfMonth: Int,
        today: LocalDate = LocalDate.now()
    ): Int {
        if (today.isBefore(startDate)) return 0
        val startYm = YearMonth.from(startDate)
        val currentYm = YearMonth.from(today)
        var count = 0
        var ym = startYm
        var guard = 0
        while (!ym.isAfter(currentYm) && guard < MAX_INSTALLMENT_MONTHS) {
            guard++
            val effectiveDueDay = min(dueDayOfMonth, ym.lengthOfMonth())
            val dueDate = ym.atDay(effectiveDueDay)
            if (!dueDate.isBefore(startDate) && !dueDate.isAfter(today)) {
                count++
            }
            ym = ym.plusMonths(1)
        }
        return count.coerceIn(0, MAX_INSTALLMENT_MONTHS)
    }

    /** Harte Obergrenze für Raten-/Monatsschleifen (10 Jahre). */
    const val MAX_INSTALLMENT_MONTHS = 120

    /** Gesamtzahl der Raten; 0 bei offenem Posten (Rate <= 0). */
    fun totalInstallmentCount(installment: InstallmentEntity): Int {
        if (installment.monthlyRate <= 0.0) return 0
        return ceil(installment.totalAmount / installment.monthlyRate).toInt().coerceIn(0, MAX_INSTALLMENT_MONTHS)
    }

    /** Rate wirkt aktuell aufs Budget: Rate > 0 und Startmonat erreicht. */
    fun isInstallmentRateActive(installment: InstallmentEntity, today: LocalDate = LocalDate.now()): Boolean {
        if (installment.monthlyRate <= 0.0) return false
        val start = LocalDate.ofEpochDay(installment.startEpochDay)
        return !YearMonth.from(start).isAfter(YearMonth.from(today))
    }

    fun calculateInstallmentState(
        installment: InstallmentEntity,
        today: LocalDate = LocalDate.now()
    ): InstallmentState {
        val startDate = LocalDate.ofEpochDay(installment.startEpochDay)
        val autoMonthsPassed = calculateMonthsPassed(startDate, installment.dueDayOfMonth, today)
        val monthsPassed = (if (installment.monthlyRate <= 0.0 || startDate.isAfter(today)) {
            0
        } else if (installment.paidMonthsCsv.isNotBlank()) {
            installment.paidMonthsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.size
        } else {
            autoMonthsPassed
        }).coerceIn(0, MAX_INSTALLMENT_MONTHS)
        val paidSoFar = (monthsPassed * installment.monthlyRate + installment.extraPaidAmount)
            .coerceAtMost(installment.totalAmount)
        val remainingAmount = (installment.totalAmount - paidSoFar).coerceAtLeast(0.0)
        val isFullyPaid = remainingAmount <= 0.001

        val remainingMonths = if (isFullyPaid || installment.monthlyRate <= 0.0) {
            0
        } else {
            ceil(remainingAmount / installment.monthlyRate).toInt().coerceIn(0, MAX_INSTALLMENT_MONTHS)
        }

        val progressFraction = if (installment.totalAmount > 0.0) {
            (paidSoFar / installment.totalAmount).toFloat().coerceIn(0f, 1f)
        } else {
            1f
        }

        val statusText = if (isFullyPaid) {
            "✅ Komplett abbezahlt"
        } else if (installment.monthlyRate <= 0.0) {
            "Offener Posten (Ratenstart noch offen / pausiert)"
        } else if (startDate.isAfter(today)) {
            "Geplanter Start: ${startDate.format(shortDateFormatter)} (bis dahin 0,00 €/Monat)"
        } else {
            val endYm = YearMonth.from(today).plusMonths(remainingMonths.toLong())
            val endFormatted = endYm.format(germanMonthFormatter).replaceFirstChar { it.uppercase() }
            val rateWord = if (remainingMonths == 1) "Rate" else "Raten"
            "Noch $remainingMonths $rateWord offen • Frei ab $endFormatted"
        }

        return InstallmentState(
            installment = installment,
            monthsPassed = monthsPassed,
            paidSoFar = paidSoFar,
            remainingAmount = remainingAmount,
            remainingMonths = remainingMonths,
            progressFraction = progressFraction,
            isFullyPaid = isFullyPaid,
            statusText = statusText
        )
    }

    fun calculateSavingsGoalProgress(
        goal: SavingsGoalEntity,
        today: LocalDate = LocalDate.now()
    ): SavingsGoalProgress {
        val startDate = if (goal.startEpochDay > 0L) LocalDate.ofEpochDay(goal.startEpochDay) else today.withDayOfMonth(1)
        val monthsPassed = calculateMonthsPassed(startDate, goal.dueDayOfMonth, today)
        val autoMonthlySavings = monthsPassed * goal.monthlyContributionGoal
        val totalSaved = goal.initialSavedAmount + autoMonthlySavings + goal.extraSavedAmount
        val remaining = (goal.targetAmount - totalSaved).coerceAtLeast(0.0)
        val fraction = if (goal.targetAmount > 0.0) {
            (totalSaved / goal.targetAmount).toFloat().coerceIn(0f, 1f)
        } else {
            1f
        }
        val effectiveRate = if (goal.monthlyContributionGoal > 0.0) goal.monthlyContributionGoal else 50.0
        val monthsLeft = if (remaining <= 0.0 || goal.monthlyContributionGoal <= 0.0) 0 else ceil(remaining / effectiveRate).toInt()
        val currentYm = YearMonth.from(today)
        val targetYm = currentYm.plusMonths(monthsLeft.toLong())
        val completionText = if (remaining <= 0.0) {
            "Etappen-Sparziel vollständig erreicht!"
        } else if (goal.monthlyContributionGoal <= 0.0) {
            "Sparrate pausiert"
        } else {
            "Zieldatum: ${targetYm.format(germanMonthFormatter).replaceFirstChar { it.uppercase() }} (in $monthsLeft ${if (monthsLeft == 1) "Monat" else "Monaten"})"
        }
        return SavingsGoalProgress(
            goal = goal,
            totalSaved = totalSaved,
            targetAmount = goal.targetAmount,
            progressFraction = fraction,
            remainingAmount = remaining,
            effectiveMonthlyRate = goal.monthlyContributionGoal,
            estimatedMonthsRemaining = monthsLeft,
            estimatedCompletionText = completionText
        )
    }

    fun analyzeMonth(
        selectedYearMonth: YearMonth,
        today: LocalDate,
        billingStartDay: Int,
        avgWindowMonths: Int,
        categories: List<CategoryTabEntity>,
        allTransactions: List<TransactionEntity>,
        savingsGoals: List<SavingsGoalEntity>,
        installments: List<InstallmentEntity> = emptyList()
    ): DashboardAnalysisSnapshot {
        val clampedStartDay = billingStartDay.coerceIn(1, 28)
        val (periodStart, periodEnd) = resolveBillingPeriod(selectedYearMonth, clampedStartDay)
        val currentYm = resolveActiveYearMonth(today, clampedStartDay)
        val isCurrentMonth = !today.isBefore(periodStart) && !today.isAfter(periodEnd)
        val isFutureMonth = periodStart.isAfter(today)
        val startEpoch = periodStart.toEpochDay()
        val endEpoch = periodEnd.toEpochDay()

        val monthTransactions = allTransactions.filter { it.dateEpochDay in startEpoch..endEpoch }

        val smoothedItems = computeSmoothedAnnualItems(categories, allTransactions, today)
        val smoothedMonthlyReserveTotal = smoothedItems.sumOf { it.monthlyShare }

        val actualIncome = monthTransactions
            .filter { it.isIncome }
            .sumOf { abs(it.amount) }

        val hasSalaryBooking = monthTransactions.any { tx ->
            tx.isIncome && (
                tx.categoryName.contains("Gehalt", ignoreCase = true) ||
                tx.title.contains("Gehalt", ignoreCase = true) ||
                tx.title.contains("Lohn", ignoreCase = true) ||
                tx.title.contains("Einkommen", ignoreCase = true)
            )
        }
        val plannedMonthlyIncome = categories
            .filter { it.categoryType == CategoryType.INCOME && (it.defaultAmount ?: 0.0) > 0.0 }
            .sumOf { abs(it.defaultAmount ?: 0.0) }
        val targetIncome = if (hasSalaryBooking) actualIncome else (actualIncome + plannedMonthlyIncome)
        val effectiveIncome = targetIncome

        val expenseTransactions = monthTransactions.filter { !it.isIncome && it.transactionType != TransactionType.SAVINGS }
        val savingsTransactions = monthTransactions.filter { it.transactionType == TransactionType.SAVINGS }

        val actualExpensesRaw = expenseTransactions.sumOf { abs(it.amount) }

        // Kategorien, die bereits als 1/12-Rücklage zählen, dürfen nicht zusätzlich als Buchung zählen
        val smoothedCategoryIds = categories
            .filter { it.smoothOver12Months && (it.defaultAmount ?: 0.0) > 0.0 }
            .map { it.id }
            .toSet()
        val nonSmoothedExpenses = expenseTransactions
            .filter { !it.smoothOver12Months && it.categoryId !in smoothedCategoryIds }
            .sumOf { abs(it.amount) }

        val bookedFixedExpenses = expenseTransactions
            .filter { it.isFixedRecurring && !it.smoothOver12Months && it.categoryId !in smoothedCategoryIds }
            .sumOf { abs(it.amount) }

        val variableExpensesSoFar = expenseTransactions
            .filter { !it.isFixedRecurring && !it.smoothOver12Months && it.categoryId !in smoothedCategoryIds }
            .sumOf { abs(it.amount) }

        val bookedSavings = savingsTransactions.sumOf { abs(it.amount) }
        val plannedSavings = categories
            .filter { it.categoryType == CategoryType.SAVINGS && (it.defaultAmount ?: 0.0) > 0.0 }
            .sumOf { abs(it.defaultAmount ?: 0.0) }
        val savingsThisMonth = if (isFutureMonth) max(bookedSavings, plannedSavings) else bookedSavings

        val referenceDay = when {
            isCurrentMonth -> today.dayOfMonth
            isFutureMonth -> 0
            else -> 32
        }

        val upcomingDebits = computeUpcomingDebitsForMonth(
            selectedYearMonth = selectedYearMonth,
            today = today,
            referenceDay = referenceDay,
            categories = categories,
            monthTransactions = monthTransactions
        )
        val openUpcomingFixedTotal = upcomingDebits.sumOf { abs(it.amount) }

        val effectiveOperatingExpenses =
            nonSmoothedExpenses + smoothedMonthlyReserveTotal + openUpcomingFixedTotal

        val window = if (avgWindowMonths in listOf(3, 6, 12)) avgWindowMonths else 3
        val (histAvgIncome, histAvgExpense) = computeHistoricalAverages(
            referenceYm = currentYm,
            monthsBack = window,
            billingStartDay = billingStartDay,
            allTransactions = allTransactions,
            smoothedMonthlyReserve = smoothedMonthlyReserveTotal
        )

        val targetExpenses = max(
            effectiveOperatingExpenses + savingsThisMonth,
            if (histAvgExpense > 0.0) histAvgExpense else effectiveOperatingExpenses
        )

        val totalDaysInMonth = (ChronoUnit.DAYS.between(periodStart, periodEnd).toInt() + 1).coerceAtLeast(1)
        val remainingDaysInMonth = when {
            isCurrentMonth -> (ChronoUnit.DAYS.between(today, periodEnd).toInt() + 1).coerceAtLeast(1)
            isFutureMonth -> totalDaysInMonth
            else -> 1
        }

        val installmentStates = installments.map { calculateInstallmentState(it, today) }
        val openInstallmentsDebtTotal = installmentStates.sumOf { it.remainingAmount }
        val activeInstallmentsRateTotal = installmentStates
            .filter { !it.isFullyPaid && it.installment.deductFromBudget && isInstallmentRateActive(it.installment, today) }
            .sumOf { it.installment.monthlyRate }

        // Ehrliche, direkte Rechnung: nur echte Buchungen der Liste + aktive Raten (keine Geister-Fixkosten)
        val totalExpensesDirect = monthTransactions
            .filter { !it.isIncome }
            .sumOf { abs(it.amount) } + activeInstallmentsRateTotal
        val totalDisposableMonthBudget = effectiveIncome - totalExpensesDirect
        val baseDailyBudget = totalDisposableMonthBudget / totalDaysInMonth.toDouble()
        val remainingFreeBudgetMonth = totalDisposableMonthBudget
        val fixedCostsDisplay = 0.0
        val additionalExpensesDisplay = totalExpensesDirect

        val dynamicDailyBudgetToday = (remainingFreeBudgetMonth / remainingDaysInMonth.toDouble()).coerceAtLeast(0.0)
        val rolloverDeltaPerDay = dynamicDailyBudgetToday - baseDailyBudget

        val (weekdayBurn, weekendBurn) = computeWeekdayWeekendBurnRate(currentYm, allTransactions)
        val projectedRemainingVariableSpend = if (isCurrentMonth) {
            var projected = 0.0
            var cursor = today.plusDays(1)
            while (!cursor.isAfter(periodEnd)) {
                val isWeekend = cursor.dayOfWeek == DayOfWeek.SATURDAY || cursor.dayOfWeek == DayOfWeek.SUNDAY
                projected += if (isWeekend) weekendBurn else weekdayBurn
                cursor = cursor.plusDays(1)
            }
            projected
        } else if (isFutureMonth) {
            var projected = 0.0
            var cursor = periodStart
            while (!cursor.isAfter(periodEnd)) {
                val isWeekend = cursor.dayOfWeek == DayOfWeek.SATURDAY || cursor.dayOfWeek == DayOfWeek.SUNDAY
                projected += if (isWeekend) weekendBurn else weekdayBurn
                cursor = cursor.plusDays(1)
            }
            projected
        } else {
            0.0
        }

        val projectedEndOfMonthBalance = remainingFreeBudgetMonth - projectedRemainingVariableSpend

        val dayLoadPoints = buildDayLoadWave(
            selectedYearMonth = selectedYearMonth,
            today = today,
            isCurrentMonth = isCurrentMonth,
            isFutureMonth = isFutureMonth,
            expenseTransactions = expenseTransactions,
            savingsTransactions = savingsTransactions,
            upcomingDebits = upcomingDebits
        )

        val loadStartThird = dayLoadPoints.filter { it.dayOfMonth in 1..10 }.sumOf { it.totalLoad }
        val loadMiddleThird = dayLoadPoints.filter { it.dayOfMonth in 11..20 }.sumOf { it.totalLoad }
        val loadEndThird = dayLoadPoints.filter { it.dayOfMonth >= 21 }.sumOf { it.totalLoad }

        val peakPeriodDescription = when {
            loadStartThird >= loadMiddleThird && loadStartThird >= loadEndThird ->
                "Monatsanfang (Tag 1–10: ${formatEuro(loadStartThird)})"
            loadMiddleThird >= loadStartThird && loadMiddleThird >= loadEndThird ->
                "Monatsmitte (Tag 11–20: ${formatEuro(loadMiddleThird)})"
            else ->
                "Monatsende (Tag 21–${totalDaysInMonth}: ${formatEuro(loadEndThird)})"
        }

        val nextDebit = upcomingDebits.minByOrNull { it.daysUntilDue }
        val nextDebitHeadline: String
        val nextDebitSubline: String
        if (nextDebit != null) {
            val dayLabel = when (nextDebit.daysUntilDue) {
                0 -> "Heute (${nextDebit.dueDateFormatted})"
                1 -> "In 1 Tag (${nextDebit.dueDateFormatted})"
                else -> "In ${nextDebit.daysUntilDue} Tagen (${nextDebit.dueDateFormatted})"
            }
            nextDebitHeadline = "Nächste Zahlung: $dayLabel – ${nextDebit.title} (${formatEuro(nextDebit.amount)})"
            nextDebitSubline = "Noch offen: ${formatEuro(openUpcomingFixedTotal)} (${upcomingDebits.size} Posten)"
        } else {
            val nextMonthFirst = selectedYearMonth.plusMonths(1).atDay(1)
            val daysToNextFirst = ChronoUnit.DAYS.between(today, nextMonthFirst).toInt().coerceAtLeast(1)
            nextDebitHeadline = "Nächste Zahlung: In $daysToNextFirst Tagen (${nextMonthFirst.format(dayMonthFormatter)}) – Monatsstart"
            nextDebitSubline = "Noch offen: 0,00 € (alle Fixkosten dieses Monats gebucht)"
        }

        val categoryTotalsThisMonth = mutableMapOf<Long, Double>()
        for (cat in categories) {
            val sum = monthTransactions
                .filter { it.categoryId == cat.id && !it.isIncome }
                .sumOf { tx ->
                    val amt = abs(tx.amount)
                    if (tx.smoothOver12Months && tx.billingInterval == BillingInterval.YEARLY) amt / 12.0
                    else if (tx.smoothOver12Months && tx.billingInterval == BillingInterval.QUARTERLY) amt / 3.0
                    else amt
                }
            categoryTotalsThisMonth[cat.id] = sum
        }

        val categoryHistoricalAvg3M = computeCategory3MonthAverages(currentYm, categories, allTransactions)
        val radarAlerts = computeRadarAnomalies(categories, categoryTotalsThisMonth, categoryHistoricalAvg3M)
        val contractAlerts = computeContractExpiryAlerts(categories, today)

        val savingsProgressList = savingsGoals.map { calculateSavingsGoalProgress(it, today) }
        val savingsProgress = savingsProgressList.firstOrNull()

        val rawMonthTitle = selectedYearMonth.format(germanMonthFormatter)
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.GERMAN) else it.toString() }

        val periodRangeFormatted = "${periodStart.format(dayMonthFormatter)} – ${periodEnd.format(shortDateFormatter)}"

        return DashboardAnalysisSnapshot(
            selectedYearMonth = selectedYearMonth,
            monthTitleFormatted = rawMonthTitle,
            periodRangeFormatted = periodRangeFormatted,
            isCurrentMonth = isCurrentMonth,
            isFutureForecastMonth = isFutureMonth,
            billingStartDay = clampedStartDay,
            actualIncome = actualIncome,
            targetIncome = targetIncome,
            actualExpensesRaw = actualExpensesRaw,
            effectiveOperatingExpenses = effectiveOperatingExpenses,
            targetExpenses = targetExpenses,
            bookedFixedExpenses = bookedFixedExpenses,
            variableExpensesSoFar = variableExpensesSoFar,
            savingsThisMonth = savingsThisMonth,
            smoothedMonthlyReserveTotal = smoothedMonthlyReserveTotal,
            smoothedItems = smoothedItems,
            openUpcomingFixedTotal = openUpcomingFixedTotal,
            upcomingDebits = upcomingDebits,
            nextDebitHeadline = nextDebitHeadline,
            nextDebitSubline = nextDebitSubline,
            remainingFreeBudgetMonth = remainingFreeBudgetMonth,
            baseDailyBudget = baseDailyBudget,
            dynamicDailyBudgetToday = dynamicDailyBudgetToday,
            rolloverDeltaPerDay = rolloverDeltaPerDay,
            remainingDaysInMonth = remainingDaysInMonth,
            avgWindowMonths = window,
            fixedCostsTotal = fixedCostsDisplay,
            additionalExpensesTotal = additionalExpensesDisplay,
            historicalAvgIncome = histAvgIncome,
            historicalAvgExpense = histAvgExpense,
            weekdayBurnRate = weekdayBurn,
            weekendBurnRate = weekendBurn,
            projectedEndOfMonthBalance = projectedEndOfMonthBalance,
            dayLoadPoints = dayLoadPoints,
            loadStartThird = loadStartThird,
            loadMiddleThird = loadMiddleThird,
            loadEndThird = loadEndThird,
            peakPeriodDescription = peakPeriodDescription,
            radarAlerts = radarAlerts,
            contractAlerts = contractAlerts,
            savingsProgress = savingsProgress,
            savingsProgressList = savingsProgressList,
            categoryTotalsThisMonth = categoryTotalsThisMonth,
            categoryHistoricalAvg3M = categoryHistoricalAvg3M,
            timeRangeMode = TimeRangeMode.MONTH,
            periodStartEpoch = startEpoch,
            periodEndEpoch = endEpoch,
            activeInstallmentsRateTotal = activeInstallmentsRateTotal,
            openInstallmentsDebtTotal = openInstallmentsDebtTotal
        )
    }

    fun analyzePeriod(
        mode: TimeRangeMode,
        selectedDate: LocalDate,
        today: LocalDate = LocalDate.now(),
        billingStartDay: Int,
        avgWindowMonths: Int,
        categories: List<CategoryTabEntity>,
        allTransactions: List<TransactionEntity>,
        savingsGoals: List<SavingsGoalEntity>,
        installments: List<InstallmentEntity> = emptyList()
    ): DashboardAnalysisSnapshot {
        return when (mode) {
            TimeRangeMode.WEEK -> analyzeWeek(
                selectedDate = selectedDate,
                today = today,
                billingStartDay = billingStartDay,
                avgWindowMonths = avgWindowMonths,
                categories = categories,
                allTransactions = allTransactions,
                savingsGoals = savingsGoals,
                installments = installments
            )
            TimeRangeMode.MONTH -> {
                val ym = YearMonth.from(selectedDate)
                analyzeMonth(
                    selectedYearMonth = ym,
                    today = today,
                    billingStartDay = billingStartDay,
                    avgWindowMonths = avgWindowMonths,
                    categories = categories,
                    allTransactions = allTransactions,
                    savingsGoals = savingsGoals,
                    installments = installments
                )
            }
            TimeRangeMode.YEAR -> analyzeYear(
                selectedYear = selectedDate.year,
                today = today,
                billingStartDay = billingStartDay,
                avgWindowMonths = avgWindowMonths,
                categories = categories,
                allTransactions = allTransactions,
                savingsGoals = savingsGoals,
                installments = installments
            )
        }
    }

    fun analyzeWeek(
        selectedDate: LocalDate,
        today: LocalDate,
        billingStartDay: Int,
        avgWindowMonths: Int,
        categories: List<CategoryTabEntity>,
        allTransactions: List<TransactionEntity>,
        savingsGoals: List<SavingsGoalEntity>,
        installments: List<InstallmentEntity> = emptyList()
    ): DashboardAnalysisSnapshot {
        val weekFields = WeekFields.of(Locale.GERMANY)
        val periodStart = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val periodEnd = selectedDate.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
        val startEpoch = periodStart.toEpochDay()
        val endEpoch = periodEnd.toEpochDay()

        val kw = periodStart.get(weekFields.weekOfWeekBasedYear())
        val isCurrentWeek = (today in periodStart..periodEnd)
        val isFutureWeek = periodStart.isAfter(today)

        val weekTransactions = allTransactions.filter { it.dateEpochDay in startEpoch..endEpoch }

        val actualIncome = weekTransactions.filter { it.isIncome }.sumOf { abs(it.amount) }

        val plannedMonthlyIncome = categories
            .filter { it.categoryType == CategoryType.INCOME && (it.defaultAmount ?: 0.0) > 0.0 }
            .sumOf { abs(it.defaultAmount ?: 0.0) }
        val plannedWeeklySalary = plannedMonthlyIncome * 12.0 / 52.0

        val hasSalaryBookingInWeek = weekTransactions.any { tx ->
            tx.isIncome && (
                tx.categoryName.contains("Gehalt", ignoreCase = true) ||
                tx.title.contains("Gehalt", ignoreCase = true) ||
                tx.title.contains("Lohn", ignoreCase = true) ||
                tx.title.contains("Einkommen", ignoreCase = true)
            )
        }
        val targetIncome = if (hasSalaryBookingInWeek || actualIncome > 0.0) actualIncome else plannedWeeklySalary
        val effectiveIncome = targetIncome

        val expenseTransactions = weekTransactions.filter { !it.isIncome && it.transactionType != TransactionType.SAVINGS }
        val savingsTransactions = weekTransactions.filter { it.transactionType == TransactionType.SAVINGS }

        val actualExpensesRaw = expenseTransactions.sumOf { abs(it.amount) }

        val fixedCategories = categories.filter { it.categoryType == CategoryType.FIXED_EXPENSE }
        val weeklyFixedShareFromCategories = fixedCategories.sumOf { cat ->
            val amt = cat.defaultAmount ?: 0.0
            when (cat.billingInterval) {
                BillingInterval.YEARLY -> amt / 52.0
                BillingInterval.QUARTERLY -> (amt * 4.0) / 52.0
                else -> (amt * 12.0) / 52.0
            }
        }

        val bookedFixedExpenses = expenseTransactions.filter { it.isFixedRecurring }.sumOf { abs(it.amount) }
        val effectiveFixedExpenses = if (bookedFixedExpenses > 0.0) bookedFixedExpenses else weeklyFixedShareFromCategories

        val variableExpensesSoFar = expenseTransactions.filter { !it.isFixedRecurring }.sumOf { abs(it.amount) }
        val bookedSavings = savingsTransactions.sumOf { abs(it.amount) }

        val installmentStates = installments.map { calculateInstallmentState(it, today) }
        val openInstallmentsDebtTotal = installmentStates.sumOf { it.remainingAmount }
        val activeInstallmentsRateTotal = installmentStates
            .filter { !it.isFullyPaid && it.installment.deductFromBudget && isInstallmentRateActive(it.installment, today) }
            .sumOf { it.installment.monthlyRate }

        val weeklyInstallmentShare = (activeInstallmentsRateTotal * 12.0) / 52.0
        val remainingFreeBudgetWeek = effectiveIncome - effectiveFixedExpenses - variableExpensesSoFar - bookedSavings - weeklyInstallmentShare

        val daysRemainingInWeek = when {
            isCurrentWeek -> (ChronoUnit.DAYS.between(today, periodEnd).toInt() + 1).coerceAtLeast(1)
            isFutureWeek -> 7
            else -> 1
        }
        val dynamicDailyBudgetToday = (remainingFreeBudgetWeek / daysRemainingInWeek.toDouble()).coerceAtLeast(0.0)

        val rawTitle = "KW $kw (${periodStart.format(dayMonthFormatter)}–${periodEnd.format(dayMonthFormatter)})"
        val periodRangeFormatted = "${periodStart.format(shortDateFormatter)} – ${periodEnd.format(shortDateFormatter)}"

        val categoryTotalsThisPeriod = mutableMapOf<Long, Double>()
        for (cat in categories) {
            val sum = weekTransactions
                .filter { it.categoryId == cat.id && !it.isIncome }
                .sumOf { abs(it.amount) }
            categoryTotalsThisPeriod[cat.id] = sum
        }

        val currentYm = YearMonth.from(today)
        val (histAvgIncome, histAvgExpense) = computeHistoricalAverages(
            referenceYm = currentYm,
            monthsBack = 3,
            billingStartDay = billingStartDay,
            allTransactions = allTransactions,
            smoothedMonthlyReserve = weeklyFixedShareFromCategories
        )

        return DashboardAnalysisSnapshot(
            selectedYearMonth = YearMonth.from(periodStart),
            monthTitleFormatted = rawTitle,
            periodRangeFormatted = periodRangeFormatted,
            isCurrentMonth = isCurrentWeek,
            isFutureForecastMonth = isFutureWeek,
            billingStartDay = billingStartDay,
            actualIncome = actualIncome,
            targetIncome = targetIncome,
            actualExpensesRaw = actualExpensesRaw,
            effectiveOperatingExpenses = effectiveFixedExpenses + variableExpensesSoFar,
            targetExpenses = effectiveFixedExpenses + variableExpensesSoFar,
            bookedFixedExpenses = effectiveFixedExpenses,
            variableExpensesSoFar = variableExpensesSoFar,
            savingsThisMonth = bookedSavings,
            smoothedMonthlyReserveTotal = weeklyFixedShareFromCategories,
            smoothedItems = emptyList(),
            openUpcomingFixedTotal = 0.0,
            upcomingDebits = emptyList(),
            nextDebitHeadline = "Wochenansicht KW $kw",
            nextDebitSubline = "Verbleibende Tage bis Sonntag: $daysRemainingInWeek",
            remainingFreeBudgetMonth = remainingFreeBudgetWeek,
            baseDailyBudget = effectiveIncome / 7.0,
            dynamicDailyBudgetToday = dynamicDailyBudgetToday,
            rolloverDeltaPerDay = 0.0,
            remainingDaysInMonth = daysRemainingInWeek,
            avgWindowMonths = avgWindowMonths,
            historicalAvgIncome = histAvgIncome / 4.33,
            historicalAvgExpense = histAvgExpense / 4.33,
            weekdayBurnRate = 0.0,
            weekendBurnRate = 0.0,
            projectedEndOfMonthBalance = remainingFreeBudgetWeek,
            dayLoadPoints = emptyList(),
            loadStartThird = 0.0,
            loadMiddleThird = 0.0,
            loadEndThird = 0.0,
            peakPeriodDescription = "Woche KW $kw",
            radarAlerts = emptyList(),
            contractAlerts = emptyList(),
            savingsProgress = null,
            categoryTotalsThisMonth = categoryTotalsThisPeriod,
            categoryHistoricalAvg3M = emptyMap(),
            timeRangeMode = TimeRangeMode.WEEK,
            periodStartEpoch = startEpoch,
            periodEndEpoch = endEpoch,
            activeInstallmentsRateTotal = activeInstallmentsRateTotal,
            openInstallmentsDebtTotal = openInstallmentsDebtTotal
        )
    }

    fun analyzeYear(
        selectedYear: Int,
        today: LocalDate,
        billingStartDay: Int,
        avgWindowMonths: Int,
        categories: List<CategoryTabEntity>,
        allTransactions: List<TransactionEntity>,
        savingsGoals: List<SavingsGoalEntity>,
        installments: List<InstallmentEntity> = emptyList()
    ): DashboardAnalysisSnapshot {
        val periodStart = LocalDate.of(selectedYear, 1, 1)
        val periodEnd = LocalDate.of(selectedYear, 12, 31)
        val startEpoch = periodStart.toEpochDay()
        val endEpoch = periodEnd.toEpochDay()

        val isCurrentYear = (today.year == selectedYear)
        val isFutureYear = (selectedYear > today.year)

        val yearTransactions = allTransactions.filter { it.dateEpochDay in startEpoch..endEpoch }

        val actualIncome = yearTransactions.filter { it.isIncome }.sumOf { abs(it.amount) }

        val plannedMonthlyIncome = categories
            .filter { it.categoryType == CategoryType.INCOME && (it.defaultAmount ?: 0.0) > 0.0 }
            .sumOf { abs(it.defaultAmount ?: 0.0) }
        val plannedYearlySalary = plannedMonthlyIncome * 12.0

        val targetIncome = max(actualIncome, plannedYearlySalary)
        val effectiveIncome = targetIncome

        val expenseTransactions = yearTransactions.filter { !it.isIncome && it.transactionType != TransactionType.SAVINGS }
        val savingsTransactions = yearTransactions.filter { it.transactionType == TransactionType.SAVINGS }

        val actualExpensesRaw = expenseTransactions.sumOf { abs(it.amount) }

        val fixedCategories = categories.filter { it.categoryType == CategoryType.FIXED_EXPENSE }
        val annualFixedFromCategories = fixedCategories.sumOf { cat ->
            val amt = cat.defaultAmount ?: 0.0
            when (cat.billingInterval) {
                BillingInterval.YEARLY -> amt
                BillingInterval.QUARTERLY -> amt * 4.0
                else -> amt * 12.0
            }
        }

        val bookedFixedExpenses = expenseTransactions.filter { it.isFixedRecurring }.sumOf { abs(it.amount) }
        val effectiveFixedExpenses = max(bookedFixedExpenses, annualFixedFromCategories)

        val variableExpensesSoFar = expenseTransactions.filter { !it.isFixedRecurring }.sumOf { abs(it.amount) }
        val bookedSavings = savingsTransactions.sumOf { abs(it.amount) }

        val installmentStates = installments.map { calculateInstallmentState(it, today) }
        val openInstallmentsDebtTotal = installmentStates.sumOf { it.remainingAmount }
        val activeInstallmentsRateTotal = installmentStates
            .filter { !it.isFullyPaid && it.installment.deductFromBudget && isInstallmentRateActive(it.installment, today) }
            .sumOf { it.installment.monthlyRate }
        val yearlyInstallmentsShare = activeInstallmentsRateTotal * 12.0

        val remainingFreeBudgetYear = effectiveIncome - effectiveFixedExpenses - variableExpensesSoFar - bookedSavings - yearlyInstallmentsShare

        val daysRemainingInYear = when {
            isCurrentYear -> (ChronoUnit.DAYS.between(today, periodEnd).toInt() + 1).coerceAtLeast(1)
            isFutureYear -> periodStart.lengthOfYear()
            else -> 1
        }
        val dynamicDailyBudgetToday = (remainingFreeBudgetYear / daysRemainingInYear.toDouble()).coerceAtLeast(0.0)

        val rawTitle = "Jahr $selectedYear"
        val periodRangeFormatted = "${periodStart.format(shortDateFormatter)} – ${periodEnd.format(shortDateFormatter)}"

        val categoryTotalsThisPeriod = mutableMapOf<Long, Double>()
        for (cat in categories) {
            val sum = yearTransactions
                .filter { it.categoryId == cat.id && !it.isIncome }
                .sumOf { abs(it.amount) }
            categoryTotalsThisPeriod[cat.id] = sum
        }

        return DashboardAnalysisSnapshot(
            selectedYearMonth = YearMonth.of(selectedYear, 1),
            monthTitleFormatted = rawTitle,
            periodRangeFormatted = periodRangeFormatted,
            isCurrentMonth = isCurrentYear,
            isFutureForecastMonth = isFutureYear,
            billingStartDay = billingStartDay,
            actualIncome = actualIncome,
            targetIncome = targetIncome,
            actualExpensesRaw = actualExpensesRaw,
            effectiveOperatingExpenses = effectiveFixedExpenses + variableExpensesSoFar,
            targetExpenses = effectiveFixedExpenses + variableExpensesSoFar,
            bookedFixedExpenses = effectiveFixedExpenses,
            variableExpensesSoFar = variableExpensesSoFar,
            savingsThisMonth = bookedSavings,
            smoothedMonthlyReserveTotal = annualFixedFromCategories / 12.0,
            smoothedItems = emptyList(),
            openUpcomingFixedTotal = 0.0,
            upcomingDebits = emptyList(),
            nextDebitHeadline = "Jahresansicht $selectedYear",
            nextDebitSubline = "12× Monatsfixkosten + Versicherungen: ${formatEuro(annualFixedFromCategories)}",
            remainingFreeBudgetMonth = remainingFreeBudgetYear,
            baseDailyBudget = effectiveIncome / periodStart.lengthOfYear().toDouble(),
            dynamicDailyBudgetToday = dynamicDailyBudgetToday,
            rolloverDeltaPerDay = 0.0,
            remainingDaysInMonth = daysRemainingInYear,
            avgWindowMonths = avgWindowMonths,
            historicalAvgIncome = targetIncome / 12.0,
            historicalAvgExpense = (effectiveFixedExpenses + variableExpensesSoFar) / 12.0,
            weekdayBurnRate = 0.0,
            weekendBurnRate = 0.0,
            projectedEndOfMonthBalance = remainingFreeBudgetYear,
            dayLoadPoints = emptyList(),
            loadStartThird = 0.0,
            loadMiddleThird = 0.0,
            loadEndThird = 0.0,
            peakPeriodDescription = "Gesamtjahr $selectedYear",
            radarAlerts = emptyList(),
            contractAlerts = emptyList(),
            savingsProgress = null,
            categoryTotalsThisMonth = categoryTotalsThisPeriod,
            categoryHistoricalAvg3M = emptyMap(),
            timeRangeMode = TimeRangeMode.YEAR,
            periodStartEpoch = startEpoch,
            periodEndEpoch = endEpoch,
            activeInstallmentsRateTotal = activeInstallmentsRateTotal,
            openInstallmentsDebtTotal = openInstallmentsDebtTotal
        )
    }

    /**
     * Berechnet den exakten Abrechnungszeitraum für einen Monat und Starttag (1..28).
     * - startDay <= 1: voller Kalendermonat (01. bis Monatsletzter).
     * - startDay in 2..28: startDay des gewählten Monats bis (startDay - 1) des Folgemonats
     *   (z. B. 15.11.2026 bis 14.12.2026 – kein Tag wird doppelt gezählt).
     */
    fun resolveBillingPeriod(yearMonth: YearMonth, startDay: Int): Pair<LocalDate, LocalDate> {
        val clampedStartDay = startDay.coerceIn(1, 28)
        return if (clampedStartDay <= 1) {
            yearMonth.atDay(1) to yearMonth.atEndOfMonth()
        } else {
            val start = yearMonth.atDay(clampedStartDay)
            val end = yearMonth.plusMonths(1).atDay(clampedStartDay).minusDays(1)
            start to end
        }
    }

    /**
     * Bestimmt den YearMonth des aktiven Abrechnungszyklus, in dem [today] liegt.
     * Beispiel: am 07.12.2026 bei startDay = 15 liefert dies November 2026 (Zeitraum 15.11. – 14.12.2026).
     */
    fun resolveActiveYearMonth(today: LocalDate, startDay: Int): YearMonth {
        val clampedStartDay = startDay.coerceIn(1, 28)
        val ym = YearMonth.from(today)
        return if (clampedStartDay <= 1 || today.dayOfMonth >= clampedStartDay) {
            ym
        } else {
            ym.minusMonths(1)
        }
    }

    /**
     * Löst einen gewählten Kalendertag (1..31) in ein Datum innerhalb des Abrechnungszeitraums
     * von [yearMonth] + [startDay] auf (z. B. Tag 7 im Zyklus 15.11.–14.12. -> 07.12.).
     */
    fun resolveDateInBillingPeriod(yearMonth: YearMonth, startDay: Int, dayOfMonth: Int): LocalDate {
        val clampedStartDay = startDay.coerceIn(1, 28)
        return if (clampedStartDay <= 1) {
            yearMonth.atDay(dayOfMonth.coerceIn(1, yearMonth.lengthOfMonth()))
        } else if (dayOfMonth >= clampedStartDay) {
            yearMonth.atDay(dayOfMonth.coerceIn(clampedStartDay, yearMonth.lengthOfMonth()))
        } else {
            val nextYm = yearMonth.plusMonths(1)
            val maxDayInNext = (clampedStartDay - 1).coerceAtMost(nextYm.lengthOfMonth()).coerceAtLeast(1)
            nextYm.atDay(dayOfMonth.coerceIn(1, maxDayInNext))
        }
    }

    /**
     * Kompakte Darstellung für die TopAppBar bei individuellem Monatsrhythmus, z. B. "15.11. – 14.12.26".
     */
    fun formatCompactPeriodLabel(start: LocalDate, end: LocalDate): String {
        return "${start.format(dayMonthFormatter)} – ${end.format(shortYearDateFormatter)}"
    }

    /**
     * Volle Darstellung für die Einstellungen-Vorschau, z. B. "15.11. – 14.12.2026".
     */
    fun formatFullPeriodLabel(start: LocalDate, end: LocalDate): String {
        return "${start.format(dayMonthFormatter)} – ${end.format(shortDateFormatter)}"
    }

    fun computeBillingPeriod(yearMonth: YearMonth, billingStartDay: Int): Pair<LocalDate, LocalDate> {
        return resolveBillingPeriod(yearMonth, billingStartDay)
    }

    private fun computeSmoothedAnnualItems(
        categories: List<CategoryTabEntity>,
        allTransactions: List<TransactionEntity>,
        today: LocalDate
    ): List<SmoothedAnnualItem> {
        val result = mutableListOf<SmoothedAnnualItem>()
        val oneYearAgoEpoch = today.minusMonths(12).toEpochDay()

        for (cat in categories) {
            if (cat.smoothOver12Months && (cat.defaultAmount ?: 0.0) > 0.0) {
                val orig = cat.defaultAmount ?: 0.0
                val monthly = when (cat.billingInterval) {
                    BillingInterval.QUARTERLY -> orig / 3.0
                    else -> orig / 12.0
                }
                result.add(
                    SmoothedAnnualItem(
                        title = "${cat.name} (Jahres-/Quartals-Glättung)",
                        categoryName = cat.name,
                        originalAmount = orig,
                        billingInterval = cat.billingInterval,
                        monthlyShare = monthly
                    )
                )
            }
        }

        val coveredCategoryIds = categories.filter { it.smoothOver12Months && (it.defaultAmount ?: 0.0) > 0.0 }
            .map { it.id }
            .toSet()

        val smoothedTx = allTransactions.filter {
            it.smoothOver12Months &&
                it.dateEpochDay >= oneYearAgoEpoch &&
                it.categoryId !in coveredCategoryIds
        }
        for (tx in smoothedTx) {
            val monthly = when (tx.billingInterval) {
                BillingInterval.QUARTERLY -> tx.amount / 3.0
                else -> tx.amount / 12.0
            }
            result.add(
                SmoothedAnnualItem(
                    title = tx.title,
                    categoryName = tx.categoryName,
                    originalAmount = tx.amount,
                    billingInterval = tx.billingInterval,
                    monthlyShare = monthly
                )
            )
        }

        return result
    }

    private fun computeUpcomingDebitsForMonth(
        selectedYearMonth: YearMonth,
        today: LocalDate,
        referenceDay: Int,
        categories: List<CategoryTabEntity>,
        monthTransactions: List<TransactionEntity>
    ): List<UpcomingDebitItem> {
        if (referenceDay > selectedYearMonth.lengthOfMonth()) return emptyList()
        val list = mutableListOf<UpcomingDebitItem>()
        val maxDay = selectedYearMonth.lengthOfMonth()

        for (cat in categories) {
            if (cat.categoryType == CategoryType.INCOME) continue
            if (cat.smoothOver12Months && cat.billingInterval == BillingInterval.YEARLY) continue
            val dueDay = cat.dueDayOfMonth ?: continue
            val defaultAmt = cat.defaultAmount ?: continue
            if (defaultAmt <= 0.0) continue

            val effectiveDueDay = min(dueDay, maxDay)
            if (effectiveDueDay > referenceDay) {
                // Jede Buchung des Monats, die zu diesem Vertrag gehört (Kategorie, Name oder Betrag), zählt als gebucht -> nur 1x abziehen
                val alreadyBooked = monthTransactions.any {
                    !it.isIncome && (
                        it.categoryId == cat.id ||
                        it.categoryName.trim().equals(cat.name.trim(), ignoreCase = true) ||
                        it.title.trim().equals(cat.name.trim(), ignoreCase = true) ||
                        (abs(abs(it.amount) - defaultAmt) < 0.01 && it.title.contains(cat.name, ignoreCase = true))
                    )
                }
                if (!alreadyBooked) {
                    val dueDate = selectedYearMonth.atDay(effectiveDueDay)
                    val daysUntil = ChronoUnit.DAYS.between(today, dueDate).toInt().coerceAtLeast(0)
                    list.add(
                        UpcomingDebitItem(
                            title = cat.name,
                            categoryName = cat.name,
                            iconKey = cat.iconKey,
                            dueDayOfMonth = effectiveDueDay,
                            dueDateFormatted = dueDate.format(dayMonthFormatter),
                            daysUntilDue = daysUntil,
                            amount = defaultAmt
                        )
                    )
                }
            }
        }

        return list.sortedBy { it.dueDayOfMonth }
    }

    private fun buildDayLoadWave(
        selectedYearMonth: YearMonth,
        today: LocalDate,
        isCurrentMonth: Boolean,
        isFutureMonth: Boolean,
        expenseTransactions: List<TransactionEntity>,
        savingsTransactions: List<TransactionEntity>,
        upcomingDebits: List<UpcomingDebitItem>
    ): List<DayLoadPoint> {
        val daysInMonth = selectedYearMonth.lengthOfMonth()
        val rawPoints = (1..daysInMonth).map { day ->
            val dayTx = (expenseTransactions + savingsTransactions).filter { tx ->
                val txDate = LocalDate.ofEpochDay(tx.dateEpochDay)
                txDate.dayOfMonth == day && !tx.smoothOver12Months
            }
            val settled = dayTx.sumOf { abs(it.amount) }
            val upcomingOnDay = upcomingDebits.filter { it.dueDayOfMonth == day }
            val upcomingSum = upcomingOnDay.sumOf { abs(it.amount) }
            val total = settled + upcomingSum

            val items = mutableListOf<String>()
            dayTx.forEach { items.add("${it.title} (-${formatEuro(abs(it.amount))})") }
            upcomingOnDay.forEach { items.add("Geplant: ${it.title} (-${formatEuro(abs(it.amount))})") }

            val isToday = isCurrentMonth && today.dayOfMonth == day
            val isPastOrToday = when {
                isCurrentMonth -> day <= today.dayOfMonth
                isFutureMonth -> false
                else -> true
            }

            DayLoadPoint(
                dayOfMonth = day,
                settledAmount = settled,
                upcomingFixedAmount = upcomingSum,
                totalLoad = total,
                isToday = isToday,
                isPastOrToday = isPastOrToday,
                isPeak = false,
                items = items
            )
        }

        val maxLoad = rawPoints.maxOfOrNull { it.totalLoad } ?: 0.0
        val peakThreshold = max(65.0, maxLoad * 0.22)

        return rawPoints.map { point ->
            point.copy(isPeak = point.totalLoad >= peakThreshold || point.upcomingFixedAmount >= 25.0)
        }
    }

    private fun computeHistoricalAverages(
        referenceYm: YearMonth,
        monthsBack: Int,
        billingStartDay: Int,
        allTransactions: List<TransactionEntity>,
        smoothedMonthlyReserve: Double
    ): Pair<Double, Double> {
        var totalInc = 0.0
        var totalExp = 0.0
        var countedMonths = 0

        for (i in 1..monthsBack) {
            val ym = referenceYm.minusMonths(i.toLong())
            val (start, end) = computeBillingPeriod(ym, billingStartDay)
            val sEpoch = start.toEpochDay()
            val eEpoch = end.toEpochDay()
            val txInMonth = allTransactions.filter { it.dateEpochDay in sEpoch..eEpoch }
            if (txInMonth.isNotEmpty()) {
                val inc = txInMonth.filter { it.transactionType == TransactionType.INCOME }.sumOf { it.amount }
                val exp = txInMonth
                    .filter { it.transactionType == TransactionType.EXPENSE && !it.smoothOver12Months }
                    .sumOf { it.amount } + smoothedMonthlyReserve
                totalInc += inc
                totalExp += exp
                countedMonths++
            }
        }

        if (countedMonths == 0) return 0.0 to 0.0
        return (totalInc / countedMonths) to (totalExp / countedMonths)
    }

    private fun computeWeekdayWeekendBurnRate(
        referenceYm: YearMonth,
        allTransactions: List<TransactionEntity>
    ): Pair<Double, Double> {
        val startDate = referenceYm.minusMonths(3).atDay(1)
        val endDate = LocalDate.now()
        val sEpoch = startDate.toEpochDay()
        val eEpoch = endDate.toEpochDay()

        val variableTx = allTransactions.filter {
            it.dateEpochDay in sEpoch..eEpoch &&
                it.transactionType == TransactionType.EXPENSE &&
                !it.isFixedRecurring &&
                !it.smoothOver12Months
        }

        if (variableTx.isEmpty()) return 0.0 to 0.0

        var weekdaySpend = 0.0
        var weekendSpend = 0.0
        for (tx in variableTx) {
            val d = LocalDate.ofEpochDay(tx.dateEpochDay)
            if (d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY) {
                weekendSpend += tx.amount
            } else {
                weekdaySpend += tx.amount
            }
        }

        var totalWeekdays = 0
        var totalWeekendDays = 0
        var cursor = startDate
        while (!cursor.isAfter(endDate)) {
            if (cursor.dayOfWeek == DayOfWeek.SATURDAY || cursor.dayOfWeek == DayOfWeek.SUNDAY) {
                totalWeekendDays++
            } else {
                totalWeekdays++
            }
            cursor = cursor.plusDays(1)
        }

        val avgWeekday = if (totalWeekdays > 0) weekdaySpend / totalWeekdays else 0.0
        val avgWeekend = if (totalWeekendDays > 0) weekendSpend / totalWeekendDays else 0.0
        return avgWeekday to avgWeekend
    }

    private fun computeCategory3MonthAverages(
        currentYm: YearMonth,
        categories: List<CategoryTabEntity>,
        allTransactions: List<TransactionEntity>
    ): Map<Long, Double> {
        val result = mutableMapOf<Long, Double>()
        for (cat in categories) {
            var sum = 0.0
            var monthsWithData = 0
            for (i in 1..3) {
                val ym = currentYm.minusMonths(i.toLong())
                val start = ym.atDay(1).toEpochDay()
                val end = ym.atEndOfMonth().toEpochDay()
                val monthCatTx = allTransactions.filter {
                    it.categoryId == cat.id &&
                        it.dateEpochDay in start..end &&
                        it.transactionType != TransactionType.INCOME
                }
                if (monthCatTx.isNotEmpty()) {
                    val mSum = monthCatTx.sumOf { tx ->
                        if (tx.smoothOver12Months && tx.billingInterval == BillingInterval.YEARLY) tx.amount / 12.0
                        else if (tx.smoothOver12Months && tx.billingInterval == BillingInterval.QUARTERLY) tx.amount / 3.0
                        else tx.amount
                    }
                    sum += mSum
                    monthsWithData++
                }
            }
            result[cat.id] = if (monthsWithData > 0) sum / monthsWithData else (cat.defaultAmount ?: 0.0)
        }
        return result
    }

    private fun computeRadarAnomalies(
        categories: List<CategoryTabEntity>,
        currentTotals: Map<Long, Double>,
        avg3MonthMap: Map<Long, Double>
    ): List<RadarAnomalyAlert> {
        val alerts = mutableListOf<RadarAnomalyAlert>()
        for (cat in categories) {
            if (cat.categoryType == CategoryType.INCOME || cat.categoryType == CategoryType.SAVINGS) continue
            val current = currentTotals[cat.id] ?: 0.0
            if (current <= 0.0) continue

            val avg3M = avg3MonthMap[cat.id] ?: 0.0
            val limit = cat.monthlyBudgetLimit

            if (limit != null && limit > 0.0 && current > limit) {
                val pct = (((current - limit) / limit) * 100.0).roundToInt()
                alerts.add(
                    RadarAnomalyAlert(
                        categoryId = cat.id,
                        categoryName = cat.name,
                        currentSpent = current,
                        referenceAmount = limit,
                        percentageExceeded = pct,
                        title = "Budget-Limit überschritten: ${cat.name} (+$pct %)",
                        detail = "Aktuell ${formatEuro(current)} ausgegeben (Budget-Limit: ${formatEuro(limit)}, 3M-Schnitt: ${formatEuro(avg3M)}).",
                        severity = AlertSeverity.CRITICAL
                    )
                )
            } else if (avg3M >= 20.0 && current > avg3M * 1.20 && (current - avg3M) >= 15.0) {
                val pct = (((current - avg3M) / avg3M) * 100.0).roundToInt()
                alerts.add(
                    RadarAnomalyAlert(
                        categoryId = cat.id,
                        categoryName = cat.name,
                        currentSpent = current,
                        referenceAmount = avg3M,
                        percentageExceeded = pct,
                        title = "Schleichende Kosten erkannt: ${cat.name} (+$pct % über 3M-Ø)",
                        detail = "Aktuell ${formatEuro(current)} statt Ø ${formatEuro(avg3M)} in den letzten 3 Monaten.",
                        severity = AlertSeverity.WARNING
                    )
                )
            }
        }
        return alerts.sortedByDescending { it.percentageExceeded }
    }

    private fun computeContractExpiryAlerts(
        categories: List<CategoryTabEntity>,
        today: LocalDate
    ): List<ContractExpiryAlert> {
        val alerts = mutableListOf<ContractExpiryAlert>()
        for (cat in categories) {
            val endEpoch = cat.contractEndDateEpochDay ?: continue
            val endDate = LocalDate.ofEpochDay(endEpoch)
            val daysRemaining = ChronoUnit.DAYS.between(today, endDate).toInt()
            if (daysRemaining in -7..30) {
                alerts.add(
                    ContractExpiryAlert(
                        categoryId = cat.id,
                        categoryName = cat.name,
                        expiryDateFormatted = endDate.format(shortDateFormatter),
                        daysRemaining = daysRemaining,
                        contractAmount = cat.defaultAmount
                    )
                )
            }
        }
        return alerts.sortedBy { it.daysRemaining }
    }

    /**
     * Simuliert einen Spontankauf ("Check: 85 €") inkl. Grün/Gelb/Rot-Ampel,
     * Berücksichtigung aller kommenden Fixkosten-Abbuchungen und Arbeitsstunden-Umrechnung.
     * Komplett ohne rohe Markdown-Sternchen (**).
     */
    fun simulateWhatIfPurchase(
        amount: Double,
        snapshot: DashboardAnalysisSnapshot,
        hourlyWage: Double
    ): WhatIfSimulationResult {
        val workHoursText = if (hourlyWage > 0.0) {
            val totalMinutes = ((amount / hourlyWage) * 60.0).roundToInt()
            val hours = totalMinutes / 60
            val minutes = totalMinutes % 60
            if (hours > 0) {
                "$hours Std. $minutes Min. Netto-Arbeitszeit (bei ${formatEuro(hourlyWage)}/Std.)"
            } else {
                "$minutes Min. Netto-Arbeitszeit (bei ${formatEuro(hourlyWage)}/Std.)"
            }
        } else {
            "Stundenlohn noch auf 0,00 €/Std. (in Einstellungen eintragbar)"
        }

        val remainingAfter = snapshot.remainingFreeBudgetMonth - amount
        val newDailyBudget = remainingAfter / snapshot.remainingDaysInMonth.toDouble()
        val dailyReduction = amount / snapshot.remainingDaysInMonth.toDouble()

        val status = when {
            remainingAfter < 0.0 -> TrafficLightStatus.RED
            newDailyBudget < snapshot.baseDailyBudget * 0.65 || remainingAfter < 60.0 -> TrafficLightStatus.YELLOW
            else -> TrafficLightStatus.GREEN
        }

        val explanation = buildString {
            appendLine("Ampel-Bewertung: ${status.label}")
            appendLine()
            appendLine("• Kaufbetrag: ${formatEuro(amount)}")
            appendLine("• Arbeitszeit-Äquivalent: $workHoursText")
            appendLine("• Geschützte offene Fixkosten diesen Monat: ${formatEuro(snapshot.openUpcomingFixedTotal)} (${snapshot.upcomingDebits.size} anstehende Abbuchungen sind bereits sicher reserviert)")
            appendLine("• Freies Restbudget nach Kauf: ${formatEuro(remainingAfter)} (vorher: ${formatEuro(snapshot.remainingFreeBudgetMonth)})")
            appendLine("• Neues Tagesbudget (${snapshot.remainingDaysInMonth} Resttage): ${formatEuro(newDailyBudget)}/Tag (vorher: ${formatEuro(snapshot.dynamicDailyBudgetToday)}/Tag, also -${formatEuro(dailyReduction)}/Tag)")
            appendLine()
            when (status) {
                TrafficLightStatus.GREEN -> append("Fazit: Du kannst dir diese Ausgabe problemlos leisten, ohne deine kommenden Fixkosten oder dein Sparziel zu gefährden.")
                TrafficLightStatus.YELLOW -> append("Fazit: Der Kauf ist machbar und deine Fixkosten bleiben gedeckt, aber dein tägliches Alltagsbudget sinkt für den Rest des Monats spürbar auf ${formatEuro(newDailyBudget)}/Tag.")
                TrafficLightStatus.RED -> append("Fazit: Achtung! Dieser Kauf übersteigt dein freies Monatsbudget um ${formatEuro(abs(remainingAfter))} und würde deine Rücklagen für kommende Fixkosten (${formatEuro(snapshot.openUpcomingFixedTotal)}) oder deine Sparrate angreifen.")
            }
        }

        return WhatIfSimulationResult(
            requestedAmount = amount,
            status = status,
            workHoursText = workHoursText,
            hourlyWage = hourlyWage,
            currentDailyBudget = snapshot.dynamicDailyBudgetToday,
            newDailyBudgetAfterPurchase = newDailyBudget,
            remainingFreeMonthBudgetAfter = remainingAfter,
            openFixedCostsProtected = snapshot.openUpcomingFixedTotal,
            explanation = explanation
        )
    }

    /**
     * Lokaler Rule- & Intent-Based Natural Language Parser für den deutschen Q&A-Finanz-Chat.
     * Komplett ohne rohe Markdown-Sternchen (**).
     */
    fun answerUserQuery(
        rawQuery: String,
        snapshot: DashboardAnalysisSnapshot,
        categories: List<CategoryTabEntity>,
        hourlyWage: Double
    ): String {
        val query = rawQuery.trim()
        val lower = query.lowercase(Locale.GERMAN)

        val hasCheckIntent = lower.startsWith("check") ||
            lower.contains("leisten") ||
            lower.contains("was wäre wenn") ||
            lower.contains("kaufen") ||
            lower.contains("stunde") ||
            Regex("""^\d+(?:[.,]\d{1,2})?\s*(?:€|euro|eur)?$""").matches(lower)

        if (hasCheckIntent) {
            val numberMatch = Regex("""(\d+(?:[.,]\d{1,2})?)""").find(lower)
            val parsedAmount = numberMatch?.groupValues?.get(1)?.replace(",", ".")?.toDoubleOrNull()
            if (parsedAmount != null && parsedAmount > 0.0) {
                return simulateWhatIfPurchase(parsedAmount, snapshot, hourlyWage).explanation
            }
        }

        if (lower.contains("hilfe") || lower.contains("was kannst du") || lower.contains("befehl") || lower.contains("beispiel")) {
            return buildString {
                appendLine("Lokale Smart Finance Hybrid-KI – Übersicht & Fragen:")
                appendLine("Ich arbeite zu 100 % lokal auf deinem Gerät und kenne alle Zahlen deiner Datenbank in Echtzeit.")
                appendLine()
                appendLine("Frag mich zum Beispiel:")
                appendLine("1. \"Wie viel habe ich heute/diesen Monat noch frei?\"")
                appendLine("2. \"Wann geht die nächste Zahlung ab?\"")
                appendLine("3. \"Was wird diese Woche noch abgebucht?\"")
                appendLine("4. \"Wann geht im Monat am meisten ab?\"")
                appendLine("5. \"Was gebe ich im Schnitt für Versicherungen / Handyvertrag aus?\"")
                appendLine("6. \"Reicht mein Geld bis Monatsende?\"")
                appendLine("7. \"Wann erreiche ich mein Sparziel?\"")
                appendLine("8. \"Check: 85 €\" (Was-wäre-wenn-Simulator mit Grün/Gelb/Rot-Ampel + Arbeitsstunden-Rechner)")
                appendLine()
                appendLine("Integrierte SmartFinance-Module (AppHelpRegistry):")
                AppHelpRegistry.helpEntries.forEach { entry ->
                    appendLine("• ${entry.title}")
                }
            }.trim()
        }

        val matchedCat = categories.firstOrNull { cat ->
            lower.contains(cat.name.lowercase(Locale.GERMAN)) ||
                (cat.name == "Versicherung" && lower.contains("versicherung") && !lower.contains("kfz")) ||
                (cat.name == "Handyvertrag" && (lower.contains("handy") || lower.contains("mobilfunk") || lower.contains("tarif"))) ||
                (cat.name == "Kfz-Versicherung" && (lower.contains("kfz") || lower.contains("auto")))
        }
        if (matchedCat != null && (lower.contains("schnitt") || lower.contains("durchschnitt") || lower.contains("gebe ich") || lower.contains("kostet") || lower.contains("wie viel"))) {
            val currentMonthVal = snapshot.categoryTotalsThisMonth[matchedCat.id] ?: 0.0
            val avg3M = snapshot.categoryHistoricalAvg3M[matchedCat.id] ?: 0.0
            val hours = if (hourlyWage > 0.0) (avg3M / hourlyWage) else 0.0
            return buildString {
                appendLine("Kategorie-Analyse: ${matchedCat.name}")
                if (hourlyWage > 0.0) {
                    appendLine("• 3-Monats-Durchschnitt: ${formatEuro(avg3M)} / Monat (ca. ${String.format(Locale.GERMAN, "%.1f", hours)} Arbeitsstunden)")
                } else {
                    appendLine("• 3-Monats-Durchschnitt: ${formatEuro(avg3M)} / Monat")
                }
                appendLine("• Aktueller Monat (${snapshot.monthTitleFormatted}): ${formatEuro(currentMonthVal)}")
                if (matchedCat.monthlyBudgetLimit != null) {
                    appendLine("• Gesetztes Budget-Limit: ${formatEuro(matchedCat.monthlyBudgetLimit)}")
                }
                if (matchedCat.dueDayOfMonth != null) {
                    appendLine("• Fälligkeitstag im Monat: jeweils am ${matchedCat.dueDayOfMonth}. des Monats")
                }
                if (matchedCat.smoothOver12Months && matchedCat.defaultAmount != null) {
                    appendLine("• 1/12-Glätter aktiv: Jahresbetrag ${formatEuro(matchedCat.defaultAmount)} wird mit ${formatEuro(matchedCat.defaultAmount / 12.0)}/Monat geglättet.")
                }
            }.trim()
        }

        if (lower.contains("am meisten") || lower.contains("spitze") || lower.contains("peak") || lower.contains("welle") || lower.contains("belastung")) {
            return buildString {
                appendLine("Monats-Belastungswelle (${snapshot.monthTitleFormatted}):")
                appendLine("Am meisten Geld geht im ${snapshot.peakPeriodDescription} ab:")
                appendLine("• Monatsanfang (Tag 1–10): ${formatEuro(snapshot.loadStartThird)}")
                appendLine("• Monatsmitte (Tag 11–20): ${formatEuro(snapshot.loadMiddleThird)}")
                appendLine("• Monatsende (Tag 21–31): ${formatEuro(snapshot.loadEndThird)}")
            }.trim()
        }

        if (lower.contains("nächste zahlung") || lower.contains("nächste abbuchung") || lower.contains("abgebucht") || lower.contains("diese woche") || lower.contains("offen") || lower.contains("wächter")) {
            return buildString {
                appendLine("Abbuchungs-Wächter Status:")
                appendLine("• ${snapshot.nextDebitHeadline}")
                appendLine("• Gesamt noch offen diesen Monat: ${formatEuro(snapshot.openUpcomingFixedTotal)}")
                if (snapshot.upcomingDebits.isNotEmpty()) {
                    appendLine()
                    appendLine("Anstehende Abbuchungen im Detail:")
                    snapshot.upcomingDebits.forEach { item ->
                        appendLine("• Am ${item.dueDateFormatted} (in ${item.daysUntilDue} T.): ${item.title} – ${formatEuro(item.amount)}")
                    }
                }
            }.trim()
        }

        if (lower.contains("sparziel") || lower.contains("etappe") || lower.contains("notgroschen") || lower.contains("sparen")) {
            val sp = snapshot.savingsProgress
            return if (sp != null) {
                buildString {
                    appendLine("Etappen-Sparziel-Prognose (${sp.goal.title}):")
                    appendLine("• Aktueller Stand: ${formatEuro(sp.totalSaved)} von ${formatEuro(sp.targetAmount)} (${(sp.progressFraction * 100).roundToInt()} %)")
                    appendLine("• Noch fehlender Betrag: ${formatEuro(sp.remainingAmount)}")
                    appendLine("• Monatliche Dauer-Sparrate: ${formatEuro(sp.effectiveMonthlyRate)} (jeweils am ${sp.goal.dueDayOfMonth}. des Monats)")
                    appendLine("• KI-Prognose: ${sp.estimatedCompletionText}")
                }.trim()
            } else {
                "Du hast aktuell noch kein Sparziel angelegt. Wechsle unten in den Tab 'Sparbooster', um deine 3.000-€-Etappe zu starten."
            }
        }

        if (lower.contains("reicht mein geld") || lower.contains("monatsende") || lower.contains("prognose") || lower.contains("burn")) {
            return buildString {
                appendLine("KI-Monatsend-Prognose (${snapshot.monthTitleFormatted}):")
                appendLine("• Aktuell freies Restbudget (nach Abzug aller offenen Fixkosten): ${formatEuro(snapshot.remainingFreeBudgetMonth)}")
                appendLine("• Dein Ausgaben-Muster (Burn-Rate): Ø ${formatEuro(snapshot.weekdayBurnRate)} an Werktagen (Mo–Fr) vs. Ø ${formatEuro(snapshot.weekendBurnRate)} am Wochenende (Sa–So).")
                appendLine("• Prognostizierter Überschuss am Monatsende: ${formatEuro(snapshot.projectedEndOfMonthBalance)}")
                if (snapshot.projectedEndOfMonthBalance >= 0.0) {
                    appendLine("Fazit: Ja, dein Geld reicht bei deinem aktuellen Ausgaben-Tempo sicher bis zum Monatsende.")
                } else {
                    appendLine("Fazit: Vorsicht! Wenn du dein aktuelles Tempo beibehältst, fehlen am Monatsende ca. ${formatEuro(abs(snapshot.projectedEndOfMonthBalance))}. Halte dich an dein Tagesbudget von ${formatEuro(snapshot.dynamicDailyBudgetToday)}/Tag.")
                }
            }.trim()
        }

        if (lower.contains("frei") || lower.contains("tagesbudget") || lower.contains("restbudget") || lower.contains("heute") || lower.contains("budget")) {
            val rolloverSign = if (snapshot.rolloverDeltaPerDay >= 0) "+" else ""
            return buildString {
                appendLine("Dein aktuelles Frei- & Tagesbudget (${snapshot.monthTitleFormatted}):")
                appendLine("• Freies Tagesbudget heute: ${formatEuro(snapshot.dynamicDailyBudgetToday)} / Tag")
                appendLine("• Rollover-Effekt: $rolloverSign${formatEuro(snapshot.rolloverDeltaPerDay)}/Tag gegenüber dem Basis-Tagessatz (${formatEuro(snapshot.baseDailyBudget)}/Tag)")
                appendLine("• Freies Restbudget für den gesamten Monat (${snapshot.remainingDaysInMonth} Resttage): ${formatEuro(snapshot.remainingFreeBudgetMonth)}")
                appendLine("• Bereits geschützte Rücklagen: ${formatEuro(snapshot.openUpcomingFixedTotal)} offene Fixkosten + ${formatEuro(snapshot.smoothedMonthlyReserveTotal)} (1/12-Jahresglättung) sind bereits abgezogen.")
            }.trim()
        }

        return buildString {
            appendLine("Smart Finance KI-Kurzbericht (${snapshot.monthTitleFormatted}):")
            appendLine("• Freies Tagesbudget heute: ${formatEuro(snapshot.dynamicDailyBudgetToday)} (Restmonat frei: ${formatEuro(snapshot.remainingFreeBudgetMonth)})")
            appendLine("• Abbuchungs-Wächter: ${snapshot.nextDebitHeadline}")
            appendLine("• Monatsend-Prognose: ${formatEuro(snapshot.projectedEndOfMonthBalance)}")
            if (snapshot.radarAlerts.isNotEmpty()) {
                appendLine("• Kosten-Radar: ${snapshot.radarAlerts.first().title}")
            }
            appendLine()
            append("Tipp: Schreibe z. B. 'Check: 85 €' für den Was-wäre-wenn-Kaufsimulator oder 'Hilfe' für alle Beispiel-Fragen.")
        }.trim()
    }

    fun formatEuro(amount: Double): String {
        return String.format(Locale.GERMAN, "%,.2f €", amount)
    }

    fun formatEuroWhole(amount: Double): String {
        return String.format(Locale.GERMAN, "%,.0f €", amount)
    }

    /**
     * Zentrale, robuste Parsing-Funktion für deutsche und internationale Betragsangaben:
     * unterstützt u. a. "136,91", "136.91", "1.234,56", "1.250", "550", "45.33 €" sowie Leerzeichen.
     */
    fun parseGermanAmount(input: String): Double? {
        if (input.isBlank()) return null
        val cleaned = input
            .replace("€", "")
            .replace("EUR", "", ignoreCase = true)
            .replace("\u00A0", "")
            .replace(" ", "")
            .trim()
        if (cleaned.isEmpty()) return null

        val normalized = when {
            cleaned.contains(".") && cleaned.contains(",") -> {
                if (cleaned.lastIndexOf(",") > cleaned.lastIndexOf(".")) {
                    // Deutsches Format: 1.234,56 -> 1234.56
                    cleaned.replace(".", "").replace(",", ".")
                } else {
                    // Englisches Format: 1,234.56 -> 1234.56
                    cleaned.replace(",", "")
                }
            }
            cleaned.contains(",") -> {
                cleaned.replace(",", ".")
            }
            cleaned.contains(".") -> {
                val parts = cleaned.split(".")
                val head = parts.first().removePrefix("-").removePrefix("+")
                val isGermanThousandsOnly = parts.size >= 2 &&
                    head.length in 1..3 && head.all(Char::isDigit) &&
                    parts.drop(1).all { it.length == 3 && it.all(Char::isDigit) }
                if (isGermanThousandsOnly) {
                    cleaned.replace(".", "")
                } else {
                    cleaned
                }
            }
            else -> cleaned
        }
        return normalized.toDoubleOrNull()
    }

    fun parseEuroAmount(raw: String): Double? = parseGermanAmount(raw)
}
