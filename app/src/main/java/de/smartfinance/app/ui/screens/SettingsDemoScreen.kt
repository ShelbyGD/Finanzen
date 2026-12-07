package de.smartfinance.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.smartfinance.app.core.GeminiVaultState
import de.smartfinance.app.core.UserSettingsState
import de.smartfinance.app.domain.SmartFinanceEngine
import java.time.LocalDate

/**
 * Einstellungen Screen:
 * 1. Monatsrhythmus / Abrechnungszeitraum (Kalendermonat vs. Lohn-Zyklus 1..28)
 * 2. Google Gemini API-Key-Tresor (BYOK)
 * 3. Native App-Sperre (Biometrie, PIN & Muster)
 * 4. Backup-Erinnerung & Kategorie-Icons
 * 5. Datenbank zurücksetzen
 */
@Composable
fun SettingsDemoScreen(
    settingsState: UserSettingsState,
    vaultState: GeminiVaultState,
    onOpenApiKeyVault: () -> Unit,
    onSelectBillingStartDay: (Int) -> Unit = {},
    onToggleAppLock: (Boolean) -> Unit = {},
    onSelectAppLockTimeout: (Int) -> Unit = {},
    onToggleBackupReminder: (Boolean) -> Unit = {},
    onToggleShowBookingCategoryIcons: (Boolean) -> Unit = {},
    onResetAllData: () -> Unit
) {
    var showResetConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Monatsrhythmus / Abrechnungszeitraum
        item {
            BillingCycleSettingsCard(
                billingStartDay = settingsState.billingStartDay,
                onSelectBillingStartDay = onSelectBillingStartDay
            )
        }

        // 2. Google Gemini API-Key-Tresor (BYOK) & Verbindungs-Test
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Google Gemini API-Key-Tresor (BYOK)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (vaultState.hasApiKey) {
                            "Status: Gemini Cloud-KI aktiv (${vaultState.modelDisplayName}) • Key: ${vaultState.maskedApiKey}"
                        } else {
                            "Status: Lokal-Modus aktiv (Kein API-Key hinterlegt). Hinterlege deinen kostenlosen Key von aistudio.google.com für Hybrid-Coach, Vision-Beleg-Split & Sprach-Buchung."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onOpenApiKeyVault,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (vaultState.hasApiKey) {
                                "API-Key & Verbindung testen / Modell wechseln"
                            } else {
                                "Kostenlosen Gemini API-Key hinterlegen & testen"
                            }
                        )
                    }
                }
            }
        }

        // 2. Native App-Sperre (Biometrie, PIN & Muster)
        item {
            AppLockSettingsCard(
                isEnabled = settingsState.isAppLockEnabled,
                timeoutSeconds = settingsState.appLockTimeoutSeconds,
                onToggleEnabled = onToggleAppLock,
                onSelectTimeout = onSelectAppLockTimeout
            )
        }

        // 3. Backup-Erinnerung (alle 30 Tage)
        item {
            BackupReminderSettingsCard(
                isEnabled = settingsState.isBackupReminderEnabled,
                onToggleEnabled = onToggleBackupReminder
            )
        }

        // 4. Runde Kategorie-Icons in Buchungsliste anzeigen
        item {
            BookingIconsToggleCard(
                showIcons = settingsState.showBookingCategoryIcons,
                onToggleShowIcons = onToggleShowBookingCategoryIcons
            )
        }

        // 3. Alle Daten auf 0,00 € zurücksetzen
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Datenbank zurücksetzen",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Setzt alle Buchungen, Kategorie-Budgets, Verträge und Sparziele restlos auf 0,00 € zurück.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedButton(
                        onClick = { showResetConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Alle Daten auf 0,00 € zurücksetzen")
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Auf 0,00 € zurücksetzen?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Möchtest du wirklich alle eingetragenen Buchungen, Budgets und Verträge restlos auf 0,00 € zurücksetzen?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Ja, auf 0,00 € zurücksetzen")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Abbrechen")
                }
            }
        )
    }
}

@Composable
private fun AppLockSettingsCard(
    isEnabled: Boolean,
    timeoutSeconds: Int,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectTimeout: (Int) -> Unit
) {
    val timeoutOptions = listOf(
        0 to "Sofort",
        30 to "30 Sek.",
        60 to "1 Min."
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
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
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "App-Sperre (Biometrie, PIN & Muster)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Schützt deine Finanzdaten beim Start per Fingerabdruck, Gesichtserkennung, PIN oder Muster.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = isEnabled,
                    onCheckedChange = onToggleEnabled
                )
            }

            if (isEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Automatisch sperren nach Hintergrund-Wechsel",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        timeoutOptions.forEach { (seconds, label) ->
                            val selected = timeoutSeconds == seconds
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectTimeout(seconds) },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else {
                                    null
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupReminderSettingsCard(
    isEnabled: Boolean,
    onToggleEnabled: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Backup-Erinnerung (alle 30 Tage)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Erinnert dich dezent auf der Übersicht an ein lokales JSON-Backup, sobald 30 Tage seit der letzten Sicherung vergangen sind.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = isEnabled,
                onCheckedChange = onToggleEnabled
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BillingCycleSettingsCard(
    billingStartDay: Int,
    onSelectBillingStartDay: (Int) -> Unit
) {
    val clampedDay = billingStartDay.coerceIn(1, 28)
    val quickPresets = listOf(
        1 to "1. (Klassisch)",
        15 to "15. (Lohn)",
        25 to "25.",
        28 to "28."
    )
    val today = remember { LocalDate.now() }
    val activeYm = remember(today, clampedDay) {
        SmartFinanceEngine.resolveActiveYearMonth(today, clampedDay)
    }
    val (cycleStart, cycleEnd) = remember(activeYm, clampedDay) {
        SmartFinanceEngine.resolveBillingPeriod(activeYm, clampedDay)
    }
    val previewRangeText = remember(cycleStart, cycleEnd) {
        SmartFinanceEngine.formatFullPeriodLabel(cycleStart, cycleEnd)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Monatsrhythmus / Abrechnungszeitraum",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "Lege fest, ob dein Monat am 1. oder z. B. ab deinem Gehaltstag (15. bis 14.) startet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                quickPresets.forEach { (day, label) ->
                    val selected = clampedDay == day
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectBillingStartDay(day) },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else {
                            null
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Individueller Starttag (1–28):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = { if (clampedDay > 1) onSelectBillingStartDay(clampedDay - 1) },
                        enabled = clampedDay > 1,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Starttag verringern",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "$clampedDay.",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                    FilledTonalIconButton(
                        onClick = { if (clampedDay < 28) onSelectBillingStartDay(clampedDay + 1) },
                        enabled = clampedDay < 28,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Starttag erhöhen",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Aktueller Zyklus: $previewRangeText",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}



