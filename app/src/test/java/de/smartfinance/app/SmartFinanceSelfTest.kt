package de.smartfinance.app

import de.smartfinance.app.data.local.BillingInterval
import de.smartfinance.app.data.local.CategoryTabEntity
import de.smartfinance.app.data.local.CategoryType
import de.smartfinance.app.data.local.TransactionEntity
import de.smartfinance.app.data.local.TransactionType
import de.smartfinance.app.domain.ReceiptOcrParser
import de.smartfinance.app.domain.SmartFinanceEngine
import de.smartfinance.app.domain.TimeRangeMode
import de.smartfinance.app.ui.SmartFinanceViewModel
import de.smartfinance.app.ui.SortType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/**
 * Automatische JUnit-Selbsttests für SmartFinance (Qualitäts-Autopilot gem. QA_AUTOPILOT.md):
 *
 * Test 1: Mathe-Check (2.500 € Gehalt (+) minus 400 € Verträge (-) minus 100 € Ausgabe (-) = exakt 2.000,00 € verfügbar).
 * Test 2: Ansichten-Umrechnung (Woche, Monat, Jahr inkl. 12x Monatsfixkosten + Jahreskosten).
 * Test 3: Duplikat-Schutz (Verhindert doppelte / case-insensitive Kategorien).
 * Test 4: Null-Start (Frische Datenbank startet exakt bei 0,00 €).
 */
class SmartFinanceSelfTest {

    private val testToday = LocalDate.of(2026, 11, 16)
    private val testYearMonth = YearMonth.of(2026, 11)

    /**
     * Test 1 (Mathe-Check):
     * 2.500 € Gehalt (+) minus 400 € Verträge (-) minus 100 € Ausgabe (-) MUSS exakt 2.000,00 € ergeben.
     */
    @Test
    fun test1_mathCheck_salaryMinusContractsMinusExpense() {
        val incomeCat = CategoryTabEntity(
            id = 1L,
            name = "Gehalt",
            iconKey = "income",
            colorHex = 0xFF10B981,
            categoryType = CategoryType.INCOME,
            defaultAmount = 2500.0,
            billingInterval = BillingInterval.MONTHLY
        )
        val contractCat = CategoryTabEntity(
            id = 2L,
            name = "Wohnungsmiete",
            iconKey = "home",
            colorHex = 0xFFEF4444,
            categoryType = CategoryType.FIXED_EXPENSE,
            defaultAmount = 400.0,
            dueDayOfMonth = 1,
            billingInterval = BillingInterval.MONTHLY
        )
        val variableCat = CategoryTabEntity(
            id = 3L,
            name = "Lebensmittel",
            iconKey = "cart",
            colorHex = 0xFF3B82F6,
            categoryType = CategoryType.VARIABLE_EXPENSE,
            monthlyBudgetLimit = 300.0
        )

        val categories = listOf(incomeCat, contractCat, variableCat)

        // Buchung 1: Gehalt 2.500 € (+)
        val salaryTx = TransactionEntity(
            id = 101L,
            title = "Monatsgehalt",
            amount = 2500.0,
            transactionType = TransactionType.INCOME,
            categoryId = incomeCat.id,
            categoryName = incomeCat.name,
            dateEpochDay = testToday.toEpochDay()
        )

        // Buchung 2: Feste Miete 400 € (-)
        val rentTx = TransactionEntity(
            id = 102L,
            title = "Miete",
            amount = 400.0,
            transactionType = TransactionType.EXPENSE,
            categoryId = contractCat.id,
            categoryName = contractCat.name,
            dateEpochDay = testToday.toEpochDay(),
            isFixedRecurring = true
        )

        // Buchung 3: Variable Ausgabe 100 € (-)
        val foodTx = TransactionEntity(
            id = 103L,
            title = "Wocheneinkauf",
            amount = 100.0,
            transactionType = TransactionType.EXPENSE,
            categoryId = variableCat.id,
            categoryName = variableCat.name,
            dateEpochDay = testToday.toEpochDay(),
            isFixedRecurring = false
        )

        val transactions = listOf(salaryTx, rentTx, foodTx)

        val snapshot = SmartFinanceEngine.analyzeMonth(
            selectedYearMonth = testYearMonth,
            today = testToday,
            billingStartDay = 1,
            avgWindowMonths = 3,
            categories = categories,
            allTransactions = transactions,
            savingsGoals = emptyList()
        )

        // Erwartetes freies Restbudget: 2.500 € - 400 € - 100 € = exakt 2.000,00 €
        assertEquals(2500.0, snapshot.actualIncome, 0.001)
        assertEquals(500.0, snapshot.actualExpensesRaw, 0.001)
        assertEquals(2000.0, snapshot.remainingFreeBudgetMonth, 0.001)

        // Prüfung Komma-Toleranz Parser
        val parsedComma = SmartFinanceEngine.parseEuroAmount("2.500,00")
        val parsedDot = SmartFinanceEngine.parseEuroAmount("2500.00")
        val parsedSmallComma = SmartFinanceEngine.parseEuroAmount("12,50")
        val parsedSmallDot = SmartFinanceEngine.parseEuroAmount("12.50")
        assertEquals(2500.0, parsedComma ?: 0.0, 0.001)
        assertEquals(2500.0, parsedDot ?: 0.0, 0.001)
        assertEquals(12.50, parsedSmallComma ?: 0.0, 0.001)
        assertEquals(12.50, parsedSmallDot ?: 0.0, 0.001)
    }

    /**
     * Test 2 (Ansichten-Umrechnung):
     * Prüft die korrekte Berechnung für Woche, Monat und Jahr.
     * Jahresansicht = 12× monatliche Fixkosten + Jahresversicherungen + Einzelbuchungen.
     */
    @Test
    fun test2_viewConversion_weekMonthYear() {
        val incomeCat = CategoryTabEntity(
            id = 1L,
            name = "Gehalt",
            iconKey = "income",
            colorHex = 0xFF10B981,
            categoryType = CategoryType.INCOME,
            defaultAmount = 3000.0,
            billingInterval = BillingInterval.MONTHLY
        )
        val monthlyContract = CategoryTabEntity(
            id = 2L,
            name = "Handyvertrag",
            iconKey = "phone",
            colorHex = 0xFFEF4444,
            categoryType = CategoryType.FIXED_EXPENSE,
            defaultAmount = 50.0,
            dueDayOfMonth = 10,
            billingInterval = BillingInterval.MONTHLY
        )
        val yearlyInsurance = CategoryTabEntity(
            id = 3L,
            name = "Kfz-Haftpflicht",
            iconKey = "car",
            colorHex = 0xFFEF4444,
            categoryType = CategoryType.FIXED_EXPENSE,
            defaultAmount = 240.0,
            dueDayOfMonth = 1,
            billingInterval = BillingInterval.YEARLY
        )
        val variableCat = CategoryTabEntity(
            id = 4L,
            name = "Freizeit",
            iconKey = "leisure",
            colorHex = 0xFF3B82F6,
            categoryType = CategoryType.VARIABLE_EXPENSE
        )

        val categories = listOf(incomeCat, monthlyContract, yearlyInsurance, variableCat)

        val expenseTx = TransactionEntity(
            id = 201L,
            title = "Konzert",
            amount = 160.0,
            transactionType = TransactionType.EXPENSE,
            categoryId = variableCat.id,
            categoryName = variableCat.name,
            dateEpochDay = testToday.toEpochDay()
        )

        val transactions = listOf(expenseTx)

        // 1. Jahres-Analyse (Jahr 2026)
        val yearSnapshot = SmartFinanceEngine.analyzeYear(
            selectedYear = 2026,
            today = testToday,
            billingStartDay = 1,
            avgWindowMonths = 3,
            categories = categories,
            allTransactions = transactions,
            savingsGoals = emptyList()
        )

        // 12 × 3.000 € = 36.000 € Jahreseinkommen
        assertEquals(36000.0, yearSnapshot.targetIncome, 0.001)

        // Fixkosten im Jahr = 12 × 50 € (Monatsvertrag) + 1 × 240 € (Jahresversicherung) = 600 € + 240 € = 840 €
        // Variable Ausgabe = 160 €
        // Restbudget im Jahr = 36.000 € - 840 € - 160 € = 35.000,00 €
        assertEquals(35000.0, yearSnapshot.remainingFreeBudgetMonth, 0.001)

        // 2. Wochen-Analyse
        val weekSnapshot = SmartFinanceEngine.analyzeWeek(
            selectedDate = testToday,
            today = testToday,
            billingStartDay = 1,
            avgWindowMonths = 3,
            categories = categories,
            allTransactions = transactions,
            savingsGoals = emptyList()
        )
        assertNotNull(weekSnapshot)
        assertTrue(weekSnapshot.monthTitleFormatted.startsWith("KW"))

        // 3. Modus-Umschaltung via analyzePeriod
        val periodWeek = SmartFinanceEngine.analyzePeriod(
            mode = TimeRangeMode.WEEK,
            selectedDate = testToday,
            today = testToday,
            billingStartDay = 1,
            avgWindowMonths = 3,
            categories = categories,
            allTransactions = transactions,
            savingsGoals = emptyList()
        )
        assertEquals(TimeRangeMode.WEEK, periodWeek.timeRangeMode)

        val periodMonth = SmartFinanceEngine.analyzePeriod(
            mode = TimeRangeMode.MONTH,
            selectedDate = testToday,
            today = testToday,
            billingStartDay = 1,
            avgWindowMonths = 3,
            categories = categories,
            allTransactions = transactions,
            savingsGoals = emptyList()
        )
        assertEquals(TimeRangeMode.MONTH, periodMonth.timeRangeMode)

        val periodYear = SmartFinanceEngine.analyzePeriod(
            mode = TimeRangeMode.YEAR,
            selectedDate = testToday,
            today = testToday,
            billingStartDay = 1,
            avgWindowMonths = 3,
            categories = categories,
            allTransactions = transactions,
            savingsGoals = emptyList()
        )
        assertEquals(TimeRangeMode.YEAR, periodYear.timeRangeMode)
    }

