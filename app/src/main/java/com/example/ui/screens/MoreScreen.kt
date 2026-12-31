package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalStrings
import com.example.core.PosPermission
import com.example.data.BusinessSettingsEntity
import com.example.ui.MoreRoute
import com.example.ui.PosViewModel
import com.example.ui.components.CleanCard

private data class MoreMenuEntry(
    val route: MoreRoute,
    val label: String,
    val icon: ImageVector,
    val tag: String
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
        if (canPurchase) add(MoreMenuEntry(MoreRoute.PURCHASES, s.purchases, Icons.Outlined.ShoppingBag, "more_purchases"))
        if (canExpense) add(MoreMenuEntry(MoreRoute.EXPENSES, s.expenses, Icons.Outlined.Payments, "more_expenses"))
        add(MoreMenuEntry(MoreRoute.DAY_CLOSING, s.dayClosing, Icons.Outlined.ReceiptLong, "more_day_closing"))
        if (canSeeProfit) add(MoreMenuEntry(MoreRoute.REPORTS, s.reports, Icons.Outlined.Assessment, "more_reports"))
    }

    val adminEntries = buildList {
        add(MoreMenuEntry(MoreRoute.PRINTER, s.printerAndInvoice, Icons.Outlined.Print, "more_printer"))
        if (isOwner) {
            add(MoreMenuEntry(MoreRoute.USERS, s.usersAndRoles, Icons.Outlined.ManageAccounts, "more_users"))
            add(MoreMenuEntry(MoreRoute.BACKUP, s.backupAndRestore, Icons.Outlined.Backup, "more_backup"))
            add(MoreMenuEntry(MoreRoute.SETTINGS, s.settings, Icons.Outlined.Settings, "more_settings"))
            add(MoreMenuEntry(MoreRoute.AUDIT_LOG, s.auditLog, Icons.Outlined.HistoryEdu, "more_audit"))
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(s.tabMore, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "${vm.currentUser.value?.name.orEmpty()} (${vm.currentUser.value?.role.orEmpty()})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            CleanCard {
                Column {
                    opsEntries.forEachIndexed { idx, entry ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        MenuRow(icon = entry.icon, label = entry.label, tag = entry.tag) {
                            onSelectRoute(entry.route)
                        }
                    }
                }
            }
        }

        item {
            CleanCard {
                Column {
                    adminEntries.forEachIndexed { idx, entry ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        MenuRow(icon = entry.icon, label = entry.label, tag = entry.tag) {
                            onSelectRoute(entry.route)
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = { vm.lockSession() },
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("more_lock_button")
            ) {
                Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(s.lockApp)
            }
        }
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
