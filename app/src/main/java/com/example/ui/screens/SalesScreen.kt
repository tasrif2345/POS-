package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.Accounting
import com.example.core.AppLanguage
import com.example.core.DiscountType
import com.example.core.ExportUtils
import com.example.core.LocalStrings
import com.example.core.PosPermission
import com.example.data.BusinessSettingsEntity
import com.example.data.CategoryEntity
import com.example.data.PartyEntity
import com.example.data.PaymentAllocation
import com.example.data.ProductEntity
import com.example.data.SaleDetailBundle
import com.example.data.SaleEntity
import com.example.data.UnitEntity
import com.example.ui.CartItemState
import com.example.ui.PosViewModel
import com.example.ui.components.ApprovalPinDialog
import com.example.ui.components.CleanCard
import com.example.ui.components.DetailRow
import com.example.ui.components.EmptyState
import com.example.ui.components.PosSearchField
import com.example.ui.components.SegmentedToggle
import com.example.ui.components.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesScreen(
    vm: PosViewModel,
    settings: BusinessSettingsEntity,
    products: List<ProductEntity>,
    categories: List<CategoryEntity>,
    units: List<UnitEntity>,
    parties: List<PartyEntity>,
    sales: List<SaleEntity>,
    cartItems: List<CartItemState>,
    selectedCustomerId: String?,
    wholesaleMode: Boolean,
    billDiscountType: DiscountType,
    billDiscountValue: Long
) {
    val s = LocalStrings.current
    val lang = s.language
    var modeTab by remember { mutableStateOf(0) } // 0 = Billing, 1 = History, 2 = Held
    var search by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }

    var showCartSheet by remember { mutableStateOf(false) }
    var showPaymentSheet by remember { mutableStateOf(false) }
    var showApprovalForSale by remember { mutableStateOf(false) }
    var pendingPayments by remember { mutableStateOf<List<PaymentAllocation>>(emptyList()) }
    var pendingSaleNote by remember { mutableStateOf("") }
    var showBarcodeDialog by remember { mutableStateOf(false) }

    val unitsMap = remember(units) { units.associateBy { it.id } }
    val customers = remember(parties) { parties.filter { it.type == "CUSTOMER" } }
    val activeProducts = remember(products) { products.filter { !it.archived } }
    val filteredProducts = remember(activeProducts, search, selectedCategoryId) {
        val q = Accounting.normalizeDigits(search).lowercase()
        activeProducts.filter { p ->
            (selectedCategoryId == null || p.categoryId == selectedCategoryId) &&
                (q.isEmpty() || p.name.lowercase().contains(q) || p.sku.lowercase().contains(q) ||
                    p.barcode.lowercase().contains(q) || p.secondaryBarcode.lowercase().contains(q))
        }
    }
    val heldSales = remember(sales) { sales.filter { it.status == "HELD" } }
    val historySales = remember(sales) { sales.filter { it.status != "HELD" } }
    val totals = vm.currentBillTotals()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SegmentedToggle(
                options = buildList {
                    add(s.tabSales)
                    add(s.salesHistory)
                    if (settings.featureHoldBills) add("${s.heldBills} (${heldSales.size})")
                },
                selectedIndex = modeTab.coerceAtMost(if (settings.featureHoldBills) 2 else 1),
                onSelect = { modeTab = it }
            )
            if (modeTab == 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PosSearchField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = s.searchOrBarcode,
                        trailingIcon = if (settings.featureBarcodeScan) Icons.Outlined.QrCodeScanner else null,
                        trailingContentDesc = s.barcode,
                        onTrailingClick = { showBarcodeDialog = true },
                        onSearchSubmit = {
                            val code = search.trim()
                            if (code.isNotEmpty()) {
                                vm.addByBarcode(code) { vm.emitMessage(s.barcodeNotFound) }
                                search = ""
                            }
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "sales_search"
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (settings.featureWholesalePrice) {
                        FilterChip(
                            selected = wholesaleMode,
                            onClick = { vm.setWholesaleMode(!wholesaleMode) },
                            label = { Text(if (wholesaleMode) s.wholesaleMode else s.retailMode) }
                        )
                    }
                    FilterChip(
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null },
                        label = { Text(s.all) }
                    )
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id },
                            label = { Text(if (lang == AppLanguage.BN) cat.nameBn else cat.nameEn) }
                        )
                    }
                }
            }
        }

        when (modeTab) {
            0 -> {
                Box(modifier = Modifier.weight(1f)) {
                    if (filteredProducts.isEmpty()) {
                        EmptyState(icon = Icons.Outlined.ShoppingCart, title = s.noProductsYet)
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 2.dp,
                                bottom = if (cartItems.isNotEmpty()) 90.dp else 16.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredProducts, key = { it.id }) { prod ->
                                val unitCode = unitsMap[prod.unitId]?.code ?: "pcs"
                                val price = if (wholesaleMode && prod.wholesalePricePaisa > 0L) prod.wholesalePricePaisa else prod.retailPricePaisa
                                val inCart = cartItems.firstOrNull { it.product.id == prod.id }
                                CleanCard(onClick = { vm.addProductToCart(prod, unitCode) }) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(prod.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${s.currentStock}: ${Accounting.milliToString(prod.stockQtyMilli, lang)} $unitCode",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (prod.stockQtyMilli <= prod.minStockMilli) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            if (inCart != null) {
                                                StatusPill(
                                                    text = "x${Accounting.milliToString(inCart.qtyMilli, lang)}",
                                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                            Text(
                                                Accounting.formatMoney(price, lang),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Sticky minimalist Cart Bar
                    if (cartItems.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .clickable { showCartSheet = true }
                                .testTag("sales_cart_bar"),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 4.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Outlined.ShoppingCart, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                                    Text(
                                        "${s.cart} (${Accounting.localizeDigits(cartItems.size.toString(), lang)})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                                Text(
                                    Accounting.formatMoney(totals.grandTotalPaisa, lang),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }
            1 -> {
                if (historySales.isEmpty()) {
                    EmptyState(icon = Icons.Outlined.ReceiptLong, title = s.noTransactionsYet)
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(historySales, key = { it.id }) { sale ->
                            CleanCard(onClick = { vm.openSaleInvoice(sale.id) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${sale.invoiceNumber} • ${sale.customerNameSnapshot}", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            Accounting.formatDateTime(sale.createdAtUtc, lang),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            Accounting.formatMoney(sale.grandTotalPaisa, lang),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val isWarn = sale.status != "COMPLETED" || sale.duePaisa > 0L
                                        if (isWarn) {
                                            StatusPill(
                                                text = if (sale.status != "COMPLETED") sale.status else "${s.due} ${Accounting.formatMoney(sale.duePaisa, lang)}",
                                                containerColor = if (sale.status == "VOIDED" || sale.status == "RETURNED") MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                                                contentColor = if (sale.status == "VOIDED" || sale.status == "RETURNED") MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                if (heldSales.isEmpty()) {
                    EmptyState(icon = Icons.Outlined.PauseCircle, title = s.heldBills)
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(heldSales, key = { it.id }) { sale ->
                            CleanCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${sale.invoiceNumber} • ${sale.customerNameSnapshot}", style = MaterialTheme.typography.titleSmall)
                                        Text(Accounting.formatMoney(sale.grandTotalPaisa, lang), fontWeight = FontWeight.Bold)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        IconButton(onClick = { vm.deleteHeldSale(sale.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = s.delete)
                                        }
                                        Button(onClick = { vm.resumeHeldSale(sale.id) }) {
                                            Text(s.resume)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBarcodeDialog) {
        var codeInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBarcodeDialog = false },
            title = { Text(s.barcode) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter or scan with a Bluetooth HID scanner (EAN-13, EAN-8, UPC, Code 128, QR).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it },
                        label = { Text(s.barcode) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = { OutlinedButton(onClick = { showBarcodeDialog = false }) { Text(s.cancel) } },
            confirmButton = {
                Button(onClick = {
                    val trimmed = codeInput.trim()
                    if (trimmed.isNotEmpty()) {
                        vm.addByBarcode(trimmed) { vm.emitMessage(s.barcodeNotFound) }
                        showBarcodeDialog = false
                    }
                }) { Text(s.add) }
            }
        )
    }

    if (showCartSheet) {
        CartBottomSheet(
            cartItems = cartItems,
            customers = customers,
            selectedCustomerId = selectedCustomerId,
            billDiscountType = billDiscountType,
            billDiscountValue = billDiscountValue,
            totals = totals,
            holdEnabled = settings.featureHoldBills,
            onDismiss = { showCartSheet = false },
            onQtyChange = vm::updateCartItemQty,
            onItemDiscount = vm::updateCartItemDiscount,
            onCustomerSelect = vm::setSelectedCustomer,
            onBillDiscount = vm::setBillDiscount,
            onClear = { vm.clearCart(); showCartSheet = false },
            onHold = { vm.holdCurrentCart(); showCartSheet = false },
            onCheckout = { showCartSheet = false; showPaymentSheet = true }
        )
    }

    if (showPaymentSheet) {
        PaymentSheet(
            grandTotalPaisa = totals.grandTotalPaisa,
            splitEnabled = settings.featureSplitPayments,
            hasCustomerSelected = selectedCustomerId != null,
            onDismiss = { showPaymentSheet = false },
            onComplete = { payments, note, onErr ->
                pendingPayments = payments
                pendingSaleNote = note
                vm.checkoutSale(
                    payments = payments,
                    notes = note,
                    onRequireApproval = { showPaymentSheet = false; showApprovalForSale = true },
                    onSuccess = { showPaymentSheet = false },
                    onError = onErr
                )
            }
        )
    }

    if (showApprovalForSale) {
        ApprovalPinDialog(
            title = s.managerApprovalRequired,
            subtitle = "Cashier discount exceeds configured limit.",
            onDismiss = { showApprovalForSale = false },
            onApprove = { pin ->
                vm.checkoutSale(
                    payments = pendingPayments,
                    notes = pendingSaleNote,
                    approverPin = pin,
                    onRequireApproval = {},
                    onSuccess = { showApprovalForSale = false },
                    onError = { vm.emitMessage(it) }
                )
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CartBottomSheet(
    cartItems: List<CartItemState>,
    customers: List<PartyEntity>,
    selectedCustomerId: String?,
    billDiscountType: DiscountType,
    billDiscountValue: Long,
    totals: Accounting.BillTotals,
    holdEnabled: Boolean,
    onDismiss: () -> Unit,
    onQtyChange: (String, Long) -> Unit,
    onItemDiscount: (String, DiscountType, Long) -> Unit,
    onCustomerSelect: (String?) -> Unit,
    onBillDiscount: (DiscountType, Long) -> Unit,
    onClear: () -> Unit,
    onHold: () -> Unit,
    onCheckout: () -> Unit
) {
    val s = LocalStrings.current
    val lang = s.language
    var custExpanded by remember { mutableStateOf(false) }
    var billDiscText by remember(billDiscountValue, billDiscountType) {
        mutableStateOf(
            if (billDiscountValue == 0L) ""
            else if (billDiscountType == DiscountType.FIXED) Accounting.paisaToInputString(billDiscountValue)
            else (billDiscountValue / 100L).toString()
        )
    }
    var discMode by remember(billDiscountType) { mutableStateOf(if (billDiscountType == DiscountType.PERCENT) 1 else 0) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(s.cart, style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onClear) { Text(s.clear, color = MaterialTheme.colorScheme.error) }
            }

            // Customer picker
            Box(modifier = Modifier.fillMaxWidth()) {
                val custLabel = customers.firstOrNull { it.id == selectedCustomerId }?.name ?: s.walkInCustomer
                OutlinedButton(onClick = { custExpanded = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("${s.selectCustomer}: $custLabel")
                }
                DropdownMenu(expanded = custExpanded, onDismissRequest = { custExpanded = false }) {
                    DropdownMenuItem(text = { Text(s.walkInCustomer) }, onClick = { onCustomerSelect(null); custExpanded = false })
                    customers.forEach { c ->
                        DropdownMenuItem(
                            text = { Text("${c.name} (${Accounting.formatMoney(c.balancePaisa, lang)})") },
                            onClick = { onCustomerSelect(c.id); custExpanded = false }
                        )
                    }
                }
            }

            cartItems.forEach { item ->
                CleanCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.product.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${Accounting.formatMoney(item.unitPricePaisa, lang)} / ${item.unitCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onQtyChange(item.product.id, item.qtyMilli - 1000L) }) {
                                Icon(Icons.Outlined.Remove, contentDescription = "Decrease", modifier = Modifier.size(18.dp))
                            }
                            Text(Accounting.milliToString(item.qtyMilli, lang), fontWeight = FontWeight.Bold)
                            IconButton(onClick = { onQtyChange(item.product.id, item.qtyMilli + 1000L) }) {
                                Icon(Icons.Outlined.Add, contentDescription = "Increase", modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(Accounting.formatMoney(item.lineNetPaisa, lang), fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Bill discount row
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = billDiscText,
                    onValueChange = { txt ->
                        billDiscText = txt
                        val type = if (discMode == 1) DiscountType.PERCENT else DiscountType.FIXED
                        val v = if (discMode == 1) (Accounting.parsePercentToBps(txt) ?: 0).toLong() else (Accounting.parseMoneyToPaisa(txt) ?: 0L)
                        onBillDiscount(type, v)
                    },
                    label = { Text(s.billDiscount) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                FilterChip(selected = discMode == 0, onClick = {
                    discMode = 0
                    onBillDiscount(DiscountType.FIXED, Accounting.parseMoneyToPaisa(billDiscText) ?: 0L)
                }, label = { Text("৳") })
                FilterChip(selected = discMode == 1, onClick = {
                    discMode = 1
                    onBillDiscount(DiscountType.PERCENT, (Accounting.parsePercentToBps(billDiscText) ?: 0).toLong())
                }, label = { Text("%") })
            }

            HorizontalDivider()
            DetailRow(s.subtotal, Accounting.formatMoney(totals.subtotalPaisa, lang))
            val totalDisc = totals.itemDiscountTotalPaisa + totals.billDiscountPaisa
            if (totalDisc > 0L) DetailRow(s.discount, "-${Accounting.formatMoney(totalDisc, lang)}", valueColor = MaterialTheme.colorScheme.error)
            if (totals.taxPaisa > 0L) DetailRow(s.tax, Accounting.formatMoney(totals.taxPaisa, lang))
            if (totals.roundingPaisa != 0L) DetailRow(s.rounding, Accounting.formatMoney(totals.roundingPaisa, lang))
            DetailRow(s.grandTotal, Accounting.formatMoney(totals.grandTotalPaisa, lang), bold = true, valueColor = MaterialTheme.colorScheme.primary)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (holdEnabled) {
                    OutlinedButton(onClick = onHold, modifier = Modifier.weight(1f).height(50.dp)) {
                        Text(s.holdBill)
                    }
                }
                Button(onClick = onCheckout, modifier = Modifier.weight(1.4f).height(50.dp).testTag("cart_checkout_button")) {
                    Text(s.checkout)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentSheet(
    grandTotalPaisa: Long,
    splitEnabled: Boolean,
    hasCustomerSelected: Boolean,
    onDismiss: () -> Unit,
    onComplete: (List<PaymentAllocation>, String, (String) -> Unit) -> Unit
) {
    val s = LocalStrings.current
    val lang = s.language
    val methods = listOf("CASH", "BKASH", "NAGAD", "ROCKET", "CARD", "BANK")
    var primaryMethod by remember { mutableStateOf("CASH") }
    var primaryText by remember { mutableStateOf(Accounting.paisaToInputString(grandTotalPaisa)) }
    var splitEnabledNow by remember { mutableStateOf(false) }
    var secondMethod by remember { mutableStateOf("BKASH") }
    var secondText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val p1 = Accounting.parseMoneyToPaisa(primaryText) ?: 0L
    val p2 = if (splitEnabledNow) (Accounting.parseMoneyToPaisa(secondText) ?: 0L) else 0L
    val received = p1 + p2
    val diff = received - grandTotalPaisa

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(s.paymentTitle, style = MaterialTheme.typography.titleLarge)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(s.grandTotal, style = MaterialTheme.typography.titleMedium)
                    Text(Accounting.formatMoney(grandTotalPaisa, lang), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                methods.forEach { m ->
                    FilterChip(selected = primaryMethod == m, onClick = { primaryMethod = m }, label = { Text(m) })
                }
            }
            OutlinedTextField(
                value = primaryText,
                onValueChange = { primaryText = it; errorMsg = null },
                label = { Text("$primaryMethod ${s.amount}") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().testTag("payment_primary_amount")
            )

            if (splitEnabled) {
                TextButton(onClick = { splitEnabledNow = !splitEnabledNow }) {
                    Text(if (splitEnabledNow) "- Remove split payment" else "+ ${s.addPaymentMethod}")
                }
            }
            if (splitEnabledNow) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    methods.forEach { m ->
                        FilterChip(selected = secondMethod == m, onClick = { secondMethod = m }, label = { Text(m) })
                    }
                }
                OutlinedTextField(
                    value = secondText,
                    onValueChange = { secondText = it; errorMsg = null },
                    label = { Text("$secondMethod ${s.amount}") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("${s.note} (${s.optional})") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (diff >= 0L) {
                DetailRow(s.changeReturn, Accounting.formatMoney(diff, lang), bold = true, valueColor = MaterialTheme.colorScheme.primary)
            } else {
                DetailRow(
                    s.dueBalance,
                    Accounting.formatMoney(-diff, lang),
                    bold = true,
                    valueColor = MaterialTheme.colorScheme.error
                )
                if (!hasCustomerSelected) {
                    Text(
                        "Select a saved customer to record a due balance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (errorMsg != null) {
                Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = {
                    val allocs = buildList {
                        if (p1 > 0L) add(PaymentAllocation(primaryMethod, p1))
                        if (splitEnabledNow && p2 > 0L) add(PaymentAllocation(secondMethod, p2))
                    }
                    onComplete(allocs, note) { errorMsg = it }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("complete_sale_button")
            ) {
                Text(s.completeSale, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun InvoiceDetailDialog(
    vm: PosViewModel,
    settings: BusinessSettingsEntity,
    bundle: SaleDetailBundle,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val lang = s.language
    val context = LocalContext.current
    val sale = bundle.sale
    var showThermalPreview by remember { mutableStateOf(false) }
    var showVoidDialog by remember { mutableStateOf(false) }
    var showReturnDialog by remember { mutableStateOf(false) }
    var approvalRequest by remember { mutableStateOf<Pair<String, (String) -> Unit>?>(null) }
    val canVoidReturnDirectly = vm.can(PosPermission.RETURN_OR_VOID)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(sale.invoiceNumber, style = MaterialTheme.typography.titleLarge)
                StatusPill(
                    text = sale.status,
                    containerColor = if (sale.status == "COMPLETED") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                    contentColor = if (sale.status == "COMPLETED") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "${sale.customerNameSnapshot} • ${Accounting.formatDateTime(sale.createdAtUtc, lang)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (showThermalPreview) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = ExportUtils.buildThermalReceiptText(
                                settings, sale, bundle.items, bundle.payments, sale.customerNameSnapshot, lang
                            ),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    HorizontalDivider()
                    bundle.items.forEach { item ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.productNameSnapshot, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    "${Accounting.milliToString(item.qtyMilli, lang)} ${item.unitCodeSnapshot} x ${Accounting.formatMoney(item.unitPricePaisa, lang)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (item.returnedQtyMilli > 0L) {
                                    Text(
                                        "Returned: ${Accounting.milliToString(item.returnedQtyMilli, lang)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            Text(Accounting.formatMoney(item.lineTotalPaisa, lang), fontWeight = FontWeight.Medium)
                        }
                    }
                    HorizontalDivider()
                    DetailRow(s.subtotal, Accounting.formatMoney(sale.subtotalPaisa, lang))
                    val disc = sale.itemDiscountTotalPaisa + sale.billDiscountPaisa
                    if (disc > 0L) DetailRow(s.discount, "-${Accounting.formatMoney(disc, lang)}")
                    if (sale.taxPaisa > 0L) DetailRow(s.tax, Accounting.formatMoney(sale.taxPaisa, lang))
                    if (sale.roundingPaisa != 0L) DetailRow(s.rounding, Accounting.formatMoney(sale.roundingPaisa, lang))
                    DetailRow(s.grandTotal, Accounting.formatMoney(sale.grandTotalPaisa, lang), bold = true)
                    DetailRow(s.paid, Accounting.formatMoney(sale.paidPaisa, lang))
                    if (sale.duePaisa > 0L) DetailRow(s.due, Accounting.formatMoney(sale.duePaisa, lang), bold = true, valueColor = MaterialTheme.colorScheme.error)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            ExportUtils.generateAndShareInvoicePdf(
                                context, settings, sale, bundle.items, bundle.payments, sale.customerNameSnapshot, lang
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(s.sharePdf, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { showThermalPreview = !showThermalPreview },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("${settings.printerWidthMm}mm", maxLines = 1)
                    }
                }
                if (sale.status == "COMPLETED" || sale.status == "PARTIAL_RETURN") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { showReturnDialog = true }, modifier = Modifier.weight(1f)) {
                            Text(s.returnItems, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (sale.status == "COMPLETED") {
                            OutlinedButton(onClick = { showVoidDialog = true }, modifier = Modifier.weight(1f)) {
                                Text(s.voidSale, color = MaterialTheme.colorScheme.error, maxLines = 1)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text(s.close) } }
    )

    if (showVoidDialog) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showVoidDialog = false },
            title = { Text(s.voidSale) },
            text = {
                OutlinedTextField(
                    value = reason, onValueChange = { reason = it },
                    label = { Text(s.reason) }, modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = { OutlinedButton(onClick = { showVoidDialog = false }) { Text(s.cancel) } },
            confirmButton = {
                Button(onClick = {
                    if (reason.isBlank()) return@Button
                    if (canVoidReturnDirectly) {
                        vm.voidSale(sale.id, reason, null, { showVoidDialog = false }, { vm.emitMessage(it) })
                    } else {
                        showVoidDialog = false
                        approvalRequest = s.voidSale to { pin ->
                            vm.voidSale(sale.id, reason, pin, {}, { vm.emitMessage(it) })
                        }
                    }
                }) { Text(s.confirm) }
            }
        )
    }

    if (showReturnDialog) {
        val qtyMap = remember { mutableStateMapOf<String, String>() }
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReturnDialog = false },
            title = { Text(s.returnItems) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    bundle.items.forEach { item ->
                        val maxRet = (item.qtyMilli - item.returnedQtyMilli).coerceAtLeast(0L)
                        if (maxRet > 0L) {
                            OutlinedTextField(
                                value = qtyMap[item.id].orEmpty(),
                                onValueChange = { qtyMap[item.id] = it },
                                label = { Text("${item.productNameSnapshot} (max ${Accounting.milliToString(maxRet, lang)})") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text(s.reason) }, modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = { OutlinedButton(onClick = { showReturnDialog = false }) { Text(s.cancel) } },
            confirmButton = {
                Button(onClick = {
                    if (reason.isBlank()) return@Button
                    val parsed = qtyMap.mapValues { Accounting.parseQtyToMilli(it.value) ?: 0L }.filterValues { it > 0L }
                    if (canVoidReturnDirectly) {
                        vm.returnSaleItems(sale.id, parsed, reason, null, { showReturnDialog = false }, { vm.emitMessage(it) })
                    } else {
                        showReturnDialog = false
                        approvalRequest = s.returnItems to { pin ->
                            vm.returnSaleItems(sale.id, parsed, reason, pin, {}, { vm.emitMessage(it) })
                        }
                    }
                }) { Text(s.confirm) }
            }
        )
    }

    approvalRequest?.let { (title, action) ->
        ApprovalPinDialog(
            title = "$title — ${s.managerApprovalRequired}",
            subtitle = "Enter Owner or Manager PIN to authorize.",
            onDismiss = { approvalRequest = null },
            onApprove = { pin ->
                approvalRequest = null
                action(pin)
            }
        )
    }
}