    /**
     * Test 3 (Duplikat-Schutz):
     * Prüft, dass identische Kategorien (auch bei Groß-/Kleinschreibung) dedupliziert werden.
     */
    @Test
    fun test3_duplicateGuard_identicalCategoriesPrevented() {
        val catListWithDuplicates = listOf(
            CategoryTabEntity(id = 1L, name = "Lebensmittel", iconKey = "cart", colorHex = 0L),
            CategoryTabEntity(id = 2L, name = "lebensmittel", iconKey = "cart", colorHex = 0L),
            CategoryTabEntity(id = 3L, name = " LEBENSMITTEL ", iconKey = "cart", colorHex = 0L),
            CategoryTabEntity(id = 4L, name = "Handyvertrag", iconKey = "phone", colorHex = 0L),
            CategoryTabEntity(id = 5L, name = "Handyvertrag", iconKey = "phone", colorHex = 0L),
            CategoryTabEntity(id = 6L, name = "Miete", iconKey = "home", colorHex = 0L)
        )

        // Deduplizierungs-Logik (entspricht deduplicateCategories() aus FinanceRepository)
        val seen = mutableSetOf<String>()
        val deduplicated = mutableListOf<CategoryTabEntity>()
        for (cat in catListWithDuplicates) {
            val key = cat.name.trim().lowercase()
            if (key !in seen) {
                seen.add(key)
                deduplicated.add(cat)
            }
        }

        // Es dürfen genau 3 eindeutige Kategorien verbleiben (Lebensmittel, Handyvertrag, Miete)
        assertEquals(3, deduplicated.size)
        assertEquals("Lebensmittel", deduplicated[0].name)
        assertEquals("Handyvertrag", deduplicated[1].name)
        assertEquals("Miete", deduplicated[2].name)
    }

    /**
     * Test 4 (Null-Start):
     * Prüft, dass eine frische Datenbank exakt bei 0,00 € startet.
     */
    @Test
    fun test4_zeroStart_freshDatabaseStartsAtZero() {
        // Frische Standard-Kategorien ohne vorgegebene Beträge (defaultAmount = 0.0)
        val cleanSeedCategories = listOf(
            CategoryTabEntity(id = 1L, name = "Lebensmittel", iconKey = "cart", colorHex = 0L, categoryType = CategoryType.VARIABLE_EXPENSE, defaultAmount = 0.0, monthlyBudgetLimit = 0.0),
            CategoryTabEntity(id = 2L, name = "Miete", iconKey = "home", colorHex = 0L, categoryType = CategoryType.FIXED_EXPENSE, defaultAmount = 0.0, monthlyBudgetLimit = 0.0),
            CategoryTabEntity(id = 3L, name = "Gehalt", iconKey = "income", colorHex = 0L, categoryType = CategoryType.INCOME, defaultAmount = 0.0, monthlyBudgetLimit = 0.0)
        )

        val emptyTransactions = emptyList<TransactionEntity>()

        val snapshot = SmartFinanceEngine.analyzeMonth(
            selectedYearMonth = testYearMonth,
            today = testToday,
            billingStartDay = 1,
            avgWindowMonths = 3,
            categories = cleanSeedCategories,
            allTransactions = emptyTransactions,
            savingsGoals = emptyList()
        )

        // Alles muss exakt 0,00 € sein
        assertEquals(0.0, snapshot.actualIncome, 0.001)
        assertEquals(0.0, snapshot.actualExpensesRaw, 0.001)
        assertEquals(0.0, snapshot.remainingFreeBudgetMonth, 0.001)
        assertEquals(0.0, snapshot.dynamicDailyBudgetToday, 0.001)
        assertEquals(0.0, snapshot.baseDailyBudget, 0.001)
    }

    /**
     * Test 5 (Ratenzahlungen & Offene Posten):
     * Prüft die automatische Fälligkeits- und Tilgungsberechnung, Sonderzahlungen,
     * Komplett-Ablösung sowie die Budget-Kopplung als Fixkosten-Abzug.
     */
    @Test
    fun test5_installmentsTracker_autoReductionAndBudgetDeduction() {
        val startDate = LocalDate.of(2026, 8, 1)
        val today = LocalDate.of(2026, 11, 16) // 16. Nov -> 15. Aug, 15. Sep, 15. Okt, 15. Nov verstrichen = 4 Monate

        val installment = de.smartfinance.app.data.local.InstallmentEntity(
            id = 1L,
            title = "Smartphone Finanzierung",
            totalAmount = 600.0,
            monthlyRate = 50.0,
            startEpochDay = startDate.toEpochDay(),
            dueDayOfMonth = 15,
            extraPaidAmount = 0.0,
            deductFromBudget = true
        )

        val monthsPassed = SmartFinanceEngine.calculateMonthsPassed(startDate, installment.dueDayOfMonth, today)
        assertEquals(4, monthsPassed)

        val state = SmartFinanceEngine.calculateInstallmentState(installment, today)
        assertEquals(200.0, state.paidSoFar, 0.001)
        assertEquals(400.0, state.remainingAmount, 0.001)
        assertEquals(8, state.remainingMonths)
        assertTrue(state.statusText.contains("Noch 8 Raten offen"))
        assertEquals(false, state.isFullyPaid)

        // Sonderzahlung testen
        val withExtra = installment.copy(extraPaidAmount = 100.0)
        val stateExtra = SmartFinanceEngine.calculateInstallmentState(withExtra, today)
        assertEquals(300.0, stateExtra.paidSoFar, 0.001)
        assertEquals(300.0, stateExtra.remainingAmount, 0.001)
        assertEquals(6, stateExtra.remainingMonths)

        // Komplett abbezahlt testen
        val fullyPaid = installment.copy(extraPaidAmount = 400.0)
        val stateFullyPaid = SmartFinanceEngine.calculateInstallmentState(fullyPaid, today)
        assertEquals(600.0, stateFullyPaid.paidSoFar, 0.001)
        assertEquals(0.0, stateFullyPaid.remainingAmount, 0.001)
        assertEquals(0, stateFullyPaid.remainingMonths)
        assertEquals(true, stateFullyPaid.isFullyPaid)
        assertEquals("✅ Komplett abbezahlt", stateFullyPaid.statusText)

        // Budget-Kopplung testen: 2.500 € Gehalt minus 50 € aktive Monatsrate = 2.450 € frei
        val incomeCat = CategoryTabEntity(
            id = 1L,
            name = "Gehalt",
            iconKey = "income",
            colorHex = 0xFF10B981,
            categoryType = CategoryType.INCOME,
            defaultAmount = 2500.0,
            billingInterval = BillingInterval.MONTHLY
        )
        val snapshotWithInstallment = SmartFinanceEngine.analyzeMonth(
            selectedYearMonth = testYearMonth,
            today = today,
            billingStartDay = 1,
            avgWindowMonths = 3,
            categories = listOf(incomeCat),
            allTransactions = emptyList(),
            savingsGoals = emptyList(),
            installments = listOf(installment)
        )
        assertEquals(2450.0, snapshotWithInstallment.remainingFreeBudgetMonth, 0.001)
        assertEquals(50.0, snapshotWithInstallment.activeInstallmentsRateTotal, 0.001)
        assertEquals(400.0, snapshotWithInstallment.openInstallmentsDebtTotal, 0.001)
    }

