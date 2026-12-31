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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.Accounting
import com.example.core.LocalStrings
import com.example.core.PosPermission
import com.example.data.BusinessSettingsEntity
import com.example.data.ExpenseEntity
import com.example.data.PartyEntity
import com.example.data.ProductEntity
import com.example.data.SaleEntity
import com.example.ui.MainTab
import com.example.ui.MoreRoute
import com.example.ui.PosViewModel
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyState
import com.example.ui.components.MetricCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill

@Composable
fun HomeScreen(
    vm: PosViewModel,
    settings: BusinessSettingsEntity,
    sales: List<SaleEntity>,
    expenses: List<ExpenseEntity>,
    parties: List<PartyEntity>,
    products: List<ProductEntity>,
    onNavigateTab: (MainTab) -> Unit,
    onNavigateMore: (MoreRoute) -> Unit,
    onOpenInvoice: (String) -> Unit
) {
    val s = LocalStrings.current
    val lang = s.language
    val canSeeProfit = vm.can(PosPermission.VIEW_COST_AND_PROFIT)
    val canBackup = vm.can(PosPermission.MANAGE_USERS_SETTINGS_BACKUP)
    val startOfDay = remember { Accounting.startOfTodayUtcMillis() }

    val validTodaySales = remember(sales, startOfDay) {
        sales.filter { it.createdAtUtc >= startOfDay && (it.status == "COMPLETED" || it.status == "PARTIAL_RETURN") }
    }
    val todaySalesTotal = remember(validTodaySales) {
        validTodaySales.sumOf { (it.grandTotalPaisa - it.returnedTotalPaisa).coerceAtLeast(0L) }
    }
    val todayGrossProfit = remember(validTodaySales) {
        validTodaySales.sumOf { (it.netSalesExTaxPaisa - it.returnedTotalPaisa - it.cogsTotalPaisa) }
    }
    val todayExpenseTotal = remember(expenses, startOfDay) {
        expenses.filter { it.createdAtUtc >= startOfDay }.sumOf { it.amountPaisa }
    }
    val todayNetProfit = todayGrossProfit - todayExpenseTotal
    val receivableDue = remember(parties) {
        parties.filter { it.type == "CUSTOMER" }.sumOf { it.balancePaisa }
    }
    val payableDue = remember(parties) {
        parties.filter { it.type == "SUPPLIER" }.sumOf { it.balancePaisa }
    }
    val lowStockProducts = remember(products) {
        products.filter { !it.archived && it.minStockMilli > 0L && it.stockQtyMilli <= it.minStockMilli }
    }
    val recentSales = remember(sales) {
        sales.filter { it.status != "HELD" }.take(8)
    }
    val backupStale = remember(settings.lastExternalBackupUtc) {
        val last = settings.lastExternalBackupUtc ?: return@remember true
        (System.currentTimeMillis() - last) > 7L * 86_400_000L
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Minimalist Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = settings.shopName.ifBlank { s.appName },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${vm.currentUser.value?.name.orEmpty()} • ${vm.currentUser.value?.role.orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        StatusPill(
                            text = s.offlineBadge,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                IconButton(
                    onClick = { vm.lockSession() },
                    modifier = Modifier.testTag("home_lock_button")
                ) {
                    Icon(Icons.Outlined.Lock, contentDescription = s.lockApp)
                }
            }
        }

        // External backup reminder banner (Owner only)
        if (canBackup && backupStale) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onNavigateMore(MoreRoute.BACKUP) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Backup,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = s.backupReminder,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Primary KPI Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    title = s.todaySales,
                    value = Accounting.formatMoney(todaySalesTotal, lang),
                    subtitle = "${Accounting.localizeDigits(validTodaySales.size.toString(), lang)} bills",
                    icon = Icons.Outlined.PointOfSale,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTab(MainTab.SALES) }
                )
                if (canSeeProfit) {
                    MetricCard(
                        title = s.netProfit,
                        value = Accounting.formatMoney(todayNetProfit, lang),
                        subtitle = "${s.grossProfit}: ${Accounting.formatMoney(todayGrossProfit, lang)}",
                        icon = Icons.Outlined.TrendingUp,
                        accentColor = if (todayNetProfit >= 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        containerColor = if (todayNetProfit >= 0L) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateMore(MoreRoute.REPORTS) }
                    )
                } else {
                    MetricCard(
                        title = s.receivableDue,
                        value = Accounting.formatMoney(receivableDue, lang),
                        icon = Icons.Outlined.AccountBalanceWallet,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(MainTab.LEDGER) }
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (settings.featureExpenses) {
                    MetricCard(
                        title = s.todayExpense,
                        value = Accounting.formatMoney(todayExpenseTotal, lang),
                        icon = Icons.Outlined.Payments,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateMore(MoreRoute.EXPENSES) }
                    )
                }
                if (canSeeProfit) {
                    MetricCard(
                        title = s.receivableDue,
                        value = Accounting.formatMoney(receivableDue, lang),
                        subtitle = "${s.payableDue}: ${Accounting.formatMoney(payableDue, lang)}",
                        icon = Icons.Outlined.AccountBalanceWallet,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(MainTab.LEDGER) }
                    )
                }
            }
        }

        // Quick Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    label = s.quickNewSale,
                    icon = Icons.Outlined.PointOfSale,
                    primary = true,
                    modifier = Modifier.weight(1f).testTag("quick_new_sale"),
                    onClick = { onNavigateTab(MainTab.SALES) }
                )
                if (vm.can(PosPermission.PURCHASES_AND_STOCK_ADJUST)) {
                    QuickActionTile(
                        label = s.quickAddProduct,
                        icon = Icons.Outlined.AddBox,
                        primary = false,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(MainTab.PRODUCTS) }
                    )
                }
                QuickActionTile(
                    label = s.quickDayClose,
                    icon = Icons.Outlined.ReceiptLong,
                    primary = false,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateMore(MoreRoute.DAY_CLOSING) }
                )
            }
        }

        // Low stock alerts
        if (lowStockProducts.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "${s.lowStockAlerts} (${Accounting.localizeDigits(lowStockProducts.size.toString(), lang)})",
                    actionText = s.tabProducts,
                    onAction = { onNavigateTab(MainTab.PRODUCTS) }
                )
                CleanCard {
                    Column {
                        lowStockProducts.take(4).forEachIndexed { idx, prod ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigateTab(MainTab.PRODUCTS) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Outlined.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = prod.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                StatusPill(
                                    text = "${Accounting.milliToString(prod.stockQtyMilli, lang)} / ${Accounting.milliToString(prod.minStockMilli, lang)}",
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            if (idx < minOf(lowStockProducts.size, 4) - 1) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions
        item {
            SectionHeader(
                title = s.recentTransactions,
                actionText = s.tabSales,
                onAction = { onNavigateTab(MainTab.SALES) }
            )
        }

        if (recentSales.isEmpty()) {
            item {
                CleanCard {
                    EmptyState(
                        icon = Icons.Outlined.ReceiptLong,
                        title = s.noTransactionsYet,
                        actionLabel = s.quickNewSale,
                        onAction = { onNavigateTab(MainTab.SALES) }
                    )
                }
            }
        } else {
            items(recentSales, key = { it.id }) { sale ->
                CleanCard(onClick = { onOpenInvoice(sale.id) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${sale.invoiceNumber} • ${sale.customerNameSnapshot}",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = Accounting.formatDateTime(sale.createdAtUtc, lang),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Accounting.formatMoney(sale.grandTotalPaisa, lang),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (sale.status == "VOIDED" || sale.status == "RETURNED") {
                                StatusPill(
                                    text = sale.status,
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            } else if (sale.duePaisa > 0L) {
                                StatusPill(
                                    text = "${s.due} ${Accounting.formatMoney(sale.duePaisa, lang)}",
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    primary: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(68.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (primary) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
