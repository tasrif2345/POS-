package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.Accounting
import com.example.core.LocalStrings
import com.example.data.CashSessionEntity
import com.example.data.ExpenseEntity
import com.example.data.LiveCashSummary
import com.example.data.PartyEntity
import com.example.data.ProductEntity
import com.example.data.PurchaseDraftLine
import com.example.data.PurchaseEntity
import com.example.data.SaleEntity
import com.example.data.SaleItemEntity
import com.example.data.SalePaymentEntity
import com.example.ui.PosViewModel
import com.example.ui.components.CleanCard
import com.example.ui.components.DetailRow
import com.example.ui.components.EmptyState
import com.example.ui.components.SegmentedToggle
import com.example.ui.components.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubScreenScaffold(
    title: String,
    onBack: () -> Unit,
    fab: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit
) {
    BackHandler { onBack() }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = { fab?.invoke() },
        content = content
    )
}

@Composable
fun PurchasesScreen(
    vm: PosViewModel,
    purchases: List<PurchaseEntity>,
    suppliers: List<PartyEntity>,
    products: List<ProductEntity>,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val lang = s.language
    var showCreate by remember { mutableStateOf(false) }

    SubScreenScaffold(
        title = s.purchases,
        onBack = onBack,
        fab = {
            FloatingActionButton(
                onClick = { showCreate = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) { Icon(Icons.Outlined.Add, contentDescription = s.newPurchase) }
        }
    ) { padding ->
        if (purchases.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.ShoppingBag,
                title = s.purchases,
                actionLabel = s.newPurchase,
                onAction = { showCreate = true },
                modifier = Modifier.padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(purchases, key = { it.id }) { p ->
                    CleanCard {
                        Row(
                            Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("${p.invoiceNumber} • ${p.supplierNameSnapshot}", style = MaterialTheme.typography.titleSmall)
                                Text(Accounting.formatDateTime(p.createdAtUtc, lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(Accounting.formatMoney(p.totalPaisa, lang), fontWeight = FontWeight.Bold)
                                if (p.duePaisa > 0L) {
                                    StatusPill(
                                        "${s.due} ${Accounting.formatMoney(p.duePaisa, lang)}",
                                        MaterialTheme.colorScheme.tertiaryContainer,
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var selectedSupplierId by remember { mutableStateOf<String?>(null) }
        var supExpanded by remember { mutableStateOf(false) }
        var prodExpanded by remember { mutableStateOf(false) }
        var selectedProduct by remember { mutableStateOf(products.firstOrNull { !it.archived }) }
        var qtyText by remember { mutableStateOf("10") }
        var costText by remember(selectedProduct) {
            mutableStateOf(selectedProduct?.let { Accounting.paisaToInputString(it.costPaisa) }.orEmpty())
        }
        val draftLines = remember { mutableStateListOf<PurchaseDraftLine>() }
        var paidText by remember { mutableStateOf("") }
        var method by remember { mutableStateOf("CASH") }
        var err by remember { mutableStateOf<String?>(null) }
        val total = draftLines.sumOf { Accounting.calculateLineGrossPaisa(it.qtyMilli, it.unitCostPaisa) }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text(s.newPurchase) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box {
                        val supName = suppliers.firstOrNull { it.id == selectedSupplierId }?.name ?: "Cash Purchase"
                        OutlinedButton(onClick = { supExpanded = true }, modifier = Modifier.fillMaxWidth()) { Text(supName) }
                        DropdownMenu(expanded = supExpanded, onDismissRequest = { supExpanded = false }) {
                            DropdownMenuItem(text = { Text("Cash Purchase") }, onClick = { selectedSupplierId = null; supExpanded = false })
                            suppliers.forEach { sup ->
                                DropdownMenuItem(text = { Text(sup.name) }, onClick = { selectedSupplierId = sup.id; supExpanded = false })
                            }
                        }
                    }
                    Box {
                        OutlinedButton(onClick = { prodExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(selectedProduct?.name ?: "Select product")
                        }
                        DropdownMenu(expanded = prodExpanded, onDismissRequest = { prodExpanded = false }) {
                            products.filter { !it.archived }.forEach { prod ->
                                DropdownMenuItem(text = { Text(prod.name) }, onClick = { selectedProduct = prod; prodExpanded = false })
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text("Qty") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = costText, onValueChange = { costText = it }, label = { Text(s.costPrice) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                    OutlinedButton(onClick = {
                        val p = selectedProduct ?: return@OutlinedButton
                        val q = Accounting.parseQtyToMilli(qtyText) ?: 0L
                        val c = Accounting.parseMoneyToPaisa(costText) ?: 0L
                        if (q > 0L && c >= 0L) {
                            draftLines.add(PurchaseDraftLine(p.id, q, c))
                            paidText = Accounting.paisaToInputString(draftLines.sumOf { Accounting.calculateLineGrossPaisa(it.qtyMilli, it.unitCostPaisa) })
                        }
                    }) { Text("+ ${s.add}") }

                    draftLines.forEach { l ->
                        val pName = products.firstOrNull { it.id == l.productId }?.name ?: ""
                        DetailRow("$pName x${Accounting.milliToString(l.qtyMilli, lang)}", Accounting.formatMoney(Accounting.calculateLineGrossPaisa(l.qtyMilli, l.unitCostPaisa), lang))
                    }
                    HorizontalDivider()
                    DetailRow(s.total, Accounting.formatMoney(total, lang), bold = true)
                    OutlinedTextField(value = paidText, onValueChange = { paidText = it; err = null }, label = { Text(s.paid) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("CASH", "BANK", "BKASH", "NAGAD").forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                        }
                    }
                    if (err != null) Text(err.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            },
            dismissButton = { OutlinedButton(onClick = { showCreate = false }) { Text(s.cancel) } },
            confirmButton = {
                Button(onClick = {
                    val paid = Accounting.parseMoneyToPaisa(paidText) ?: 0L
                    vm.createPurchase(selectedSupplierId, draftLines.toList(), paid, method, "",
                        onSuccess = { showCreate = false; vm.emitMessage("Purchase saved") },
                        onError = { err = it })
                }, enabled = draftLines.isNotEmpty()) { Text(s.save) }
            }
        )
    }
}

@Composable
fun ExpensesScreen(
    vm: PosViewModel,
    expenses: List<ExpenseEntity>,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val lang = s.language
    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ExpenseEntity?>(null) }

    SubScreenScaffold(
        title = s.expenses,
        onBack = onBack,
        fab = {
            FloatingActionButton(
                onClick = { editing = null; showDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) { Icon(Icons.Outlined.Add, contentDescription = s.addExpense) }
        }
    ) { padding ->
        if (expenses.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.Payments,
                title = s.expenses,
                actionLabel = s.addExpense,
                onAction = { editing = null; showDialog = true },
                modifier = Modifier.padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(expenses, key = { it.id }) { e ->
                    CleanCard(onClick = { editing = e; showDialog = true }) {
                        Row(
                            Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(e.title, style = MaterialTheme.typography.titleMedium)
                                Text("${e.category} • ${e.paymentMethod} • ${Accounting.formatDate(e.createdAtUtc, lang)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(Accounting.formatMoney(e.amountPaisa, lang), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        val cats = listOf("RENT", "ELECTRICITY", "SALARY", "TRANSPORT", "MAINTENANCE", "OTHER")
        var cat by remember { mutableStateOf(editing?.category ?: "RENT") }
        var title by remember { mutableStateOf(editing?.title.orEmpty()) }
        var amount by remember { mutableStateOf(editing?.let { Accounting.paisaToInputString(it.amountPaisa) }.orEmpty()) }
        var method by remember { mutableStateOf(editing?.paymentMethod ?: "CASH") }
        var note by remember { mutableStateOf(editing?.note.orEmpty()) }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (editing == null) s.addExpense else s.edit) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        cats.forEach { c -> FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c) }) }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it; err = null }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amount, onValueChange = { amount = it; err = null }, label = { Text(s.amount) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CASH", "BKASH", "NAGAD", "BANK").forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                        }
                    }
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(s.note) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (err != null) Text(err.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            },
            dismissButton = { OutlinedButton(onClick = { showDialog = false }) { Text(s.cancel) } },
            confirmButton = {
                Button(onClick = {
                    val amt = Accounting.parseMoneyToPaisa(amount) ?: 0L
                    vm.saveExpense(editing?.id, cat, title, amt, method, note,
                        onSuccess = { showDialog = false },
                        onError = { err = it })
                }) { Text(s.save) }
            }
        )
    }
}

@Composable
fun DayClosingScreen(
    vm: PosViewModel,
    sessions: List<CashSessionEntity>,
    liveSummary: LiveCashSummary?,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val lang = s.language
    val openSession = remember(sessions) { sessions.firstOrNull { it.status == "OPEN" } }
    LaunchedEffect(openSession?.id) { vm.refreshLiveCashSummary() }

    var openingInput by remember { mutableStateOf("0") }
    var countedInput by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    SubScreenScaffold(title = s.dayClosing, onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                CleanCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (openSession == null) {
                            Text(s.openSession, style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = openingInput,
                                onValueChange = { openingInput = it; err = null },
                                label = { Text(s.openingCash) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(s.note) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            if (err != null) Text(err.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            Button(
                                onClick = {
                                    val openP = Accounting.parseMoneyToPaisa(openingInput) ?: 0L
                                    vm.openCashSession(openP, notes) { err = it }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) { Text(s.openSession) }
                        } else {
                            Text("Session Open • ${Accounting.formatDateTime(openSession.openedAtUtc, lang)}", style = MaterialTheme.typography.titleMedium)
                            val sum = liveSummary
                            DetailRow(s.openingCash, Accounting.formatMoney(openSession.openingCashPaisa, lang))
                            if (sum != null) {
                                DetailRow("+ Cash Sales", Accounting.formatMoney(sum.cashSalesPaisa, lang))
                                DetailRow("+ Collections", Accounting.formatMoney(sum.cashCollectionsPaisa, lang))
                                DetailRow("- Cash Expenses", Accounting.formatMoney(sum.cashExpensesPaisa, lang))
                                DetailRow("- Supplier Payments", Accounting.formatMoney(sum.cashSupplierPaymentsPaisa, lang))
                                HorizontalDivider()
                                DetailRow(s.expectedCash, Accounting.formatMoney(sum.expectedCashPaisa, lang), bold = true, valueColor = MaterialTheme.colorScheme.primary)
                                val counted = Accounting.parseMoneyToPaisa(countedInput)
                                if (counted != null && countedInput.isNotBlank()) {
                                    val diff = counted - sum.expectedCashPaisa
                                    DetailRow(
                                        s.difference,
                                        Accounting.formatMoney(diff, lang),
                                        bold = true,
                                        valueColor = if (diff == 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = countedInput,
                                onValueChange = { countedInput = it; err = null },
                                label = { Text(s.countedCash) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(s.note) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            if (err != null) Text(err.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            Button(
                                onClick = {
                                    val c = Accounting.parseMoneyToPaisa(countedInput)
                                    if (c == null) { err = "Enter counted cash"; return@Button }
                                    vm.closeCashSession(openSession, c, notes,
                                        onDone = { countedInput = ""; notes = ""; vm.emitMessage("Day closed") },
                                        onError = { err = it })
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) { Text(s.closeSession) }
                        }
                    }
                }
            }

            items(sessions.filter { it.status == "CLOSED" }, key = { it.id }) { closed ->
                CleanCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(Accounting.formatDateTime(closed.closedAtUtc ?: closed.openedAtUtc, lang), style = MaterialTheme.typography.titleSmall)
                        DetailRow(s.expectedCash, Accounting.formatMoney(closed.expectedCashPaisa, lang))
                        DetailRow(s.countedCash, Accounting.formatMoney(closed.countedCashPaisa, lang))
                        DetailRow(
                            s.difference,
                            Accounting.formatMoney(closed.differencePaisa, lang),
                            bold = true,
                            valueColor = if (closed.differencePaisa == 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ReportsScreen(
    sales: List<SaleEntity>,
    saleItems: List<SaleItemEntity>,
    salePayments: List<SalePaymentEntity>,
    expenses: List<ExpenseEntity>,
    products: List<ProductEntity>,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val lang = s.language
    var rangeIdx by remember { mutableStateOf(0) } // 0=Today, 1=7d, 2=30d, 3=All
    val cutoff = remember(rangeIdx) {
        when (rangeIdx) {
            0 -> Accounting.startOfTodayUtcMillis()
            1 -> Accounting.daysAgoUtcMillis(7)
            2 -> Accounting.daysAgoUtcMillis(30)
            else -> 0L
        }
    }
    val validSales = remember(sales, cutoff) {
        sales.filter { it.createdAtUtc >= cutoff && (it.status == "COMPLETED" || it.status == "PARTIAL_RETURN") }
    }
    val validSaleIds = remember(validSales) { validSales.map { it.id }.toSet() }
    val filteredExpenses = remember(expenses, cutoff) { expenses.filter { it.createdAtUtc >= cutoff } }

    val netSalesExTax = validSales.sumOf { (it.netSalesExTaxPaisa - it.returnedTotalPaisa).coerceAtLeast(0L) }
    val grandSales = validSales.sumOf { (it.grandTotalPaisa - it.returnedTotalPaisa).coerceAtLeast(0L) }
    val cogs = validSales.sumOf { it.cogsTotalPaisa }
    val grossProfit = netSalesExTax - cogs
    val expenseTotal = filteredExpenses.sumOf { it.amountPaisa }
    val netProfit = grossProfit - expenseTotal
    val stockValuation = remember(products) {
        products.filter { !it.archived }.sumOf { Accounting.calculateLineGrossPaisa(it.stockQtyMilli, it.costPaisa) }
    }

    val paymentTotals = remember(salePayments, validSaleIds) {
        salePayments.filter { it.saleId in validSaleIds }
            .groupBy { it.method }
            .mapValues { (_, list) -> list.sumOf { it.amountPaisa } }
            .entries.sortedByDescending { it.value }
    }

    val topProducts = remember(saleItems, validSaleIds) {
        saleItems.filter { it.saleId in validSaleIds }
            .groupBy { it.productNameSnapshot }
            .mapValues { (_, list) -> list.sumOf { it.lineTotalPaisa } }
            .entries.sortedByDescending { it.value }
            .take(5)
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    SubScreenScaffold(title = s.reports, onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SegmentedToggle(
                    options = listOf("Today", "7D", "30D", s.all),
                    selectedIndex = rangeIdx,
                    onSelect = { rangeIdx = it }
                )
            }
            item {
                CleanCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        DetailRow("Total Sales", Accounting.formatMoney(grandSales, lang), bold = true)
                        DetailRow("Net Sales (ex-tax)", Accounting.formatMoney(netSalesExTax, lang))
                        DetailRow("COGS", Accounting.formatMoney(cogs, lang))
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        DetailRow(s.grossProfit, Accounting.formatMoney(grossProfit, lang), bold = true, valueColor = MaterialTheme.colorScheme.primary)
                        DetailRow(s.expenses, "-${Accounting.formatMoney(expenseTotal, lang)}", valueColor = MaterialTheme.colorScheme.error)
                        DetailRow(
                            s.netProfit,
                            Accounting.formatMoney(netProfit, lang),
                            bold = true,
                            valueColor = if (netProfit >= 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        DetailRow(s.stockValuation, Accounting.formatMoney(stockValuation, lang))
                    }
                }
            }
            if (paymentTotals.isNotEmpty()) {
                item {
                    CleanCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(s.paymentBreakdown, style = MaterialTheme.typography.titleMedium)
                            val maxVal = paymentTotals.maxOf { it.value }.coerceAtLeast(1L)
                            paymentTotals.forEach { (method, amt) ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    DetailRow(method, Accounting.formatMoney(amt, lang))
                                    val fraction = (amt.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                                    Canvas(modifier = Modifier.fillMaxWidth().height(8.dp)) {
                                        drawRoundRect(trackColor, Offset.Zero, size, CornerRadius(8f, 8f))
                                        drawRoundRect(primaryColor, Offset.Zero, Size(size.width * fraction, size.height), CornerRadius(8f, 8f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (topProducts.isNotEmpty()) {
                item {
                    CleanCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(s.topProducts, style = MaterialTheme.typography.titleMedium)
                            topProducts.forEach { (name, amt) ->
                                DetailRow(name, Accounting.formatMoney(amt, lang))
                            }
                        }
                    }
                }
            }
        }
    }
}
