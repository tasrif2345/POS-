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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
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
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.CleanCard
import com.example.ui.components.DetailRow
import com.example.ui.components.EmptyState
import com.example.ui.components.LoosFilterPill
import com.example.ui.components.PosSearchField
import com.example.ui.components.SegmentedToggle
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainerDark
import com.example.ui.theme.AmberContainerLight
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonContainerDark
import com.example.ui.theme.CrimsonContainerLight
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.SuccessContainerDark
import com.example.ui.theme.SuccessContainerLight
import com.example.ui.theme.SuccessGreen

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
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    var modeTab by remember { mutableStateOf(0) } // 0 = Billing, 1 = History, 2 = Held
    var search by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }

    var showCartSheet by remember { mutableStateOf(false) }
    var showPaymentSheet by remember { mutableStateOf(false) }
    var showApprovalForSale by remember { mutableStateOf(false) }
    var pendingPayments by remember { mutableStateOf<List<PaymentAllocation>>(emptyList()) }
    var pendingSaleNote by remember { mutableStateOf("") }
    var showBarcodeDialog by remember { mutableStateOf(false) }
    var heldToDelete by remember { mutableStateOf<SaleEntity?>(null) }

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
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = s.tabSales,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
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
                    testTag = "sales_search"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (settings.featureWholesalePrice) {
                        LoosFilterPill(
                            text = if (wholesaleMode) s.wholesaleMode else s.retailMode,
                            selected = wholesaleMode,
                            onClick = { vm.setWholesaleMode(!wholesaleMode) }
                        )
                    }
                    LoosFilterPill(
                        text = s.all,
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null }
                    )
                    categories.forEach { cat ->
                        LoosFilterPill(
                            text = if (lang == AppLanguage.BN) cat.nameBn else cat.nameEn,
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id }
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
                                bottom = if (cartItems.isNotEmpty()) 96.dp else 18.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredProducts, key = { it.id }) { prod ->
                                val unitCode = unitsMap[prod.unitId]?.code ?: "pcs"
                                val price = if (wholesaleMode && prod.wholesalePricePaisa > 0L) prod.wholesalePricePaisa else prod.retailPricePaisa
                                val inCart = cartItems.firstOrNull { it.product.id == prod.id }
                                val isLow = prod.minStockMilli > 0L && prod.stockQtyMilli <= prod.minStockMilli
                                val initial = prod.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P"

                                CleanCard(
                                    cornerRadius = 18.dp,
                                    onClick = { vm.addProductToCart(prod, unitCode) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = initial,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = prod.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val meta = listOfNotNull(
                                                prod.sku.takeIf { it.isNotBlank() }?.let { "SKU: $it" },
                                                prod.barcode.takeIf { it.isNotBlank() }
                                            ).joinToString(" • ")
                                            if (meta.isNotBlank()) {
                                                Text(
                                                    text = meta,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = "${s.currentStock}: ${Accounting.milliToString(prod.stockQtyMilli, lang)} $unitCode",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (isLow) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (isLow) AmberWarning else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = Accounting.formatMoney(price, lang),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (inCart != null) {
                                                Spacer(Modifier.height(2.dp))
                                                StatusPill(
                                                    text = "x${Accounting.milliToString(inCart.qtyMilli, lang)}",
                                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { vm.addProductToCart(prod, unitCode) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Add,
                                                    contentDescription = s.add,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Floating Medium Slate Blue Checkout Bar
                    if (cartItems.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { showCartSheet = true }
                                .testTag("sales_cart_bar"),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ShoppingCart,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = "${Accounting.localizeDigits(cartItems.size.toString(), lang)} | ${Accounting.formatMoney(totals.grandTotalPaisa, lang)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = s.proceedToBill,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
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
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(historySales, key = { it.id }) { sale ->
                            val (pillText, pillBg, pillFg) = when {
                                sale.status == "VOIDED" || sale.status == "RETURNED" -> Triple(
                                    sale.status,
                                    if (isDark) CrimsonContainerDark else CrimsonContainerLight,
                                    CrimsonError
                                )
                                sale.duePaisa > 0L -> Triple(
                                    "${s.due} ${Accounting.formatMoney(sale.duePaisa, lang)}",
                                    if (isDark) AmberContainerDark else AmberContainerLight,
                                    AmberWarning
                                )
                                else -> Triple(
                                    s.paidStatus,
                                    if (isDark) SuccessContainerDark else SuccessContainerLight,
                                    SuccessGreen
                                )
                            }
                            CleanCard(cornerRadius = 18.dp, onClick = { vm.openSaleInvoice(sale.id) }) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(13.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ReceiptLong,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${sale.invoiceNumber} • ${sale.customerNameSnapshot}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = Accounting.formatDateTime(sale.createdAtUtc, lang),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = Accounting.formatMoney(sale.grandTotalPaisa, lang),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        StatusPill(text = pillText, containerColor = pillBg, contentColor = pillFg)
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
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(heldSales, key = { it.id }) { sale ->
                            CleanCard(cornerRadius = 18.dp) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(13.dp))
                                            .background(if (isDark) AmberContainerDark else AmberContainerLight),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.PauseCircle,
                                            contentDescription = null,
                                            tint = AmberWarning,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${sale.invoiceNumber} • ${sale.customerNameSnapshot}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = Accounting.formatMoney(sale.grandTotalPaisa, lang),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { heldToDelete = sale },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = s.delete,
                                                tint = CrimsonError
                                            )
                                        }
                                        Button(
                                            onClick = { vm.resumeHeldSale(sale.id) },
                                            shape = RoundedCornerShape(14.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                            modifier = Modifier.heightIn(min = 42.dp)
                                        ) {
                                            Text(s.resume, fontWeight = FontWeight.SemiBold)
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

    heldToDelete?.let { sale ->
        AlertDialog(
            onDismissRequest = { heldToDelete = null },
            title = { Text(s.deleteHeldConfirmTitle, fontWeight = FontWeight.Bold) },
            text = { Text("${sale.invoiceNumber}: ${s.deleteHeldConfirmBody}") },
            dismissButton = {
                OutlinedButton(onClick = { heldToDelete = null }, shape = RoundedCornerShape(12.dp)) {
                    Text(s.cancel)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.deleteHeldSale(sale.id)
                        heldToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(s.delete)
                }
            }
        )
    }

    if (showBarcodeDialog) {
        BarcodeScannerDialog(
            onBarcodeScanned = { scannedCode ->
                showBarcodeDialog = false
                vm.addByBarcode(scannedCode) {
                    vm.emitMessage("${s.barcodeNotFound}: $scannedCode")
                }
            },
            onDismiss = { showBarcodeDialog = false }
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${s.cart} (${Accounting.localizeDigits(cartItems.size.toString(), lang)})",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onClear) {
                    Text(s.clear, color = CrimsonError, fontWeight = FontWeight.SemiBold)
                }
            }

            // Customer picker pill
            Box(modifier = Modifier.fillMaxWidth()) {
                val custLabel = customers.firstOrNull { it.id == selectedCustomerId }?.name ?: s.walkInCustomer
                Surface(
                    onClick = { custExpanded = true },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PersonOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "${s.selectCustomer}: $custLabel",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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

            // Line items
            cartItems.forEach { item ->
                CleanCard(cornerRadius = 16.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.product.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "@ ${Accounting.formatMoney(item.unitPricePaisa, lang)} / ${item.unitCode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onQtyChange(item.product.id, 0L) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = s.removeItem,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onQtyChange(item.product.id, item.qtyMilli - 1000L) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Outlined.Remove, contentDescription = "Decrease", modifier = Modifier.size(18.dp))
                                    }
                                    Text(
                                        text = Accounting.milliToString(item.qtyMilli, lang),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    IconButton(
                                        onClick = { onQtyChange(item.product.id, item.qtyMilli + 1000L) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = "Increase", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Text(
                                text = Accounting.formatMoney(item.lineNetPaisa, lang),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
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
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                LoosFilterPill(
                    text = "৳",
                    selected = discMode == 0,
                    onClick = {
                        discMode = 0
                        onBillDiscount(DiscountType.FIXED, Accounting.parseMoneyToPaisa(billDiscText) ?: 0L)
                    }
                )
                LoosFilterPill(
                    text = "%",
                    selected = discMode == 1,
                    onClick = {
                        discMode = 1
                        onBillDiscount(DiscountType.PERCENT, (Accounting.parsePercentToBps(billDiscText) ?: 0).toLong())
                    }
                )
            }

            // Summary Box
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DetailRow(s.subtotal, Accounting.formatMoney(totals.subtotalPaisa, lang))
                    val totalDisc = totals.itemDiscountTotalPaisa + totals.billDiscountPaisa
                    if (totalDisc > 0L) {
                        DetailRow(s.discount, "-${Accounting.formatMoney(totalDisc, lang)}", valueColor = SuccessGreen)
                    }
                    if (totals.taxPaisa > 0L) DetailRow(s.tax, Accounting.formatMoney(totals.taxPaisa, lang))
                    if (totals.roundingPaisa != 0L) DetailRow(s.rounding, Accounting.formatMoney(totals.roundingPaisa, lang))
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    DetailRow(
                        s.grandTotal,
                        Accounting.formatMoney(totals.grandTotalPaisa, lang),
                        bold = true,
                        valueColor = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (holdEnabled) {
                    OutlinedButton(
                        onClick = onHold,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) {
                        Text(s.holdBill, fontWeight = FontWeight.SemiBold)
                    }
                }
                Button(
                    onClick = onCheckout,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1.4f).height(52.dp).testTag("cart_checkout_button")
                ) {
                    Text(s.checkout, fontWeight = FontWeight.Bold)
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
    var isSubmitting by remember { mutableStateOf(false) }

    val p1 = Accounting.parseMoneyToPaisa(primaryText) ?: 0L
    val p2 = if (splitEnabledNow) (Accounting.parseMoneyToPaisa(secondText) ?: 0L) else 0L
    val received = p1 + p2
    val diff = received - grandTotalPaisa

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(s.paymentTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            // Grand Total Hero Box
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.grandTotal,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = Accounting.formatMoney(grandTotalPaisa, lang),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Radio-list payment method selector
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    methods.forEachIndexed { idx, m ->
                        val selected = primaryMethod == m
                        val icon = when (m) {
                            "CASH" -> Icons.Outlined.Payments
                            "CARD" -> Icons.Outlined.CreditCard
                            "BANK" -> Icons.Outlined.AccountBalance
                            else -> Icons.Outlined.PhoneAndroid
                        }
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .clickable { primaryMethod = m }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = m,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            RadioButton(
                                selected = selected,
                                onClick = { primaryMethod = m },
                                colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = primaryText,
                onValueChange = { primaryText = it; errorMsg = null },
                label = { Text("$primaryMethod ${s.amount}") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().testTag("payment_primary_amount")
            )

            if (splitEnabled) {
                TextButton(onClick = { splitEnabledNow = !splitEnabledNow }) {
                    Text(if (splitEnabledNow) "- Remove split payment" else "+ ${s.addPaymentMethod}")
                }
            }
            if (splitEnabledNow) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    methods.forEach { m ->
                        LoosFilterPill(text = m, selected = secondMethod == m, onClick = { secondMethod = m })
                    }
                }
                OutlinedTextField(
                    value = secondText,
                    onValueChange = { secondText = it; errorMsg = null },
                    label = { Text("$secondMethod ${s.amount}") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("${s.note} (${s.optional})") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (diff >= 0L) {
                DetailRow(s.changeReturn, Accounting.formatMoney(diff, lang), bold = true, valueColor = SuccessGreen)
            } else {
                DetailRow(
                    s.dueBalance,
                    Accounting.formatMoney(-diff, lang),
                    bold = true,
                    valueColor = CrimsonError
                )
                if (!hasCustomerSelected) {
                    Text(
                        "Select a saved customer to record a due balance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonError
                    )
                }
            }

            if (errorMsg != null) {
                Text(errorMsg.orEmpty(), color = CrimsonError, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = {
                    if (isSubmitting) return@Button
                    isSubmitting = true
                    val allocs = buildList {
                        if (p1 > 0L) add(PaymentAllocation(primaryMethod, p1))
                        if (splitEnabledNow && p2 > 0L) add(PaymentAllocation(secondMethod, p2))
                    }
                    onComplete(allocs, note) { err ->
                        isSubmitting = false
                        errorMsg = err
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("complete_sale_button")
            ) {
                Text(s.completeSale, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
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