    /**
     * Test 6 (Ordner-System & 100 % Clean-Look ohne Emojis):
     * Prüft, dass im Hamburger-Menü und den Titeln keinerlei Emojis vorkommen
     * und dass Raten-Posten nach Ordnern gruppiert und Zwischensummen exakt berechnet werden.
     */
    @Test
    fun test6_installmentFoldersAndCleanStyle() {
        // 1. Clean-Look Prüfung: Keine Emojis in Drawer-Titeln
        assertEquals("Ratenzahlungen & Offene Posten", de.smartfinance.app.ui.DrawerDestination.INSTALLMENTS.title)
        for (dest in de.smartfinance.app.ui.DrawerDestination.entries) {
            assertTrue("Menü-Titel '${dest.title}' darf kein 💳-Emoji enthalten!", !dest.title.contains("💳"))
        }

        // 2. Ordner-Gruppierung und Zwischensummen
        val startDate = LocalDate.of(2026, 8, 1)
        val today = LocalDate.of(2026, 11, 16) // 4 Monate verstrichen

        val itemHaus1 = de.smartfinance.app.data.local.InstallmentEntity(
            id = 1L,
            title = "Heizkosten-Nachzahlung",
            totalAmount = 600.0,
            monthlyRate = 50.0,
            startEpochDay = startDate.toEpochDay(),
            dueDayOfMonth = 15,
            folderName = "Haus & Nebenkosten"
        )
        val itemHaus2 = de.smartfinance.app.data.local.InstallmentEntity(
            id = 2L,
            title = "Grundsteuer",
            totalAmount = 250.0,
            monthlyRate = 25.0,
            startEpochDay = startDate.toEpochDay(),
            dueDayOfMonth = 15,
            extraPaidAmount = 150.0, // 4 * 25 + 150 = 250 -> komplett abbezahlt
            folderName = "Haus & Nebenkosten"
        )
        val itemTechnik = de.smartfinance.app.data.local.InstallmentEntity(
            id = 3L,
            title = "Laptop",
            totalAmount = 1200.0,
            monthlyRate = 100.0,
            startEpochDay = startDate.toEpochDay(),
            dueDayOfMonth = 15,
            folderName = "Technik"
        )

        val items = listOf(itemHaus1, itemHaus2, itemTechnik)
        val states = items.map { SmartFinanceEngine.calculateInstallmentState(it, today) }

        // Haus & Nebenkosten Ordner-Prüfung
        val hausStates = states.filter { it.installment.folderName == "Haus & Nebenkosten" }
        assertEquals(2, hausStates.size)

        // itemHaus1: 600 - (4*50) = 400 € offen, 50 €/Monat aktiv
        // itemHaus2: 250 - (4*25 + 150) = 0 € offen, 0 €/Monat aktiv (da abbezahlt)
        val hausOpenDebt = hausStates.sumOf { it.remainingAmount }
        val hausMonthlyRate = hausStates.filter { !it.isFullyPaid && it.installment.deductFromBudget }.sumOf { it.installment.monthlyRate }

        assertEquals(400.0, hausOpenDebt, 0.001)
        assertEquals(50.0, hausMonthlyRate, 0.001)

        // Technik Ordner-Prüfung
        val technikStates = states.filter { it.installment.folderName == "Technik" }
        assertEquals(1, technikStates.size)
        // itemTechnik: 1200 - (4*100) = 800 € offen, 100 €/Monat aktiv
        val technikOpenDebt = technikStates.sumOf { it.remainingAmount }
        val technikMonthlyRate = technikStates.filter { !it.isFullyPaid && it.installment.deductFromBudget }.sumOf { it.installment.monthlyRate }

        assertEquals(800.0, technikOpenDebt, 0.001)
        assertEquals(100.0, technikMonthlyRate, 0.001)

        // Gesamtsumme
        val totalOpen = states.sumOf { it.remainingAmount }
        val totalActiveRate = states.filter { !it.isFullyPaid && it.installment.deductFromBudget }.sumOf { it.installment.monthlyRate }
        assertEquals(1200.0, totalOpen, 0.001)
        assertEquals(150.0, totalActiveRate, 0.001)
    }

    /**
     * Test 7 (Rückwirkende Automatik-Berechnung & Tag-31-Schutz):
     * Startdatum in der Vergangenheit: 31.05.2026, Gesamtbetrag 2.474,88 €, Rate 200,00 €.
     * Prüft, dass bis zum heutigen Testdatum (16.11.2026) exakt 6 Fälligkeitstage vergangen sind
     * (31.05., 30.06., 31.07., 31.08., 30.09., 31.10.) und in kürzeren Monaten (Juni, September)
     * automatisch der Monatsletzte als Stichtag dient.
     * Erwartetes Ergebnis: 6 × 200,00 € = 1.200,00 € getilgt, noch 1.274,88 € offen (7 Raten).
     */
    @Test
    fun test7_retroactiveInstallmentCalculationAndTag31Protection() {
        val startDate = LocalDate.of(2026, 5, 31)
        val today = LocalDate.of(2026, 11, 16)
        val installment = de.smartfinance.app.data.local.InstallmentEntity(
            id = 10L,
            title = "Smartphone Finanzierung",
            totalAmount = 2474.88,
            monthlyRate = 200.0,
            startEpochDay = startDate.toEpochDay(),
            dueDayOfMonth = 31,
            folderName = "Technik"
        )

        val monthsPassed = SmartFinanceEngine.calculateMonthsPassed(startDate, installment.dueDayOfMonth, today)
        assertEquals(6, monthsPassed)

        val state = SmartFinanceEngine.calculateInstallmentState(installment, today)
        assertEquals(6, state.monthsPassed)
        assertEquals(1200.0, state.paidSoFar, 0.001)
        assertEquals(1274.88, state.remainingAmount, 0.001)
        assertEquals(7, state.remainingMonths)
        assertTrue(state.statusText.contains("Noch 7 Raten offen"))
    }

    /**
     * Test 8 (Duplikat-Schutz beim Bearbeiten & Subtraktions-Mathematik):
     * 1. Subtraktions-Mathematik: Urspr. Gesamt (2.474,88 €) minus bezahlt (1.200,00 €) = Restschuld (1.274,88 €)
     *    stellt sicher, dass Zahlungen abgezogen statt addiert werden.
     * 2. Duplikat-Schutz: Erkennt bereits vorhandene Posten mit demselben Namen im selben Ordner
     *    und aktualisiert den bestehenden Datensatz unter Beibehaltung der ID.
     */
    @Test
    fun test8_duplicateInstallmentPreventionAndClarifiedSubtraction() {
        val originalDebt = 2474.88
        val paidSoFar = 1200.0
        val remaining = (originalDebt - paidSoFar).coerceAtLeast(0.0)
        assertEquals(1274.88, remaining, 0.001)

        // Duplikat-Erkennung:
        val existingList = listOf(
            de.smartfinance.app.data.local.InstallmentEntity(
                id = 42L,
                title = "Kupsch",
                totalAmount = 2474.88,
                monthlyRate = 200.0,
                startEpochDay = LocalDate.of(2026, 5, 31).toEpochDay(),
                dueDayOfMonth = 31,
                folderName = "Sonstiges"
            )
        )

        val incomingEditWithoutId = de.smartfinance.app.data.local.InstallmentEntity(
            id = 0L,
            title = "kupsch ",
            totalAmount = 2474.88,
            monthlyRate = 200.0,
            startEpochDay = LocalDate.of(2026, 5, 31).toEpochDay(),
            dueDayOfMonth = 31,
            folderName = "sonstiges"
        )

        val foundDuplicate = existingList.find {
            it.folderName.trim().equals(incomingEditWithoutId.folderName.trim(), ignoreCase = true) &&
            it.title.trim().equals(incomingEditWithoutId.title.trim(), ignoreCase = true)
        }

        assertNotNull(foundDuplicate)
        assertEquals(42L, foundDuplicate?.id)
        val resolved = incomingEditWithoutId.copy(id = foundDuplicate!!.id)
        assertEquals(42L, resolved.id)
    }

    /** Test A (Crash-Schutz): 975,10 € mit Rate 0,0 bzw. 0,01 darf nie > 120 Monate erzeugen. */
    @Test
    fun testA_crashProtection_zeroRateNeverExceeds120Months() {
        val today = LocalDate.of(2026, 11, 16)
        for (rate in listOf(0.0, 0.01)) {
            val inst = de.smartfinance.app.data.local.InstallmentEntity(
                title = "Fehlerposten", totalAmount = 975.10, monthlyRate = rate,
                startEpochDay = LocalDate.of(2026, 1, 1).toEpochDay(), dueDayOfMonth = 1
            )
            val total = SmartFinanceEngine.totalInstallmentCount(inst)
            assertTrue(total in 0..120)
            val st = SmartFinanceEngine.calculateInstallmentState(inst, today)
            assertTrue(st.remainingMonths in 0..120)
            assertTrue(st.monthsPassed in 0..120)
        }
        val open = de.smartfinance.app.data.local.InstallmentEntity(
            title = "Offen", totalAmount = 975.10, monthlyRate = 0.0,
            startEpochDay = today.toEpochDay()
        )
        assertEquals(0, SmartFinanceEngine.totalInstallmentCount(open))
        assertEquals(0, SmartFinanceEngine.calculateInstallmentState(open, today).remainingMonths)
    }

    /** Test B (Zukunfts-Start): Startdatum in 3 Monaten -> 0 Raten, 0 € Belastung im aktuellen Monat. */
    @Test
    fun testB_futureStart_noDeductionToday() {
        val today = LocalDate.of(2026, 11, 16)
        val start = today.plusMonths(3)
        val inst = de.smartfinance.app.data.local.InstallmentEntity(
            id = 7L, title = "Zukunft", totalAmount = 600.0, monthlyRate = 50.0,
            startEpochDay = start.toEpochDay(), dueDayOfMonth = start.dayOfMonth,
            extraPaidAmount = 0.0, deductFromBudget = true
        )
        val st = SmartFinanceEngine.calculateInstallmentState(inst, today)
        assertEquals(0, st.monthsPassed)
        assertEquals(0.0, st.paidSoFar, 0.001)
        val incomeCat = CategoryTabEntity(
            id = 1L, name = "Gehalt", iconKey = "income", colorHex = 0xFF10B981,
            categoryType = CategoryType.INCOME, defaultAmount = 2500.0,
            billingInterval = BillingInterval.MONTHLY
        )
        val snap = SmartFinanceEngine.analyzeMonth(
            selectedYearMonth = YearMonth.from(today), today = today, billingStartDay = 1,
            avgWindowMonths = 3, categories = listOf(incomeCat), allTransactions = emptyList(),
            savingsGoals = emptyList(), installments = listOf(inst)
        )
        assertEquals(0.0, snap.activeInstallmentsRateTotal, 0.001)
        assertEquals(2500.0, snap.remainingFreeBudgetMonth, 0.001)
    }

