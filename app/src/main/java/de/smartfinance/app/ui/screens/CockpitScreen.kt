package de.smartfinance.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.smartfinance.app.core.UserSettingsState
import de.smartfinance.app.data.local.BillingInterval
import de.smartfinance.app.data.local.CategoryTabEntity
import de.smartfinance.app.data.local.CategoryType
import de.smartfinance.app.data.local.TransactionEntity
import de.smartfinance.app.data.local.TransactionType
import de.smartfinance.app.domain.DashboardAnalysisSnapshot
import de.smartfinance.app.domain.SavingsGoalProgress
import de.smartfinance.app.domain.SmartFinanceEngine
import de.smartfinance.app.domain.TimeRangeMode
import de.smartfinance.app.ui.SmartFinanceViewModel
import de.smartfinance.app.ui.SortType
import de.smartfinance.app.ui.theme.BudgetRingGreen
import de.smartfinance.app.ui.theme.BudgetRingOrange
import de.smartfinance.app.ui.theme.BudgetRingRed
import de.smartfinance.app.ui.theme.CategoryIconCatalog
import de.smartfinance.app.ui.theme.HeroTurquoiseAccent
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Tab 1: "Übersicht" im Ultra-Clean "Finanzguru-Style" Layout (Build #5):
 * - Violette Hero-Karte direkt ganz oben (Update-Hinweis liegt in der Benachrichtigungs-Glocke)
 * - "Budgets"-Karte mit exakt 4 Budget-Ringen + 5. Kreis '+'-Button gleichmäßig über die Breite verteilt (Arrangement.SpaceBetween)
 * - Abwechslungsreiche, edle Kategorie-Farben für die runden Icon-Kreise in "Nächste Abbuchungen" & "Letzte Buchungen"
 * - Großzügiges PaddingValues(bottom = 112.dp), damit der '+' FloatingActionButton niemals Euro-Beträge verdeckt
 */
@Composable
fun CockpitScreen(
    selectedMonthPage: Int,
    totalMonthPages: Int,
    snapshotForPage: (Int) -> DashboardAnalysisSnapshot,
    categories: List<CategoryTabEntity>,
    allTransactions: List<TransactionEntity>,
    selectedCategoryId: Long?,
    settingsState: UserSettingsState,
    sortType: SortType = SortType.DATE,
    showBackupReminder: Boolean = false,
    onSelectSortType: (SortType) -> Unit = {},
    onOpenGlobalSearch: () -> Unit = {},
    onOpenDataVaultForBackup: () -> Unit = {},
    onSnoozeBackupReminder: () -> Unit = {},
    onSelectMonthPage: (Int) -> Unit,
    onSelectCategoryFilter: (Long?) -> Unit,
    onSelectTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (TransactionEntity) -> Unit = {},
    onArchiveTransaction: (TransactionEntity) -> Unit = {},
    onOpenAddBooking: () -> Unit,
    onUpdatePlannedIncome: (Double, Int?) -> Unit,
    onSaveCategory: (CategoryTabEntity) -> Unit = {}
) {
    val pagerState = rememberPagerState(
        initialPage = selectedMonthPage,
        pageCount = { totalMonthPages }
    )

    LaunchedEffect(selectedMonthPage) {
        if (pagerState.currentPage != selectedMonthPage) {
            pagerState.animateScrollToPage(selectedMonthPage)
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != selectedMonthPage) {
            onSelectMonthPage(pagerState.currentPage)
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize()
    ) { page ->
        val snapshot = remember(page, snapshotForPage, categories, allTransactions, settingsState) {
            snapshotForPage(page)
        }

        OverviewMonthContent(
            snapshot = snapshot,
            categories = categories,
            allTransactions = allTransactions,
            selectedCategoryId = selectedCategoryId,
            settingsState = settingsState,
            sortType = sortType,
            showBackupReminder = showBackupReminder,
            onSelectSortType = onSelectSortType,
            onOpenGlobalSearch = onOpenGlobalSearch,
            onOpenDataVaultForBackup = onOpenDataVaultForBackup,
            onSnoozeBackupReminder = onSnoozeBackupReminder,
            onSelectCategoryFilter = onSelectCategoryFilter,
            onSelectTransaction = onSelectTransaction,
            onDeleteTransaction = onDeleteTransaction,
            onArchiveTransaction = onArchiveTransaction,
            onOpenAddBooking = onOpenAddBooking,
            onUpdatePlannedIncome = onUpdatePlannedIncome,
            onSaveCategory = onSaveCategory
        )
    }
}

@Composable
private fun OverviewMonthContent(
    snapshot: DashboardAnalysisSnapshot,
    categories: List<CategoryTabEntity>,
    allTransactions: List<TransactionEntity>,
    selectedCategoryId: Long?,
    settingsState: UserSettingsState,
    sortType: SortType = SortType.DATE,
    showBackupReminder: Boolean = false,
    onSelectSortType: (SortType) -> Unit = {},
    onOpenGlobalSearch: () -> Unit = {},
    onOpenDataVaultForBackup: () -> Unit = {},
    onSnoozeBackupReminder: () -> Unit = {},
    onSelectCategoryFilter: (Long?) -> Unit,
    onSelectTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (TransactionEntity) -> Unit = {},
    onArchiveTransaction: (TransactionEntity) -> Unit = {},
    onOpenAddBooking: () -> Unit,
    onUpdatePlannedIncome: (Double, Int?) -> Unit,
    onSaveCategory: (CategoryTabEntity) -> Unit = {}
) {
    var showIncomeDialog by remember { mutableStateOf(false) }

    val incomeCategory = remember(categories) {
        categories.firstOrNull { it.categoryType == CategoryType.INCOME }
    }

    val periodTransactions = remember(
        allTransactions,
        snapshot.periodStartEpoch,
        snapshot.periodEndEpoch,
        selectedCategoryId,
        sortType
    ) {
        val filtered = allTransactions
            .filter { !it.isArchived }
            .filter { tx ->
                tx.dateEpochDay in snapshot.periodStartEpoch..snapshot.periodEndEpoch
            }
            .filter { tx ->
                selectedCategoryId == null || tx.categoryId == selectedCategoryId
            }
        SmartFinanceViewModel.sortTransactions(filtered, sortType)
    }

    val categoryById = remember(categories) {
        categories.associateBy { it.id }
    }

    var isOverviewInstallmentsExpanded by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 1. DIE CLEAN M3 HERO-KARTE (Oben im "Übersicht"-Tab: vom Gehalt verfügbar, Einnahmen, Heute frei)
        item {
            HeroBudgetCard(
                snapshot = snapshot,
                onClickHero = {},
                onClickEditIncome = { showIncomeDialog = true }
            )
        }

        // 2. EINKLAPPBARE RATEN- & POSTEN-SUMMENKARTE (Standardmäßig eingeklappt als schlanke Zeile)
        if (snapshot.openInstallmentsDebtTotal > 0.0) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isOverviewInstallmentsExpanded = !isOverviewInstallmentsExpanded }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Raten & Offene Posten: ${SmartFinanceEngine.formatEuro(snapshot.openInstallmentsDebtTotal)} offen",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { isOverviewInstallmentsExpanded = !isOverviewInstallmentsExpanded },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (isOverviewInstallmentsExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (isOverviewInstallmentsExpanded) "Einklappen" else "Ausklappen",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        AnimatedVisibility(visible = isOverviewInstallmentsExpanded) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Offene Restschuld:",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = SmartFinanceEngine.formatEuro(snapshot.openInstallmentsDebtTotal),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                if (snapshot.activeInstallmentsRateTotal > 0.0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Laufende Raten diesen Monat:",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "-${SmartFinanceEngine.formatEuro(snapshot.activeInstallmentsRateTotal)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Optionale dezente 30-Tage-Backup-Erinnerung (Clean-Slate-sicher)
        if (showBackupReminder) {
            item {
                BackupReminderCard(
                    lastBackupEpochDay = settingsState.lastBackupEpochDay,
                    onBackupNow = onOpenDataVaultForBackup,
                    onSnooze = onSnoozeBackupReminder
                )
            }
        }

        // 2. GRUPPIERTER LISTEN-CONTAINER: "Letzte Buchungen" (viel Platz für alle Einträge)
        item {
            RecentBookingsGroupedSection(
                transactions = periodTransactions,
                categoryById = categoryById,
                selectedCategoryName = selectedCategoryId?.let { categoryById[it]?.name },
                showIcons = settingsState.showBookingCategoryIcons,
                sortType = sortType,
                onSelectSortType = onSelectSortType,
                onOpenGlobalSearch = onOpenGlobalSearch,
                onClearFilter = { onSelectCategoryFilter(null) },
                onSelectTransaction = onSelectTransaction,
                onDeleteTransaction = onDeleteTransaction,
                onArchiveTransaction = onArchiveTransaction,
                onEmptyClick = onOpenAddBooking
            )
        }
    }

    if (showIncomeDialog) {
        IncomeEditDialog(
            initialAmount = incomeCategory?.defaultAmount ?: 0.0,
            initialPayDay = incomeCategory?.dueDayOfMonth ?: 1,
            onDismiss = { showIncomeDialog = false },
            onSave = { amount, payDay ->
                onUpdatePlannedIncome(amount, payDay)
                showIncomeDialog = false
            }
        )
    }
}

@Composable
private fun IncomeEditDialog(
    initialAmount: Double,
    initialPayDay: Int,
    onDismiss: () -> Unit,
    onSave: (Double, Int?) -> Unit
) {
    var amountText by remember {
        mutableStateOf(if (initialAmount > 0.0) String.format(Locale.GERMAN, "%.2f", initialAmount) else "")
    }
    var payDayText by remember {
        mutableStateOf(initialPayDay.toString())
    }

    var isSubmitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Monatliche Einnahmen / Grundgehalt",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Trage dein monatliches Grundgehalt bzw. deine geplanten monatlichen Einnahmen ein. Du kannst Einzel-Einnahmen jederzeit auch über den '+' Button buchen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monatliche Einnahmen (€)") },
                    placeholder = { Text("0,00") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = payDayText,
                    onValueChange = { payDayText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Gehalts-Tag im Monat (1–31)") },
                    placeholder = { Text("1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting,
                onClick = {
                    if (isSubmitting) return@Button
                    isSubmitting = true
                    val amt = SmartFinanceEngine.parseGermanAmount(amountText)?.coerceAtLeast(0.0) ?: 0.0
                    val day = payDayText.toIntOrNull()?.coerceIn(1, 31)
                    onSave(amt, if (amt > 0.0) (day ?: 1) else null)
                }
            ) {
                Text("Speichern")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}

/**
 * 2. DIE CLEAN MATERIAL 3 HERO-KARTE (Oben im "Übersicht"-Tab)
 */
@Composable
private fun HeroBudgetCard(
    snapshot: DashboardAnalysisSnapshot,
    onClickHero: () -> Unit,
    onClickEditIncome: () -> Unit
) {
    val effectiveIncome = max(snapshot.actualIncome, snapshot.targetIncome)
    val availableRatio = if (effectiveIncome > 0.0) {
        (snapshot.remainingFreeBudgetMonth / effectiveIncome).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClickHero() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Kopfzeile der Karte
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Statistik",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val daysLabel = if (snapshot.billingStartDay > 1) {
                    "${snapshot.remainingDaysInMonth} Tage bis Zyklusende >"
                } else {
                    "${snapshot.remainingDaysInMonth} Tage bis Monatsende >"
                }
                Text(
                    text = daysLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                    softWrap = false
                )
            }

            // Zentrum der Karte: Riesige, fette Zahl + dynamisches Verfügbarkeits-Label
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = SmartFinanceEngine.formatEuro(snapshot.remainingFreeBudgetMonth),
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "vom Gehalt verfügbar",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            // Fortschrittsbalken & Tagessatz
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LinearProgressIndicator(
                    progress = { availableRatio },
                    color = HeroTurquoiseAccent,
                    trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onClickEditIncome() }
                                .padding(vertical = 2.dp, horizontal = 4.dp)
                        ) {
                            Text(
                                text = "Einnahmen: +${SmartFinanceEngine.formatEuro(effectiveIncome)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Einnahmen eintragen",
                                tint = HeroTurquoiseAccent,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = "Ausgaben: -${SmartFinanceEngine.formatEuro(snapshot.additionalExpensesTotal)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                    Text(
                        text = "Heute frei: ${SmartFinanceEngine.formatEuro(snapshot.dynamicDailyBudgetToday)} / Tag",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = HeroTurquoiseAccent
                    )
                }
            }
        }
    }
}

