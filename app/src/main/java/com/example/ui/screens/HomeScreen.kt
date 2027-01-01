package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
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
import com.example.ui.components.QuickTileButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TopBarActionCircle
import com.example.ui.theme.AmberContainerDark
import com.example.ui.theme.AmberContainerLight
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.SuccessContainerDark
import com.example.ui.theme.SuccessContainerLight
import com.example.ui.theme.SuccessGreen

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
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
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
        sales.filter { it.status != "HELD" }.take(6)
    }
    val backupStale = remember(settings.lastExternalBackupUtc) {
        val last = settings.lastExternalBackupUtc ?: return@remember true
        (System.currentTimeMillis() - last) > 7L * 86_400_000L
    }

    val successBg = if (isDark) SuccessContainerDark else SuccessContainerLight
    val successFg = if (isDark) Color(0xFF4ADE80) else SuccessGreen
    val amberBg = if (isDark) AmberContainerDark else AmberContainerLight
    val amberFg = if (isDark) Color(0xFFFBBF24) else AmberWarning

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Apple-inspired Dashboard Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.size(46.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_loos_pos_logo),
                        contentDescription = s.appName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = settings.shopName.ifBlank { s.appName },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        StatusPill(
                            text = s.offlineBadge,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                TopBarActionCircle(
                    icon = Icons.Outlined.Lock,
                    contentDescription = s.lockApp,
                    onClick = { vm.lockSession() },
                    modifier = Modifier.testTag("home_lock_button")
                )
            }
        }

        // Actionable Backup Reminder Card (Owner only)
        if (canBackup && backupStale) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = amberBg,
                    border = BorderStroke(1.dp, amberFg.copy(alpha = 0.22f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(amberFg.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudUpload,
                                    contentDescription = null,
                                    tint = amberFg,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = s.backupReminderTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = s.backupReminder,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = { onNavigateMore(MoreRoute.BACKUP) },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("home_backup_action")
                            ) {
                                Text(s.takeBackupNow, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 2x2 Primary KPI Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricCard(
                    title = s.todaySales,
                    value = Accounting.formatMoney(todaySalesTotal, lang),
                    icon = Icons.Outlined.PointOfSale,
                    accentColor = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTab(MainTab.SALES) }
                )
                if (canSeeProfit) {
                    MetricCard(
                        title = s.netProfit,
                        value = Accounting.formatMoney(todayNetProfit, lang),
                        icon = Icons.Outlined.TrendingUp,
                        accentColor = if (todayNetProfit >= 0L) successFg else MaterialTheme.colorScheme.error,
                        containerColor = if (todayNetProfit >= 0L) successBg else MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateMore(MoreRoute.REPORTS) }
                    )
                } else {
                    MetricCard(
                        title = s.receivableDue,
                        value = Accounting.formatMoney(receivableDue, lang),
                        icon = Icons.Outlined.AccountBalanceWallet,
                        accentColor = amberFg,
                        containerColor = amberBg,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(MainTab.LEDGER) }
                    )
                }
            }
        }

        if (settings.featureExpenses || canSeeProfit) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (settings.featureExpenses) {
                        MetricCard(
                            title = s.todayExpense,
                            value = Accounting.formatMoney(todayExpenseTotal, lang),
                            icon = Icons.Outlined.Payments,
                            accentColor = MaterialTheme.colorScheme.error,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigateMore(MoreRoute.EXPENSES) }
                        )
                    }
                    if (canSeeProfit) {
                        MetricCard(
                            title = s.receivableDue,
                            value = Accounting.formatMoney(receivableDue, lang),
                            subtitle = if (payableDue > 0L) "${s.payableDue}: ${Accounting.formatMoney(payableDue, lang)}" else null,
                            icon = Icons.Outlined.AccountBalanceWallet,
                            accentColor = amberFg,
                            containerColor = amberBg,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigateTab(MainTab.LEDGER) }
                        )
                    }
                }
            }
        }

        // Quick Actions Grid (3 clean rounded white tiles with slate-blue icons)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickTileButton(
                    label = s.quickNewSale,
                    icon = Icons.Outlined.PointOfSale,
                    testTag = "quick_new_sale",
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTab(MainTab.SALES) }
                )
                if (vm.can(PosPermission.PURCHASES_AND_STOCK_ADJUST)) {
                    QuickTileButton(
                        label = s.quickAddProduct,
                        icon = Icons.Outlined.AddBox,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(MainTab.PRODUCTS) }
                    )
                }
                QuickTileButton(
                    label = s.quickDayClose,
                    icon = Icons.Outlined.ReceiptLong,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateMore(MoreRoute.DAY_CLOSING) }
                )
            }
        }

        // Low stock alerts (compact grouped card)
        if (lowStockProducts.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "${s.lowStockAlerts} (${Accounting.localizeDigits(lowStockProducts.size.toString(), lang)})",
                    actionText = s.seeAll,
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
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(amberBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Outlined.WarningAmber,
                                            contentDescription = null,
                                            tint = amberFg,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = prod.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                StatusPill(
                                    text = "${Accounting.milliToString(prod.stockQtyMilli, lang)} / ${Accounting.milliToString(prod.minStockMilli, lang)}",
                                    containerColor = amberBg,
                                    contentColor = amberFg
                                )
                            }
                            if (idx < minOf(lowStockProducts.size, 4) - 1) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions Header
        item {
            SectionHeader(
                title = s.recentTransactions,
                actionText = s.seeAll,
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
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sale.invoiceNumber,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${sale.customerNameSnapshot} • ${Accounting.formatDateTime(sale.createdAtUtc, lang)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Accounting.formatMoney(sale.grandTotalPaisa, lang),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(3.dp))
                            when {
                                sale.status == "VOIDED" || sale.status == "RETURNED" -> StatusPill(
                                    text = sale.status,
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                                sale.duePaisa > 0L -> StatusPill(
                                    text = "${s.due} ${Accounting.formatMoney(sale.duePaisa, lang)}",
                                    containerColor = amberBg,
                                    contentColor = amberFg
                                )
                                else -> StatusPill(
                                    text = s.paidStatus,
                                    containerColor = successBg,
                                    contentColor = successFg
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