    /** Direkte Rechnung: nur echte Buchungen zählen. Vertrag ohne Buchung zieht nichts ab, mit Buchung genau 1x. */
    @Test
    fun testC_contractNeverDeductedTwice() {
        val today = LocalDate.of(2026, 11, 16)
        val income = CategoryTabEntity(
            id = 1L, name = "Gehalt", iconKey = "income", colorHex = 0xFF10B981,
            categoryType = CategoryType.INCOME, defaultAmount = 2000.0,
            billingInterval = BillingInterval.MONTHLY
        )
        val kfz = CategoryTabEntity(
            id = 2L, name = "Kfz-Versicherung", iconKey = "car", colorHex = 0xFFEF4444,
            categoryType = CategoryType.FIXED_EXPENSE, defaultAmount = 45.33,
            dueDayOfMonth = 20, billingInterval = BillingInterval.MONTHLY
        )
        val cats = listOf(income, kfz)
        fun analyze(txs: List<TransactionEntity>, billingDay: Int = 1) = SmartFinanceEngine.analyzeMonth(
            selectedYearMonth = YearMonth.from(today), today = today, billingStartDay = billingDay,
            avgWindowMonths = 3, categories = cats, allTransactions = txs,
            savingsGoals = emptyList(), installments = emptyList()
        )
        val epoch = LocalDate.of(2026, 11, 15).toEpochDay()
        val salary = TransactionEntity(
            id = 1L, title = "Gehalt", amount = 2000.0, transactionType = TransactionType.INCOME,
            categoryId = 1L, categoryName = "Gehalt", dateEpochDay = epoch
        )
        // Keine Geister-Fixkosten: Vertrag ohne Buchung zieht nichts ab
        assertEquals(2000.0, analyze(listOf(salary)).remainingFreeBudgetMonth, 0.001)
        val kfzTx = TransactionEntity(
            id = 2L, title = "Kfz", amount = -45.33, categoryId = 2L,
            categoryName = "Kfz-Versicherung", dateEpochDay = epoch
        )
        val snap = analyze(listOf(salary, kfzTx))
        assertEquals(2000.0 - 45.33, snap.remainingFreeBudgetMonth, 0.001)
        assertEquals(45.33, snap.additionalExpensesTotal, 0.001)
        assertEquals(snap.remainingFreeBudgetMonth, analyze(listOf(salary, kfzTx), 15).remainingFreeBudgetMonth, 0.001)
    }

    /** Beispiel: 2.154,67 € Einnahmen, Ausgaben 31,01 + 45,33 + 100 + 37,98 = 214,32 € -> 1.940,35 € verfügbar. */
    @Test
    fun testD_directMath_available_equals_income_minus_expenses() {
        val today = LocalDate.of(2026, 11, 16)
        val income = CategoryTabEntity(
            id = 1L, name = "Gehalt", iconKey = "income", colorHex = 0xFF10B981,
            categoryType = CategoryType.INCOME, defaultAmount = 2154.67,
            billingInterval = BillingInterval.MONTHLY
        )
        val exp = CategoryTabEntity(
            id = 2L, name = "Sonstiges", iconKey = "cart", colorHex = 0xFFEF4444,
            categoryType = CategoryType.VARIABLE_EXPENSE
        )
        val epoch = LocalDate.of(2026, 11, 15).toEpochDay()
        val txs = listOf(
            TransactionEntity(id = 1L, title = "Gehalt", amount = 2154.67, transactionType = TransactionType.INCOME,
                categoryId = 1L, categoryName = "Gehalt", dateEpochDay = epoch)
        ) + listOf(31.01, 45.33, 100.0, 37.98).mapIndexed { i, a ->
            TransactionEntity(id = 10L + i, title = "Ausgabe $i", amount = -a, categoryId = 2L,
                categoryName = "Sonstiges", dateEpochDay = epoch)
        }
        val snap = SmartFinanceEngine.analyzeMonth(
            selectedYearMonth = YearMonth.from(today), today = today, billingStartDay = 1,
            avgWindowMonths = 3, categories = listOf(income, exp), allTransactions = txs,
            savingsGoals = emptyList(), installments = emptyList()
        )
        assertEquals(214.32, snap.additionalExpensesTotal, 0.001)
        assertEquals(1940.35, snap.remainingFreeBudgetMonth, 0.001)
    }

    /**
     * Test E (Sortier-Check & Pinned Incomes):
     * Einnahmen (isIncome == true) MÜSSEN immer an Position 1 (oben) stehen,
     * danach sortieren sich die Ausgaben nach dem gewählten SortType (Datum, Summe, Name).
     */
    @Test
    fun testE_transactionSorting_incomesAlwaysPinnedAtTop() {
        val expenseYesterday = TransactionEntity(
            id = 1L, title = "Bäcker", amount = 5.0, transactionType = TransactionType.EXPENSE,
            categoryId = 10L, categoryName = "Lebensmittel", dateEpochDay = 20000L
        )
        val expenseTodayExpensive = TransactionEntity(
            id = 2L, title = "Tanken", amount = 80.0, transactionType = TransactionType.EXPENSE,
            categoryId = 11L, categoryName = "Auto", dateEpochDay = 20001L
        )
        val expenseOldCheapest = TransactionEntity(
            id = 3L, title = "Abo", amount = 2.0, transactionType = TransactionType.EXPENSE,
            categoryId = 12L, categoryName = "Verträge", dateEpochDay = 19999L
        )
        val salary = TransactionEntity(
            id = 4L, title = "Gehalt", amount = 2800.0, transactionType = TransactionType.INCOME,
            categoryId = 1L, categoryName = "Gehalt", dateEpochDay = 19998L
        )

        val txs = listOf(expenseYesterday, expenseTodayExpensive, expenseOldCheapest, salary)

        // 1. Sort by DATE: Gehalt (Income) pinned first, then Today (20001), Yesterday (20000), Old (19999)
        val sortedByDate = SmartFinanceViewModel.sortTransactions(txs, SortType.DATE)
        assertEquals("Gehalt", sortedByDate[0].title)
        assertEquals("Tanken", sortedByDate[1].title)
        assertEquals("Bäcker", sortedByDate[2].title)
        assertEquals("Abo", sortedByDate[3].title)

        // 2. Sort by AMOUNT: Gehalt (Income) pinned first, then 80€ (Tanken), 5€ (Bäcker), 2€ (Abo)
        val sortedByAmount = SmartFinanceViewModel.sortTransactions(txs, SortType.AMOUNT)
        assertEquals("Gehalt", sortedByAmount[0].title)
        assertEquals("Tanken", sortedByAmount[1].title)
        assertEquals("Bäcker", sortedByAmount[2].title)
        assertEquals("Abo", sortedByAmount[3].title)

        // 3. Sort by NAME: Gehalt (Income) pinned first, then Abo (A), Bäcker (B), Tanken (T)
        val sortedByName = SmartFinanceViewModel.sortTransactions(txs, SortType.NAME)
        assertEquals("Gehalt", sortedByName[0].title)
        assertEquals("Abo", sortedByName[1].title)
        assertEquals("Bäcker", sortedByName[2].title)
        assertEquals("Tanken", sortedByName[3].title)
    }