/**
 * 3. DIE "BUDGETS"-KARTE MIT RUNDEN KREIS-RINGEN (Build #5):
 * - Zeigt exakt 4 Budget-Ringe + direkt daneben als 5. Kreis den '+'-Button
 *   gleichmäßig verteilt über die Kartenbreite (Arrangement.SpaceBetween),
 *   sodass alle 5 Kreise ohne Abschneiden am rechten Rand komplett sichtbar sind.
 * - Alle weiteren Kategorien öffnen sich über "Alle anzeigen >".
 */
@Composable
private fun CircularBudgetsCard(
    categories: List<CategoryTabEntity>,
    spentPerCategory: Map<Long, Double>,
    selectedCategoryId: Long?,
    onSelectCategory: (Long) -> Unit,
    onEditCategory: (CategoryTabEntity) -> Unit = {},
    onShowAllBudgets: () -> Unit,
    onAddNewBudget: () -> Unit
) {
    val visibleFourCategories = remember(categories) {
        categories.take(4)
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Budgets",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Alle anzeigen >",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.clickable { onShowAllBudgets() }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                visibleFourCategories.forEach { category ->
                    val spent = spentPerCategory[category.id] ?: 0.0
                    val limit = category.monthlyBudgetLimit ?: category.defaultAmount ?: 0.0
                    val ratio = if (limit > 0.0) (spent / limit).toFloat() else 0f
                    val ringColor = when {
                        ratio > 1.0f -> BudgetRingRed
                        ratio >= 0.75f -> BudgetRingOrange
                        else -> BudgetRingGreen
                    }
                    val accentColor = CategoryIconCatalog.accentColorFor(category.iconKey, category.name)
                    val isSelected = selectedCategoryId == category.id

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(62.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectCategory(category.id) }
                            .padding(vertical = 2.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(52.dp)
                        ) {
                            CircularProgressIndicator(
                                progress = { 1f },
                                modifier = Modifier.size(52.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                strokeWidth = 4.dp
                            )
                            if (ratio > 0f) {
                                CircularProgressIndicator(
                                    progress = { ratio.coerceIn(0.05f, 1f) },
                                    modifier = Modifier.size(52.dp),
                                    color = ringColor,
                                    strokeWidth = 4.dp,
                                    strokeCap = StrokeCap.Round
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) {
                                    accentColor.copy(alpha = 0.25f)
                                } else {
                                    accentColor.copy(alpha = 0.14f)
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = CategoryIconCatalog.iconForKey(category.iconKey),
                                        contentDescription = category.name,
                                        tint = accentColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = category.name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )

                        if (limit > 0.0) {
                            Text(
                                text = "${(ratio * 100).roundToInt()} %",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ratio > 0f) ringColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "von ${limit.roundToInt()} €",
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        } else {
                            Text(
                                text = "Kein Limit",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                    }
                }

                // 5. Kreis: Runder '+'-Button rechts neben den 4 Budget-Ringen
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(62.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onAddNewBudget() }
                        .padding(vertical = 2.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .border(
                                width = 1.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape
                            )
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Neues Monatsbudget hinzufügen",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Neu",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Wenn eine Kategorie ausgewählt ist: Zeige eine Schnell-Option zum Bearbeiten des Monatslimits
            selectedCategoryId?.let { selId ->
                categories.firstOrNull { it.id == selId }?.let { selCat ->
                    val selLimit = selCat.monthlyBudgetLimit ?: selCat.defaultAmount ?: 0.0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .clickable { onEditCategory(selCat) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Limit für ${selCat.name} anpassen",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = if (selLimit > 0.0) "${SmartFinanceEngine.formatEuro(selLimit)} >" else "Kein Limit >",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManageBudgetsDialog(
    categories: List<CategoryTabEntity>,
    spentPerCategory: Map<Long, Double>,
    onDismiss: () -> Unit,
    onEditLimit: (CategoryTabEntity) -> Unit,
    onAddNew: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Variable Monatsbudgets",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Verwalte hier deine variablen Ausgaben-Budgets (Lebensmittel, Freizeit etc.). Diese Limits dienen als Ziel-Obergrenze für die Budget-Ringe im Cockpit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (categories.isEmpty()) {
                    Text(
                        text = "Noch keine variablen Kategorien angelegt.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    categories.forEach { cat ->
                        val spent = spentPerCategory[cat.id] ?: 0.0
                        val limit = cat.monthlyBudgetLimit ?: cat.defaultAmount ?: 0.0
                        val ratio = if (limit > 0.0) (spent / limit).toFloat() else 0f
                        val accentColor = CategoryIconCatalog.accentColorFor(cat.iconKey, cat.name)

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = accentColor.copy(alpha = 0.18f),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = CategoryIconCatalog.iconForKey(cat.iconKey),
                                                contentDescription = cat.name,
                                                tint = accentColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    Column {
                                        Text(
                                            text = cat.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (limit > 0.0) {
                                                "${SmartFinanceEngine.formatEuro(spent)} von ${SmartFinanceEngine.formatEuro(limit)} (${(ratio * 100).roundToInt()}%)"
                                            } else {
                                                "${SmartFinanceEngine.formatEuro(spent)} (Kein Limit gesetzt)"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                TextButton(
                                    onClick = {
                                        onDismiss()
                                        onEditLimit(cat)
                                    }
                                ) {
                                    Text("Limit", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onAddNew()
                }
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Neues Budget")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Schließen")
            }
        }
    )
}

@Composable
private fun EditBudgetLimitDialog(
    category: CategoryTabEntity,
    spentThisMonth: Double,
    onDismiss: () -> Unit,
    onSaveLimit: (Double?) -> Unit
) {
    val currentLimit = category.monthlyBudgetLimit ?: category.defaultAmount ?: 0.0
    var limitText by remember {
        mutableStateOf(if (currentLimit > 0.0) String.format(Locale.GERMAN, "%.2f", currentLimit) else "")
    }
    var isSubmitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Monatslimit für ${category.name}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Diesen Monat bisher ausgegeben: ${SmartFinanceEngine.formatEuro(spentThisMonth)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Das Monatslimit legt die Obergrenze für den Kreis-Ring fest. Es ist keine Einnahme und kein Fixkosten-Vertrag, sondern dein Ziel-Budget für den Monat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it },
                    label = { Text("Monatslimit (€)") },
                    placeholder = { Text("z. B. 400,00") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting,
                onClick = {
                    if (isSubmitting) return@Button
                    isSubmitting = true
                    val parsed = limitText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0)
                    onSaveLimit(if (parsed != null && parsed > 0.0) parsed else null)
                }
            ) {
                Text("Speichern")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (currentLimit > 0.0) {
                    TextButton(onClick = { onSaveLimit(null) }) {
                        Text("Limit löschen", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Abbrechen")
                }
            }
        }
    )
}

@Composable
private fun CreateBudgetCategoryDialog(
    onDismiss: () -> Unit,
    onSave: (CategoryTabEntity) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var limitText by remember { mutableStateOf("") }
    var selectedIcon by remember { mutableStateOf("cart") }
    var isSubmitting by remember { mutableStateOf(false) }
    val iconChoices = listOf("cart", "restaurant", "coffee", "car", "sports", "leisure", "shopping", "gift", "health", "pet")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Neues Monatsbudget anlegen",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Erstelle eine neue variable Ausgaben-Kategorie (z. B. 'Shopping', 'Kino', 'Snacks') und setze optional ein monatliches Limit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Kategorie-Name *") },
                    placeholder = { Text("z. B. Shopping") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it },
                    label = { Text("Monatslimit (€) (optional)") },
                    placeholder = { Text("z. B. 200,00") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Symbol wählen:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    iconChoices.forEach { iconKey ->
                        val isSelected = selectedIcon == iconKey
                        val accentColor = CategoryIconCatalog.accentColorFor(iconKey, iconKey)
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) accentColor else accentColor.copy(alpha = 0.15f),
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable { selectedIcon = iconKey }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = CategoryIconCatalog.iconForKey(iconKey),
                                    contentDescription = iconKey,
                                    tint = if (isSelected) Color.White else accentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting && name.isNotBlank(),
                onClick = {
                    if (isSubmitting) return@Button
                    if (name.isNotBlank()) {
                        isSubmitting = true
                        val limit = limitText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0)
                        val color = CategoryIconCatalog.accentColorFor(selectedIcon, name).value.toLong()
                        onSave(
                            CategoryTabEntity(
                                name = name.trim(),
                                iconKey = selectedIcon,
                                colorHex = color,
                                categoryType = CategoryType.VARIABLE_EXPENSE,
                                monthlyBudgetLimit = if (limit != null && limit > 0.0) limit else null
                            )
                        )
                    }
                }
            ) {
                Text("Anlegen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}

/**
 * 4.1 GRUPPIERTER LISTEN-CONTAINER: Sektion "Nächste Abbuchungen (Wächter)"
 * - Sektions-Überschrift (fett, 18.sp) außerhalb der Karte
 * - Gemeinsamer Karten-Container (RoundedCornerShape(20.dp)) mit den nächsten 2–3 anstehenden Fixkosten
 * - Jede Kategorie hat ihre eigene, edle Hintergrundfarbe für den runden Icon-Kreis
 * - Zeilen innen durch HorizontalDivider(thickness = 0.5.dp) getrennt + Link "Belastungswelle öffnen >"
 */
@Composable
private fun UpcomingDebitsGroupedSection(
    snapshot: DashboardAnalysisSnapshot,
    onOpenWaveAnalytics: () -> Unit,
    onEmptyClick: () -> Unit
) {
    val nextItems = remember(snapshot.upcomingDebits) {
        snapshot.upcomingDebits.take(3)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Nächste Abbuchungen (Wächter)",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Offen: ${SmartFinanceEngine.formatEuro(snapshot.openUpcomingFixedTotal)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (nextItems.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEmptyClick() }
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Noch keine Einträge vorhanden – tippe hier oder auf +, um deine eigenen Werte einzutragen",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    nextItems.forEachIndexed { index, debit ->
                        val daysText = when (debit.daysUntilDue) {
                            0 -> "Heute (${debit.dueDateFormatted})"
                            1 -> "Morgen (${debit.dueDateFormatted})"
                            else -> "In ${debit.daysUntilDue} Tagen (${debit.dueDateFormatted})"
                        }
                        val accentColor = CategoryIconCatalog.accentColorFor(
                            iconKey = debit.iconKey,
                            titleOrCategory = "${debit.title} ${debit.categoryName}"
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenWaveAnalytics() }
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = accentColor.copy(alpha = 0.15f),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = CategoryIconCatalog.iconForKey(debit.iconKey),
                                            contentDescription = debit.title,
                                            tint = accentColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = debit.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$daysText • Tag ${debit.dueDayOfMonth}.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Text(
                                text = "-${SmartFinanceEngine.formatEuro(debit.amount)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (index < nextItems.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(start = 68.dp, end = 16.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                // Link "Belastungswelle öffnen >"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenWaveAnalytics() }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Belastungswelle öffnen >",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * 4.2 GRUPPIERTER LISTEN-CONTAINER: Sektion "Letzte Buchungen"
 * - Sektions-Überschrift (fett, 18.sp) außerhalb der Karte
 * - EIN gemeinsamer Karten-Container (RoundedCornerShape(20.dp)), Zeilen durch HorizontalDivider(thickness = 0.5.dp) getrennt
 * - Jede Kategorie hat ihre eigene, edle Hintergrundfarbe für den runden Icon-Kreis
 * - Rechts Betrag in Grün (Einnahme) oder Neutral/Dunkel (Ausgabe)
 * - Tap auf eine Zeile öffnet das Bearbeiten/Löschen-BottomSheet
 */
@Composable
private fun BackupReminderCard(
    lastBackupEpochDay: Long,
    onBackupNow: () -> Unit,
    onSnooze: () -> Unit
) {
    val subtitleText = if (lastBackupEpochDay > 0L) {
        val daysAgo = (LocalDate.now().toEpochDay() - lastBackupEpochDay).coerceAtLeast(1L)
        "Letztes Backup vor $daysAgo Tagen"
    } else {
        "Noch kein lokales Backup erstellt"
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Backup,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Datensicherung empfohlen",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onSnooze) {
                    Text("Später")
                }
                Spacer(modifier = Modifier.width(6.dp))
                Button(
                    onClick = onBackupNow,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Jetzt sichern",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

private enum class BookingTypeFilter(val label: String) {
    ALL("Alle"),
    FIXED_COSTS("Fixkosten"),
    INSTALLMENTS("Raten")
}

private val FixedCostAmber = Color(0xFFF59E0B)
private val InstallmentCyan = Color(0xFF0EA5E9)

@Composable
private fun RecentBookingsGroupedSection(
    transactions: List<TransactionEntity>,
    categoryById: Map<Long, CategoryTabEntity>,
    selectedCategoryName: String?,
    showIcons: Boolean = true,
    sortType: SortType = SortType.DATE,
    onSelectSortType: (SortType) -> Unit = {},
    onOpenGlobalSearch: () -> Unit = {},
    onClearFilter: () -> Unit,
    onSelectTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (TransactionEntity) -> Unit = {},
    onArchiveTransaction: (TransactionEntity) -> Unit = {},
    onEmptyClick: () -> Unit
) {
    var bookingFilter by rememberSaveable { mutableStateOf(BookingTypeFilter.ALL) }

    val filteredTransactions = remember(transactions, bookingFilter) {
        when (bookingFilter) {
            BookingTypeFilter.ALL -> transactions
            BookingTypeFilter.FIXED_COSTS -> transactions.filter {
                !it.isIncome && it.isFixedRecurring && it.billingInterval != BillingInterval.INSTALLMENT
            }
            BookingTypeFilter.INSTALLMENTS -> transactions.filter {
                !it.isIncome && it.billingInterval == BillingInterval.INSTALLMENT
            }
        }
    }

    val filteredSum = remember(filteredTransactions, bookingFilter) {
        if (bookingFilter == BookingTypeFilter.ALL) 0.0
        else filteredTransactions.sumOf { kotlin.math.abs(it.amount) }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (selectedCategoryName != null) {
                    "Letzte Buchungen ($selectedCategoryName)"
                } else {
                    "Letzte Buchungen"
                },
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (selectedCategoryName != null) {
                    Text(
                        text = "Filter aufheben",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.clickable { onClearFilter() }
                    )
                } else {
                    Text(
                        text = "${filteredTransactions.size} Einträge",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                IconButton(
                    onClick = onOpenGlobalSearch,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Alle Buchungen durchsuchen",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box {
                    var showSortMenu by remember { mutableStateOf(false) }

                    IconButton(
                        onClick = { showSortMenu = true },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "Buchungen sortieren",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        SortType.entries.forEach { type ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = type.label,
                                        fontWeight = if (type == sortType) FontWeight.Bold else FontWeight.Normal,
                                        color = if (type == sortType) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    onSelectSortType(type)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Kompakte Filter-Chips: Alle | Fixkosten | Raten (+ aktive Summe)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BookingTypeFilter.entries.forEach { filterOption ->
                val selected = bookingFilter == filterOption
                val containerColor = when (filterOption) {
                    BookingTypeFilter.ALL -> MaterialTheme.colorScheme.primaryContainer
                    BookingTypeFilter.FIXED_COSTS -> FixedCostAmber.copy(alpha = 0.20f)
                    BookingTypeFilter.INSTALLMENTS -> InstallmentCyan.copy(alpha = 0.20f)
                }
                val labelColor = when (filterOption) {
                    BookingTypeFilter.ALL -> MaterialTheme.colorScheme.onPrimaryContainer
                    BookingTypeFilter.FIXED_COSTS -> FixedCostAmber
                    BookingTypeFilter.INSTALLMENTS -> InstallmentCyan
                }
                val borderColor = when (filterOption) {
                    BookingTypeFilter.ALL -> MaterialTheme.colorScheme.primary
                    BookingTypeFilter.FIXED_COSTS -> FixedCostAmber
                    BookingTypeFilter.INSTALLMENTS -> InstallmentCyan
                }

                FilterChip(
                    selected = selected,
                    onClick = { bookingFilter = filterOption },
                    label = {
                        Text(
                            text = filterOption.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = containerColor,
                        selectedLabelColor = labelColor
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        selectedBorderColor = borderColor,
                        selectedBorderWidth = 1.dp
                    ),
                    modifier = Modifier.height(32.dp)
                )
            }

            if (bookingFilter != BookingTypeFilter.ALL) {
                Spacer(modifier = Modifier.weight(1f))
                val sumColor = if (bookingFilter == BookingTypeFilter.FIXED_COSTS) FixedCostAmber else InstallmentCyan
                Text(
                    text = "${bookingFilter.label}: -${SmartFinanceEngine.formatEuro(filteredSum)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = sumColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
        ) {
            if (filteredTransactions.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEmptyClick() }
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (bookingFilter == BookingTypeFilter.ALL) {
                            "Noch keine Einträge vorhanden – tippe hier oder auf +, um deine eigenen Werte einzutragen"
                        } else {
                            "Keine Buchungen unter \"${bookingFilter.label}\" in diesem Zeitraum"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val visibleTransactions = filteredTransactions.take(25)
                    visibleTransactions.forEachIndexed { index, tx ->
                        key(tx.id) {
                            SwipeableTransactionItem(
                                tx = tx,
                                category = categoryById[tx.categoryId],
                                showIcons = showIcons,
                                onSelectTransaction = onSelectTransaction,
                                onDeleteTransaction = onDeleteTransaction,
                                onArchiveTransaction = onArchiveTransaction
                            )
                        }

                        if (index < visibleTransactions.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                modifier = Modifier.padding(start = if (showIcons) 68.dp else 16.dp, end = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableTransactionItem(
    tx: TransactionEntity,
    category: CategoryTabEntity?,
    showIcons: Boolean,
    onSelectTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (TransactionEntity) -> Unit,
    onArchiveTransaction: (TransactionEntity) -> Unit
) {
    val currentOnDelete by rememberUpdatedState(onDeleteTransaction)
    val currentOnArchive by rememberUpdatedState(onArchiveTransaction)

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { dismissValue ->
            when (dismissValue) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    currentOnArchive(tx)
                    true
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    currentOnDelete(tx)
                    true
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val color = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> Color(0xFF1976D2) // Blau für Archivieren
                SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.error // Rot für Löschen
                SwipeToDismissBoxValue.Settled -> Color.Transparent
            }
            val alignment = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                SwipeToDismissBoxValue.Settled -> Alignment.Center
            }
            val icon = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> Icons.Default.Archive
                SwipeToDismissBoxValue.EndToStart -> Icons.Default.Delete
                SwipeToDismissBoxValue.Settled -> null
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(color)
                    .padding(horizontal = 20.dp),
                contentAlignment = alignment
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White
                    )
                }
            }
        },
        content = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                val iconKey = tx.resolveIconKey(category?.iconKey)
                val isIncome = tx.transactionType == TransactionType.INCOME
                val isInstallment = !isIncome && tx.billingInterval == BillingInterval.INSTALLMENT
                val isFixedCost = !isIncome && tx.isFixedRecurring && tx.billingInterval != BillingInterval.INSTALLMENT
                val leftBarColor = when {
                    isInstallment -> InstallmentCyan
                    isFixedCost -> FixedCostAmber
                    else -> null
                }
                val dateStr = LocalDate.ofEpochDay(tx.dateEpochDay)
                    .format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))

                val accentColor = CategoryIconCatalog.accentColorFor(
                    iconKey = iconKey,
                    titleOrCategory = "${tx.title} ${tx.categoryName}"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .clickable { onSelectTransaction(tx) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (leftBarColor != null) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .background(leftBarColor)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = if (leftBarColor != null) 13.dp else 16.dp,
                                end = 16.dp,
                                top = 13.dp,
                                bottom = 13.dp
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            if (showIcons) {
                                val circleBg = if (isIncome) Color(0xFF00E676).copy(alpha = 0.20f) else accentColor.copy(alpha = 0.15f)
                                val iconTint = if (isIncome) Color(0xFF00E676) else accentColor
                                Surface(
                                    shape = CircleShape,
                                    color = circleBg,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = CategoryIconCatalog.iconForKey(iconKey),
                                            contentDescription = tx.title,
                                            tint = iconTint,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = tx.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subLabel = buildString {
                                    append(dateStr)
                                    append(" • ")
                                    append(tx.categoryName)
                                    if (tx.smoothOver12Months) append(" • 1/12")
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = subLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isFixedCost || isInstallment) {
                                        val badgeColor = if (isInstallment) InstallmentCyan else FixedCostAmber
                                        val badgeText = if (isInstallment) "Rate" else "Fixkosten"
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = badgeColor.copy(alpha = 0.15f)
                                        ) {
                                            Text(
                                                text = badgeText,
                                                fontSize = 10.sp,
                                                lineHeight = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = badgeColor,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        val prefix = if (isIncome) "+" else "-"
                        val amountColor = if (isIncome) {
                            Color(0xFF00E676)
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                        Text(
                            text = "$prefix${SmartFinanceEngine.formatEuro(kotlin.math.abs(tx.amount))}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = amountColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    )
}

