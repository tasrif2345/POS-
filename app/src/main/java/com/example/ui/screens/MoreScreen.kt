package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalStrings
import com.example.core.PosPermission
import com.example.data.BusinessSettingsEntity
import com.example.ui.MoreRoute
import com.example.ui.PosViewModel
import com.example.ui.components.QuickTileButton
import com.example.ui.components.SectionHeader

private data class MoreTileEntry(
    val label: String,
    val icon: ImageVector,
    val tag: String,
    val onClick: () -> Unit
)

@Composable
fun MoreMenuScreen(
    vm: PosViewModel,
    settings: BusinessSettingsEntity,
    onSelectRoute: (MoreRoute) -> Unit
) {
    val s = LocalStrings.current
    val canPurchase = vm.can(PosPermission.PURCHASES_AND_STOCK_ADJUST)
    val canExpense = vm.can(PosPermission.MANAGE_EXPENSES) && settings.featureExpenses
    val canSeeProfit = vm.can(PosPermission.VIEW_COST_AND_PROFIT)
    val isOwner = vm.can(PosPermission.MANAGE_USERS_SETTINGS_BACKUP)

    val opsEntries = buildList {
        if (canPurchase) add(MoreTileEntry(s.purchases, Icons.Outlined.ShoppingBag, "more_purchases") { onSelectRoute(MoreRoute.PURCHASES) })
        if (canExpense) add(MoreTileEntry(s.expenses, Icons.Outlined.Payments, "more_expenses") { onSelectRoute(MoreRoute.EXPENSES) })
        add(MoreTileEntry(s.dayClosing, Icons.Outlined.ReceiptLong, "more_day_closing") { onSelectRoute(MoreRoute.DAY_CLOSING) })
        if (canSeeProfit) add(MoreTileEntry(s.reports, Icons.Outlined.Assessment, "more_reports") { onSelectRoute(MoreRoute.REPORTS) })
    }

    val managementEntries = buildList {
        add(MoreTileEntry(s.printerAndInvoice, Icons.Outlined.Print, "more_printer") { onSelectRoute(MoreRoute.PRINTER) })
        if (isOwner) {
            add(MoreTileEntry(s.usersAndRoles, Icons.Outlined.ManageAccounts, "more_users") { onSelectRoute(MoreRoute.USERS) })
            add(MoreTileEntry(s.backupAndRestore, Icons.Outlined.Backup, "more_backup") { onSelectRoute(MoreRoute.BACKUP) })
        }
    }

    val appSettingsEntries = buildList {
        add(MoreTileEntry(s.accountAndSecurity, Icons.Outlined.Shield, "more_security") { onSelectRoute(MoreRoute.SECURITY) })
        if (isOwner) {
            add(MoreTileEntry(s.settings, Icons.Outlined.Settings, "more_settings") { onSelectRoute(MoreRoute.SETTINGS) })
            add(MoreTileEntry(s.auditLog, Icons.Outlined.HistoryEdu, "more_audit") { onSelectRoute(MoreRoute.AUDIT_LOG) })
        }
        add(MoreTileEntry(s.lockApp, Icons.Outlined.Lock, "more_lock_button") { vm.lockSession() })
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column {
                Text(
                    text = s.tabMore,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${vm.currentUser.value?.name.orEmpty()} • ${vm.currentUser.value?.role.orEmpty()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (opsEntries.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = s.sectionOperations)
                    TileGrid(entries = opsEntries, columns = 3)
                }
            }
        }

        if (managementEntries.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = s.sectionManagement)
                    TileGrid(entries = managementEntries, columns = 3)
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = s.sectionAppSettings)
                TileGrid(entries = appSettingsEntries, columns = 2)
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun TileGrid(entries: List<MoreTileEntry>, columns: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        entries.chunked(columns).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { entry ->
                    QuickTileButton(
                        label = entry.label,
                        icon = entry.icon,
                        testTag = entry.tag,
                        onClick = entry.onClick,
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(columns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