    /**
     * Test F (Deutscher Offline-Kassenbon-OCR-Parser):
     * Prüft die Endsummen-Erkennung (`ZU ZAHLEN`, `SUMME`, `EC-KARTE`), das Ignorieren von
     * `MWST`, `ZWISCHENSUMME`, `RÜCKGELD`, `GEGEBEN`, `PFAND` & `RABATT`, die Händler-Bereinigung,
     * die Datums-Extraktion (`dd.MM.yyyy` & `dd.MM.yy`) sowie die Kategorie-Zuordnung.
     */
    @Test
    fun testF_germanReceiptOcrParser_ignoresMwstAndChangeAndMatchesCategories() {
        val categories = listOf(
            CategoryTabEntity(id = 1L, name = "Gehalt", iconKey = "income", colorHex = 0L, categoryType = CategoryType.INCOME),
            CategoryTabEntity(id = 2L, name = "Lebensmittel", iconKey = "cart", colorHex = 0L, categoryType = CategoryType.VARIABLE_EXPENSE),
            CategoryTabEntity(id = 3L, name = "Auto & Tanken", iconKey = "fuel", colorHex = 0L, categoryType = CategoryType.VARIABLE_EXPENSE),
            CategoryTabEntity(id = 4L, name = "Drogerie & Haushalt", iconKey = "cart", colorHex = 0L, categoryType = CategoryType.VARIABLE_EXPENSE)
        )

        // Beispiel 1: REWE Supermarkt-Bon mit Kopfzeilen-Müll, Zwischensumme, Pfand, Rabatt, Gegeben (50,00 €), Rückgeld (15,15 €) und MwSt
        val reweReceipt = """
            Filiale 4215 - Kasse 03
            Tel.: 0221 / 12345678
            50667 Köln, Domstraße 12
            UID: DE123456789
            REWE Markt GmbH
            Datum: 14.11.2026  Uhrzeit: 18:42
            Bio Vollmilch            1,49 A
            Kaffeebohnen 1kg        14,99 A
            Mineralwasser 6x1,5L     4,50 B
            PFAND                    1,50 B
            LEERGUT RÜCKGABE        -3,25 B
            ZWISCHENSUMME           36,85
            REWE Bonus Rabatt       -2,00
            ZU ZAHLEN EUR           34,85
            GEGEBEN BAR             50,00
            RÜCKGELD                15,15
            MWST 7% Netto 18,00     1,26
            MWST 19% Netto 13,07    2,48
        """.trimIndent()

        val reweResult = ReceiptOcrParser.parseRawReceiptText(reweReceipt, categories, testToday)
        assertEquals(34.85, reweResult.detectedAmount, 0.001)
        assertEquals("REWE", reweResult.detectedMerchantTitle)
        assertEquals(LocalDate.of(2026, 11, 14), reweResult.detectedDate)
        assertEquals(2L, reweResult.suggestedCategoryId)
        assertEquals("Lebensmittel", reweResult.suggestedCategoryName)

        // Beispiel 2: Aral Tankstellen-Bon mit 2-stelligem Jahr (dd.MM.yy), OCR-Punktbetrag (68.40) und EC-KARTE
        val aralReceipt = """
            Bon-Nr. 009841 / Kasse 1
            Aral Station Berlin
            10115 Berlin
            Beleg vom 09.11.26 07:15
            Super E10 38,21 L x 1,790
            SUMME                   68.40
            EC-KARTE EUR            68,40
            inkl. 19,00% USt        10,92
            Netto                   57,48
        """.trimIndent()

        val aralResult = ReceiptOcrParser.parseRawReceiptText(aralReceipt, categories, testToday)
        assertEquals(68.40, aralResult.detectedAmount, 0.001)
        assertEquals("Aral Tankstelle", aralResult.detectedMerchantTitle)
        assertEquals(LocalDate.of(2026, 11, 9), aralResult.detectedDate)
        assertEquals(3L, aralResult.suggestedCategoryId)
        assertEquals("Auto & Tanken", aralResult.suggestedCategoryName)

        // Beispiel 3: dm-drogerie markt mit Tausenderpunkt oder mehrzeiligem SUMME-Block und Ersparnis
        val dmReceipt = """
            Kundenbeleg
            dm-drogerie markt GmbH + Co. KG
            76185 Karlsruhe
            17.11.2026
            Waschmittel             6,95
            Zahnpasta               2,45
            Sonnencreme            11,50
            Ihre Ersparnis heute   45,00
            SUMME EUR
            20,90
            Kartenzahlung          20,90
            MwSt 19%                3,34
        """.trimIndent()

        val dmResult = ReceiptOcrParser.parseRawReceiptText(dmReceipt, categories, testToday)
        assertEquals(20.90, dmResult.detectedAmount, 0.001)
        assertEquals("dm-drogerie markt", dmResult.detectedMerchantTitle)
        assertEquals(LocalDate.of(2026, 11, 17), dmResult.detectedDate)
        assertEquals(4L, dmResult.suggestedCategoryId)
        assertEquals("Drogerie & Haushalt", dmResult.suggestedCategoryName)
    }

    /**
     * Test G (Deutscher PDF-Rechnungs-OCR-Parser & Mehrseitige PDF-Seitenauswahl):
     * Prüft die Erkennung typischer deutscher PDF-Rechnungsbegriffe (`RECHNUNGSBETRAG`,
     * `FÄLLIGER BETRAG`, `ZU ZAHLENDER BETRAG`, `BRUTTOBETRAG`, `ABBUCHUNGSBETRAG`)
     * unter Ignorierung von `Zwischensumme`, `Nettobetrag`, `Rabatt` und `MwSt`/`USt`
     * sowie die Seitenauswahl für mehrseitige PDF-Rechnungen.
     */
    @Test
    fun testG_germanPdfInvoiceOcrParser_extractsRechnungsbetragAndIgnoresNettoAndMwst() {
        val categories = listOf(
            CategoryTabEntity(id = 1L, name = "Gehalt", iconKey = "income", colorHex = 0L, categoryType = CategoryType.INCOME),
            CategoryTabEntity(id = 2L, name = "Lebensmittel", iconKey = "cart", colorHex = 0L, categoryType = CategoryType.VARIABLE_EXPENSE),
            CategoryTabEntity(id = 3L, name = "Wohnen & Energie", iconKey = "home", colorHex = 0L, categoryType = CategoryType.FIXED_EXPENSE),
            CategoryTabEntity(id = 4L, name = "Shopping & Technik", iconKey = "cart", colorHex = 0L, categoryType = CategoryType.VARIABLE_EXPENSE)
        )

        // Beispiel 1: Mehrseitige deutsche PDF-Rechnung (Seite 1 mit Briefkopf + letzte Seite mit Netto, MwSt und Rechnungsbetrag)
        val pdfInvoiceText = """
            Seite 1
            Rechnung
            Rechnungs-Nr.: INV-2026-88412
            Kundennummer: 994120
            Rechnungsdatum: 12.11.2026
            HORNBACH Baumarkt AG
            76879 Bornheim
            Pos. 1  Akkuschrauber Set         120,00
            Pos. 2  Schrauben & Dübel          30,00
            Zwischensumme Netto               150,00
            Treue-Rabatt 10%                  -15,00
            Nettobetrag                       135,00
            zzgl. 19,00 % MwSt.                25,65
            Rechnungsbetrag                   160,65
            Bitte überweisen Sie den Betrag innerhalb von 14 Tagen.
        """.trimIndent()

        val invoiceResult = ReceiptOcrParser.parseRawReceiptText(pdfInvoiceText, categories, testToday)
        assertEquals(160.65, invoiceResult.detectedAmount, 0.001)
        assertEquals("HORNBACH", invoiceResult.detectedMerchantTitle)
        assertEquals(LocalDate.of(2026, 11, 12), invoiceResult.detectedDate)
        assertEquals(3L, invoiceResult.suggestedCategoryId)
        assertEquals("Wohnen & Energie", invoiceResult.suggestedCategoryName)

        // Beispiel 2: PDF-Rechnung mit "Zu zahlender Betrag (inkl. 19% MwSt.)" und Tausendertrennzeichen (1.249,50)
        val multiPageTechInvoice = """
            Amazon EU S.a.r.l.
            Rechnungsnummer: DE-2026-5519
            Ausstellungsdatum: 15.11.2026
            Notebook Pro 14 Zoll             1.050,00
            Nettobetrag                      1.050,00
            Umsatzsteuer 19%                   199,50
            Zu zahlender Betrag (inkl. MwSt) 1.249,50
        """.trimIndent()

        val techResult = ReceiptOcrParser.parseRawReceiptText(multiPageTechInvoice, categories, testToday)
        assertEquals(1249.50, techResult.detectedAmount, 0.001)
        assertEquals("Amazon", techResult.detectedMerchantTitle)
        assertEquals(LocalDate.of(2026, 11, 15), techResult.detectedDate)
        assertEquals(4L, techResult.suggestedCategoryId)
        assertEquals("Shopping & Technik", techResult.suggestedCategoryName)

        // Prüfe repräsentative Seitenauswahl für mehrseitige PDFs (Seite 1 + letzte Seite, max. 3 Seiten)
        assertEquals(listOf(0), de.smartfinance.app.domain.PdfBitmapConverter.selectRepresentativePageIndices(1))
        assertEquals(listOf(0, 1), de.smartfinance.app.domain.PdfBitmapConverter.selectRepresentativePageIndices(2))
        assertEquals(listOf(0, 1, 4), de.smartfinance.app.domain.PdfBitmapConverter.selectRepresentativePageIndices(5))
    }

    /**
     * Test H (Notizen & Änderungen – Zeitraum Von-Bis & kombinierte Live-Suche):
     * Prüft die Formatierung mit offenem Ende ("01.01.2026 – -") und gesetztem Enddatum
     * ("01.01.2026 – 31.10.2026") sowie die kombinierte Filterung nach Kategorie + Suchbegriff
     * über Titel, Inhalt, Kategorie und formatierte Datumsangaben.
     */
    @Test
    fun testH_financeNotes_dateRangeFormattingAndLiveSearchFilter() {
        val startJan = LocalDate.of(2026, 1, 1).toEpochDay()
        val endOct = LocalDate.of(2026, 10, 31).toEpochDay()
        val startNov = LocalDate.of(2026, 11, 1).toEpochDay()

        assertEquals(
            "01.01.2026 – -",
            de.smartfinance.app.ui.screens.formatNoteDateRange(startJan, null)
        )
        assertEquals(
            "01.01.2026 – 31.10.2026",
            de.smartfinance.app.ui.screens.formatNoteDateRange(startJan, endOct)
        )

        val note1 = de.smartfinance.app.data.local.FinanceNoteEntity(
            id = 1L,
            title = "Mieterhöhung Wohnung",
            content = "Staffelmiete angepasst laut Schreiben",
            categoryName = "Fixkosten",
            effectiveDateEpochDay = startJan,
            validUntilEpochDay = endOct,
            oldAmount = 550.0,
            newAmount = 600.0,
            createdAtEpochDay = startJan
        )
        val note2 = de.smartfinance.app.data.local.FinanceNoteEntity(
            id = 2L,
            title = "Stromabschlag gesenkt",
            content = "Neuer Ökostrom-Tarif ohne Bindung",
            categoryName = "Energie",
            effectiveDateEpochDay = startNov,
            validUntilEpochDay = null,
            oldAmount = 95.0,
            newAmount = 78.0,
            createdAtEpochDay = startNov
        )
        val allNotes = listOf(note1, note2)

        // Suche nach Enddatum ("31.10.2026") findet nur note1
        val byEndDate = de.smartfinance.app.ui.screens.filterFinanceNotes(allNotes, "Alle", "31.10.2026")
        assertEquals(1, byEndDate.size)
        assertEquals(1L, byEndDate.first().id)

        // Kombinierte Filterung: Kategorie "Energie" + Inhalt "Ökostrom" findet nur note2
        val byCatAndContent = de.smartfinance.app.ui.screens.filterFinanceNotes(allNotes, "Energie", "ökostrom")
        assertEquals(1, byCatAndContent.size)
        assertEquals(2L, byCatAndContent.first().id)

        // Nicht passende Kombination liefert leere Liste
        val noMatch = de.smartfinance.app.ui.screens.filterFinanceNotes(allNotes, "Fixkosten", "Ökostrom")
        assertTrue(noMatch.isEmpty())
    }

    /**
     * Test App-Sperre: Standard-Werte (Clean Slate: deaktiviert, 30 Sek. Timeout)
     * sowie exakte Timeout-Auswertung nach Hintergrund-Wechsel (0s, 30s, 60s).
     */
    @Test
    fun testAppLock_defaultsAndBackgroundTimeoutCalculation() {
        val defaults = de.smartfinance.app.core.UserSettingsState()
        assertEquals(false, defaults.isAppLockEnabled)
        assertEquals(30, defaults.appLockTimeoutSeconds)

        // Ohne vorherigen Hintergrund-Zeitstempel niemals neu sperren
        assertEquals(
            false,
            de.smartfinance.app.ui.components.shouldRelockAfterBackground(null, 100_000L, 0)
        )

        // Sofort (0 Sek.): sperrt direkt bei Rückkehr
        assertEquals(
            true,
            de.smartfinance.app.ui.components.shouldRelockAfterBackground(10_000L, 10_000L, 0)
        )
        assertEquals(
            true,
            de.smartfinance.app.ui.components.shouldRelockAfterBackground(10_000L, 10_500L, 0)
        )

        // 30 Sek. Standard: unter 30s (z. B. Kamera/PDF-Picker) bleibt entsperrt, ab 30s wird gesperrt
        assertEquals(
            false,
            de.smartfinance.app.ui.components.shouldRelockAfterBackground(10_000L, 39_999L, 30)
        )
        assertEquals(
            true,
            de.smartfinance.app.ui.components.shouldRelockAfterBackground(10_000L, 40_000L, 30)
        )

        // 1 Min. (60 Sek.): unter 60s entsperrt, ab 60s gesperrt
        assertEquals(
            false,
            de.smartfinance.app.ui.components.shouldRelockAfterBackground(10_000L, 69_999L, 60)
        )
        assertEquals(
            true,
            de.smartfinance.app.ui.components.shouldRelockAfterBackground(10_000L, 70_000L, 60)
        )
    }

    /**
     * Test 30-Tage-Backup-Erinnerung (Clean-Slate-sicher):
     * - Fresh-Install (keine Daten oder Tag 1) = aus
     * - Nach 30 Tagen ohne Backup = an
     * - Nach Snooze (7 Tage) = aus
     * - Nach Backup = aus (erst 30 Tage später wieder an)
     * - Deaktiviert in Einstellungen = aus
     */
    @Test
    fun testBackupReminder_30DayCleanSlateAndSnoozeLogic() {
        val day0 = LocalDate.of(2026, 10, 1).toEpochDay()
        val day29 = day0 + 29L
        val day30 = day0 + 30L
        val day36 = day30 + 6L
        val day37 = day30 + 7L

        // 1. Fresh-Install ohne Daten -> AUS
        assertEquals(
            false,
            SmartFinanceViewModel.shouldShowBackupReminder(
                isReminderEnabled = true,
                hasAnyData = false,
                todayEpochDay = day30,
                lastBackupEpochDay = 0L,
                firstDataSeenEpochDay = day0,
                snoozeUntilEpochDay = 0L
            )
        )

        // 2. Fresh-Install mit Daten am Tag 1 (oder Tag 29) -> AUS
        assertEquals(
            false,
            SmartFinanceViewModel.shouldShowBackupReminder(
                isReminderEnabled = true,
                hasAnyData = true,
                todayEpochDay = day29,
                lastBackupEpochDay = 0L,
                firstDataSeenEpochDay = day0,
                snoozeUntilEpochDay = 0L
            )
        )

        // 3. Nach genau 30 Tagen ohne Backup -> AN
        assertEquals(
            true,
            SmartFinanceViewModel.shouldShowBackupReminder(
                isReminderEnabled = true,
                hasAnyData = true,
                todayEpochDay = day30,
                lastBackupEpochDay = 0L,
                firstDataSeenEpochDay = day0,
                snoozeUntilEpochDay = 0L
            )
        )

        // 4. Nach Snooze (+7 Tage) -> während Snooze AUS, ab Ablauf wieder AN
        assertEquals(
            false,
            SmartFinanceViewModel.shouldShowBackupReminder(
                isReminderEnabled = true,
                hasAnyData = true,
                todayEpochDay = day36,
                lastBackupEpochDay = 0L,
                firstDataSeenEpochDay = day0,
                snoozeUntilEpochDay = day37
            )
        )
        assertEquals(
            true,
            SmartFinanceViewModel.shouldShowBackupReminder(
                isReminderEnabled = true,
                hasAnyData = true,
                todayEpochDay = day37,
                lastBackupEpochDay = 0L,
                firstDataSeenEpochDay = day0,
                snoozeUntilEpochDay = day37
            )
        )

        // 5. Nach erfolgreichem Backup -> sofort AUS, nach 30 Tagen wieder AN
        assertEquals(
            false,
            SmartFinanceViewModel.shouldShowBackupReminder(
                isReminderEnabled = true,
                hasAnyData = true,
                todayEpochDay = day30,
                lastBackupEpochDay = day30,
                firstDataSeenEpochDay = day0,
                snoozeUntilEpochDay = 0L
            )
        )
        assertEquals(
            true,
            SmartFinanceViewModel.shouldShowBackupReminder(
                isReminderEnabled = true,
                hasAnyData = true,
                todayEpochDay = day30 + 30L,
                lastBackupEpochDay = day30,
                firstDataSeenEpochDay = day0,
                snoozeUntilEpochDay = 0L
            )
        )

        // 6. In Einstellungen deaktiviert -> immer AUS
        assertEquals(
            false,
            SmartFinanceViewModel.shouldShowBackupReminder(
                isReminderEnabled = false,
                hasAnyData = true,
                todayEpochDay = day30 + 60L,
                lastBackupEpochDay = 0L,
                firstDataSeenEpochDay = day0,
                snoozeUntilEpochDay = 0L
            )
        )
    }

    /**
     * Test Globale Buchungssuche über alle Monate:
     * Prüft Case-Insensitive-Suche nach Titel, Kategorie, Notiz, Datum (TT.MM.JJJJ) und Betrag ("31,01" / "550")
     * sowie Typ-Filter (Alle / Ausgaben / Einnahmen) und exakte Netto-Summe.
     */
    @Test
    fun testGlobalSearch_filtersAcrossMonthsAndCalculatesNetSum() {
        val janDate = LocalDate.of(2026, 1, 15).toEpochDay()
        val novDate = LocalDate.of(2026, 11, 3).toEpochDay()
        val txs = listOf(
            TransactionEntity(
                id = 1L,
                title = "Monatsgehalt",
                amount = 2500.0,
                transactionType = TransactionType.INCOME,
                categoryId = 1L,
                categoryName = "Gehalt",
                dateEpochDay = novDate,
                note = "Arbeitgeber GmbH"
            ),
            TransactionEntity(
                id = 2L,
                title = "Warmmiete",
                amount = 550.0,
                transactionType = TransactionType.EXPENSE,
                categoryId = 2L,
                categoryName = "Wohnen",
                dateEpochDay = janDate,
                note = "Dauerauftrag"
            ),
            TransactionEntity(
                id = 3L,
                title = "REWE Einkauf",
                amount = 31.01,
                transactionType = TransactionType.EXPENSE,
                categoryId = 3L,
                categoryName = "Lebensmittel",
                dateEpochDay = novDate,
                note = "Wocheneinkauf"
            ),
            TransactionEntity(
                id = 4L,
                title = "Archivierter Posten",
                amount = 99.0,
                transactionType = TransactionType.EXPENSE,
                categoryId = 3L,
                categoryName = "Lebensmittel",
                dateEpochDay = novDate,
                isArchived = true
            )
        )

        // Alle aktiven (ohne archivierte): 3 Treffer, Netto = 2500 - 550 - 31.01 = 1918.99
        val allState = de.smartfinance.app.ui.components.filterGlobalSearchTransactions(
            txs, "", de.smartfinance.app.ui.components.GlobalSearchTypeFilter.ALL
        )
        assertEquals(3, allState.matchCount)
        assertEquals(1918.99, allState.netSum, 0.001)

        // Suche nach Betrag "31,01" findet REWE Einkauf
        val byGermanAmount = de.smartfinance.app.ui.components.filterGlobalSearchTransactions(
            txs, "31,01", de.smartfinance.app.ui.components.GlobalSearchTypeFilter.ALL
        )
        assertEquals(1, byGermanAmount.matchCount)
        assertEquals("REWE Einkauf", byGermanAmount.results.first().title)
        assertEquals(-31.01, byGermanAmount.netSum, 0.001)

        // Suche nach Datum "15.01.2026" findet Warmmiete aus anderem Monat
        val byDate = de.smartfinance.app.ui.components.filterGlobalSearchTransactions(
            txs, "15.01.2026", de.smartfinance.app.ui.components.GlobalSearchTypeFilter.EXPENSE
        )
        assertEquals(1, byDate.matchCount)
        assertEquals("Warmmiete", byDate.results.first().title)

        // Typ-Filter INCOME findet nur Gehalt
        val incomeOnly = de.smartfinance.app.ui.components.filterGlobalSearchTransactions(
            txs, "arbeitgeber", de.smartfinance.app.ui.components.GlobalSearchTypeFilter.INCOME
        )
        assertEquals(1, incomeOnly.matchCount)
        assertEquals(2500.0, incomeOnly.netSum, 0.001)
    }

    /**
     * Test Bugfix 1: Zentrale deutsche Zahlen-Parsing-Funktion (`parseGermanAmount`).
     */
    @Test
    fun testBugfix_parseGermanAmount_formatsAndEdgeCases() {
        assertEquals(136.91, SmartFinanceEngine.parseGermanAmount("136,91") ?: -1.0, 0.001)
        assertEquals(136.91, SmartFinanceEngine.parseGermanAmount("136.91") ?: -1.0, 0.001)
        assertEquals(1234.56, SmartFinanceEngine.parseGermanAmount("1.234,56") ?: -1.0, 0.001)
        assertEquals(1250.0, SmartFinanceEngine.parseGermanAmount("1.250") ?: -1.0, 0.001)
        assertEquals(550.0, SmartFinanceEngine.parseGermanAmount("550") ?: -1.0, 0.001)
        assertEquals(45.33, SmartFinanceEngine.parseGermanAmount("45.33 €") ?: -1.0, 0.001)
        assertEquals(1234.56, SmartFinanceEngine.parseGermanAmount(" 1.234,56 € ") ?: -1.0, 0.001)
        assertEquals(null, SmartFinanceEngine.parseGermanAmount(""))
        assertEquals(null, SmartFinanceEngine.parseGermanAmount("   "))
        assertEquals(null, SmartFinanceEngine.parseGermanAmount("abc"))
    }

    /**
     * Test Bugfix 2: Gelöschte Buchung bleibt nach erneuter Start-/Monats-Initialisierung gelöscht
     * (keine "Zombie-Buchungen" durch processDueRecurringBookings).
     */
    @Test
    fun testBugfix_deletedBookingNeverResurrectedAfterRestartInit() {
        val insertedTransactions = mutableListOf<TransactionEntity>()
        val storedCategories = mutableListOf(
            CategoryTabEntity(
                id = 10L,
                name = "Miete",
                iconKey = "home",
                colorHex = 0xFFEF4444,
                categoryType = CategoryType.FIXED_EXPENSE,
                defaultAmount = 650.0,
                dueDayOfMonth = 1,
                billingInterval = BillingInterval.MONTHLY
            )
        )
        val zombieTx = TransactionEntity(
            id = 99L,
            title = "Miete",
            amount = 650.0,
            transactionType = TransactionType.EXPENSE,
            categoryId = 10L,
            categoryName = "Miete",
            dateEpochDay = testToday.withDayOfMonth(1).toEpochDay(),
            dueDayOfMonth = 1,
            isFixedRecurring = true,
            autoGeneratedKey = "AUTO_2026_11_CAT_10"
        )
        insertedTransactions.add(zombieTx)

        val fakeDao = java.lang.reflect.Proxy.newProxyInstance(
            de.smartfinance.app.data.local.SmartFinanceDao::class.java.classLoader,
            arrayOf(de.smartfinance.app.data.local.SmartFinanceDao::class.java)
        ) { _, method, args ->
            when (method.name) {
                "getAllCategoryTabsOnce" -> storedCategories.toList()
                "updateCategoryTab" -> {
                    val updated = args[0] as CategoryTabEntity
                    val idx = storedCategories.indexOfFirst { it.id == updated.id }
                    if (idx >= 0) storedCategories[idx] = updated
                    Unit
                }
                "deleteTransactionById" -> {
                    val id = args[0] as Long
                    insertedTransactions.removeAll { it.id == id }
                    Unit
                }
                "deleteTransaction" -> {
                    val tx = args[0] as TransactionEntity
                    insertedTransactions.removeAll { it.id == tx.id }
                    Unit
                }
                "insertTransaction" -> {
                    val tx = args[0] as TransactionEntity
                    insertedTransactions.add(tx)
                    tx.id
                }
                "findTransactionByAutoKey" -> {
                    val key = args[0] as String
                    insertedTransactions.firstOrNull { it.autoGeneratedKey == key }
                }
                else -> kotlinx.coroutines.flow.emptyFlow<Any>()
            }
        } as de.smartfinance.app.data.local.SmartFinanceDao

        val repo = de.smartfinance.app.data.repository.FinanceRepository(fakeDao)

        kotlinx.coroutines.runBlocking {
            // 1. Nutzer löscht die Buchung
            repo.deleteTransaction(zombieTx)
            assertEquals(0, insertedTransactions.size)
            // Altes Kategorie-Template defaultAmount wurde bereinigt
            assertEquals(null, storedCategories.first().defaultAmount)

            // 2. Simulierter App-Neustart / Monatswechsel ruft ensureInitializedAndSyncRecurring & processDueRecurringBookings auf
            repo.ensureInitializedAndSyncRecurring()
            repo.processDueRecurringBookings(testToday)
            repo.processDueRecurringBookings(testToday.plusMonths(1))
        }

        // Gelöschte Buchung darf NIEMALS zurückkehren
        assertEquals(0, insertedTransactions.size)
    }

    /**
     * Test Bugfix 3: Bearbeitete Buchung behält den neuen Betrag und aktualisiert die
     * Monats-Ausgaben-/Einnahmen-Summen sowie das freie Restbudget exakt um die Differenz.
     */
    @Test
    fun testBugfix_editedTransactionUpdatesMonthlyTotalsByExactDelta() {
        val incomeCat = CategoryTabEntity(
            id = 1L,
            name = "Gehalt",
            iconKey = "income",
            colorHex = 0xFF10B981,
            categoryType = CategoryType.INCOME
        )
        val foodCat = CategoryTabEntity(
            id = 2L,
            name = "Lebensmittel",
            iconKey = "cart",
            colorHex = 0xFF10B981,
            categoryType = CategoryType.VARIABLE_EXPENSE
        )
        val cats = listOf(incomeCat, foodCat)

        val salary = TransactionEntity(
            id = 1L,
            title = "Gehalt",
            amount = 2000.0,
            transactionType = TransactionType.INCOME,
            categoryId = 1L,
            categoryName = "Gehalt",
            dateEpochDay = testToday.toEpochDay()
        )
        val originalExpense = TransactionEntity(
            id = 2L,
            title = "Supermarkt",
            amount = 100.0,
            transactionType = TransactionType.EXPENSE,
            categoryId = 2L,
            categoryName = "Lebensmittel",
            dateEpochDay = testToday.toEpochDay()
        )

        val beforeSnapshot = SmartFinanceEngine.analyzeMonth(
            selectedYearMonth = testYearMonth,
            today = testToday,
            billingStartDay = 1,
            avgWindowMonths = 3,
            categories = cats,
            allTransactions = listOf(salary, originalExpense),
            savingsGoals = emptyList()
        )
        assertEquals(100.0, beforeSnapshot.additionalExpensesTotal, 0.001)
        assertEquals(1900.0, beforeSnapshot.remainingFreeBudgetMonth, 0.001)

        // Nutzer bearbeitet Betrag auf "136,91" (Delta = +36,91 € Ausgabe -> -36,91 € Restbudget)
        val newParsedAmount = SmartFinanceEngine.parseGermanAmount("136,91")!!
        val editedExpense = originalExpense.copy(
            id = originalExpense.id,
            amount = newParsedAmount,
            autoGeneratedKey = null
        )

        val afterSnapshot = SmartFinanceEngine.analyzeMonth(
            selectedYearMonth = testYearMonth,
            today = testToday,
            billingStartDay = 1,
            avgWindowMonths = 3,
            categories = cats,
            allTransactions = listOf(salary, editedExpense),
            savingsGoals = emptyList()
        )
        assertEquals(136.91, afterSnapshot.additionalExpensesTotal, 0.001)
        assertEquals(1863.09, afterSnapshot.remainingFreeBudgetMonth, 0.001)
        assertEquals(36.91, afterSnapshot.additionalExpensesTotal - beforeSnapshot.additionalExpensesTotal, 0.001)
        assertEquals(-36.91, afterSnapshot.remainingFreeBudgetMonth - beforeSnapshot.remainingFreeBudgetMonth, 0.001)
    }

    /**
     * Test Billing Cycle 1–3:
     * 1. startDay = 1 -> 01.11.2026 bis 30.11.2026
     * 2. startDay = 15 -> 15.11.2026 bis 14.12.2026 (kein Überlapp am 15.!)
     * 3. Jahreswechsel bei startDay = 15 im Dezember -> 15.12.2026 bis 14.01.2027
     * 4. Aktiver Zeitraum am 07.12.2026 bei startDay = 15 -> 15.11.2026 bis 14.12.2026 inkl. exakter Filterung & Resttage.
     */
    @Test
    fun testBillingCycle_resolveBillingPeriod_calendarCustomAndYearBoundary() {
        // 1. Klassischer Kalendermonat (startDay = 1)
        val (calStart, calEnd) = SmartFinanceEngine.resolveBillingPeriod(YearMonth.of(2026, 11), 1)
        assertEquals(LocalDate.of(2026, 11, 1), calStart)
        assertEquals(LocalDate.of(2026, 11, 30), calEnd)

        // 2. Lohn-Zyklus ab 15. im November -> 15.11.2026 bis 14.12.2026 (kein Überlapp am 15.12.)
        val (novStart, novEnd) = SmartFinanceEngine.resolveBillingPeriod(YearMonth.of(2026, 11), 15)
        assertEquals(LocalDate.of(2026, 11, 15), novStart)
        assertEquals(LocalDate.of(2026, 12, 14), novEnd)

        // 3. Jahreswechsel bei startDay = 15 im Dezember -> 15.12.2026 bis 14.01.2027
        val (decStart, decEnd) = SmartFinanceEngine.resolveBillingPeriod(YearMonth.of(2026, 12), 15)
        assertEquals(LocalDate.of(2026, 12, 15), decStart)
        assertEquals(LocalDate.of(2027, 1, 14), decEnd)
        // Kein Tag doppelt gezählt: Tag nach novEnd ist exakt decStart
        assertEquals(novEnd.plusDays(1), decStart)

        // 4. Automatische Start-Periode am 07.12.2026 bei startDay = 15 -> November-Zyklus (15.11.–14.12.2026)
        val dec7 = LocalDate.of(2026, 12, 7)
        val activeYm = SmartFinanceEngine.resolveActiveYearMonth(dec7, 15)
        assertEquals(YearMonth.of(2026, 11), activeYm)
        val (activeStart, activeEnd) = SmartFinanceEngine.resolveBillingPeriod(activeYm, 15)
        assertEquals(LocalDate.of(2026, 11, 15), activeStart)
        assertEquals(LocalDate.of(2026, 12, 14), activeEnd)
        assertEquals("15.11. – 14.12.26", SmartFinanceEngine.formatCompactPeriodLabel(activeStart, activeEnd))

        // Cockpit-Filterung & Resttage: 07.12. bis inkl. 14.12. = 8 Resttage
        val incomeCat = CategoryTabEntity(
            id = 1L, name = "Gehalt", iconKey = "income", colorHex = 0xFF10B981, categoryType = CategoryType.INCOME
        )
        val expCat = CategoryTabEntity(
            id = 2L, name = "Lebensmittel", iconKey = "cart", colorHex = 0xFF10B981, categoryType = CategoryType.VARIABLE_EXPENSE
        )
        val txs = listOf(
            // Vor Zyklus (14.11.) -> darf NICHT zählen
            TransactionEntity(id = 1L, title = "Alt", amount = 50.0, transactionType = TransactionType.EXPENSE, categoryId = 2L, categoryName = "Lebensmittel", dateEpochDay = LocalDate.of(2026, 11, 14).toEpochDay()),
            // Im Zyklus (15.11.) -> Gehalt zählt
            TransactionEntity(id = 2L, title = "Gehalt", amount = 2400.0, transactionType = TransactionType.INCOME, categoryId = 1L, categoryName = "Gehalt", dateEpochDay = LocalDate.of(2026, 11, 15).toEpochDay()),
            // Im Zyklus (07.12.) -> Ausgabe zählt
            TransactionEntity(id = 3L, title = "Einkauf", amount = 400.0, transactionType = TransactionType.EXPENSE, categoryId = 2L, categoryName = "Lebensmittel", dateEpochDay = dec7.toEpochDay()),
            // Nach Zyklus (15.12.) -> darf NICHT zählen
            TransactionEntity(id = 4L, title = "Nächster Zyklus", amount = 99.0, transactionType = TransactionType.EXPENSE, categoryId = 2L, categoryName = "Lebensmittel", dateEpochDay = LocalDate.of(2026, 12, 15).toEpochDay())
        )
        val snapshot = SmartFinanceEngine.analyzeMonth(
            selectedYearMonth = activeYm,
            today = dec7,
            billingStartDay = 15,
            avgWindowMonths = 3,
            categories = listOf(incomeCat, expCat),
            allTransactions = txs,
            savingsGoals = emptyList()
        )
        assertEquals(2400.0, snapshot.actualIncome, 0.001)
        assertEquals(400.0, snapshot.additionalExpensesTotal, 0.001)
        assertEquals(2000.0, snapshot.remainingFreeBudgetMonth, 0.001)
        assertEquals(8, snapshot.remainingDaysInMonth)
        assertEquals(250.0, snapshot.dynamicDailyBudgetToday, 0.001)
    }

    /**
     * Test 1-Klick-Markierung (Fixkosten & Monatl. Rate):
     * Speichert & liest als Fixkosten (MONTHLY) bzw. Monatl. Rate (INSTALLMENT) markierte Buchungen
     * und verifiziert, dass gelöschte Einträge beim Neustart niemals wiederhergestellt werden.
     */
    @Test
    fun testFixedCostAndInstallmentTagging_persistsAndNeverAutoRegeneratesDeleted() {
        val storedTransactions = mutableListOf<TransactionEntity>()
        val storedCategories = mutableListOf(
            CategoryTabEntity(
                id = 10L,
                name = "Fixkosten",
                iconKey = "home",
                colorHex = 0xFFF59E0B,
                categoryType = CategoryType.FIXED_EXPENSE,
                billingInterval = BillingInterval.MONTHLY
            )
        )
        var nextId = 1L

        val fakeDao = java.lang.reflect.Proxy.newProxyInstance(
            de.smartfinance.app.data.local.SmartFinanceDao::class.java.classLoader,
            arrayOf(de.smartfinance.app.data.local.SmartFinanceDao::class.java)
        ) { _, method, args ->
            when (method.name) {
                "getAllCategoryTabsOnce" -> storedCategories.toList()
                "updateCategoryTab" -> {
                    val updated = args[0] as CategoryTabEntity
                    val idx = storedCategories.indexOfFirst { it.id == updated.id }
                    if (idx >= 0) storedCategories[idx] = updated
                    Unit
                }
                "insertTransaction" -> {
                    val tx = args[0] as TransactionEntity
                    val assigned = if (tx.id == 0L) tx.copy(id = nextId++) else tx
                    storedTransactions.removeAll { it.id == assigned.id }
                    storedTransactions.add(assigned)
                    assigned.id
                }
                "updateTransaction" -> {
                    val tx = args[0] as TransactionEntity
                    val idx = storedTransactions.indexOfFirst { it.id == tx.id }
                    if (idx >= 0) storedTransactions[idx] = tx
                    Unit
                }
                "deleteTransaction" -> {
                    val tx = args[0] as TransactionEntity
                    storedTransactions.removeAll { it.id == tx.id }
                    Unit
                }
                "getAllTransactionsOnce" -> storedTransactions.toList()
                else -> kotlinx.coroutines.flow.emptyFlow<Any>()
            }
        } as de.smartfinance.app.data.local.SmartFinanceDao

        val repo = de.smartfinance.app.data.repository.FinanceRepository(fakeDao)

        kotlinx.coroutines.runBlocking {
            val fixedCostTx = TransactionEntity(
                title = "Miete",
                amount = 750.0,
                transactionType = TransactionType.EXPENSE,
                categoryId = 10L,
                categoryName = "Fixkosten",
                dateEpochDay = testToday.toEpochDay(),
                isFixedRecurring = true,
                billingInterval = BillingInterval.MONTHLY
            )
            val installmentTx = TransactionEntity(
                title = "Laptop Rate",
                amount = 95.0,
                transactionType = TransactionType.EXPENSE,
                categoryId = 10L,
                categoryName = "Fixkosten",
                dateEpochDay = testToday.toEpochDay(),
                isFixedRecurring = true,
                billingInterval = BillingInterval.INSTALLMENT
            )

            repo.addTransaction(fixedCostTx)
            repo.addTransaction(installmentTx)

            assertEquals(2, storedTransactions.size)
            val savedFixed = storedTransactions.first { it.title == "Miete" }
            val savedInstallment = storedTransactions.first { it.title == "Laptop Rate" }
            assertEquals(true, savedFixed.isFixedRecurring)
            assertEquals(BillingInterval.MONTHLY, savedFixed.billingInterval)
            assertEquals(true, savedInstallment.isFixedRecurring)
            assertEquals(BillingInterval.INSTALLMENT, savedInstallment.billingInterval)

            // Löschen beider Buchungen + simulierter App-Neustart / Sync
            repo.deleteTransaction(savedFixed)
            repo.deleteTransaction(savedInstallment)
            assertEquals(0, storedTransactions.size)

            repo.ensureInitializedAndSyncRecurring()
            repo.processDueRecurringBookings(testToday)
            repo.processDueRecurringBookings(testToday.plusMonths(1))
        }

        // Gelöschte Fixkosten / Raten dürfen niemals automatisch wieder erscheinen
        assertEquals(0, storedTransactions.size)
    }
}







