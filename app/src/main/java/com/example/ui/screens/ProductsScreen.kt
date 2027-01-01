package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.Accounting
import com.example.core.AppLanguage
import com.example.core.ExportUtils
import com.example.core.LocalStrings
import com.example.core.PosPermission
import com.example.data.CategoryEntity
import com.example.data.ProductEntity
import com.example.data.UnitEntity
import com.example.ui.PosViewModel
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyState
import com.example.ui.components.LoosFilterPill
import com.example.ui.components.PosSearchField
import com.example.ui.components.StatusPill
import com.example.ui.components.TopBarActionCircle
import com.example.ui.theme.AmberContainerDark
import com.example.ui.theme.AmberContainerLight
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonContainerDark
import com.example.ui.theme.CrimsonContainerLight
import com.example.ui.theme.CrimsonError
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductsScreen(
    vm: PosViewModel,
    products: List<ProductEntity>,
    categories: List<CategoryEntity>,
    units: List<UnitEntity>
) {
    val s = LocalStrings.current
    val lang = s.language
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val canEdit = vm.can(PosPermission.PURCHASES_AND_STOCK_ADJUST)
    val canSeeCost = vm.can(PosPermission.VIEW_COST_AND_PROFIT)

    var query by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var showArchived by remember { mutableStateOf(false) }

    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var stockAdjustProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var historyProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var archiveConfirmProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showCatUnitDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showSearchScanner by remember { mutableStateOf(false) }

    val unitsMap = remember(units) { units.associateBy { it.id } }
    val catMap = remember(categories) { categories.associateBy { it.id } }

    val filtered = remember(products, query, selectedCategoryId, showArchived) {
        val q = Accounting.normalizeDigits(query).lowercase()
        products.filter { p ->
            (showArchived || !p.archived) &&
                (selectedCategoryId == null || p.categoryId == selectedCategoryId) &&
                (q.isEmpty() ||
                    p.name.lowercase().contains(q) ||
                    p.sku.lowercase().contains(q) ||
                    p.barcode.lowercase().contains(q) ||
                    p.secondaryBarcode.lowercase().contains(q))
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (canEdit) {
                FloatingActionButton(
                    onClick = { editingProduct = null; showAddSheet = true },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_product_fab")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = s.addProduct)
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${s.productsTitle} (${Accounting.localizeDigits(filtered.size.toString(), lang)})",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (canEdit) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TopBarActionCircle(
                                icon = Icons.Outlined.Category,
                                contentDescription = s.categoriesAndUnits,
                                onClick = { showCatUnitDialog = true }
                            )
                            TopBarActionCircle(
                                icon = Icons.Outlined.UploadFile,
                                contentDescription = s.importCsv,
                                onClick = { showImportDialog = true }
                            )
                        }
                    }
                }
                PosSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = s.searchOrBarcode,
                    trailingIcon = Icons.Outlined.QrCodeScanner,
                    trailingContentDesc = s.barcode,
                    onTrailingClick = { showSearchScanner = true },
                    testTag = "products_search"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LoosFilterPill(
                        text = s.all,
                        selected = selectedCategoryId == null && !showArchived,
                        onClick = { selectedCategoryId = null }
                    )
                    categories.forEach { cat ->
                        LoosFilterPill(
                            text = if (lang == AppLanguage.BN) cat.nameBn else cat.nameEn,
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id }
                        )
                    }
                    LoosFilterPill(
                        text = s.showArchived,
                        selected = showArchived,
                        onClick = { showArchived = !showArchived }
                    )
                }
            }

            if (filtered.isEmpty()) {
                EmptyState(
                    icon = Icons.Outlined.Inventory2,
                    title = s.noProductsYet,
                    actionLabel = if (canEdit) s.addProduct else null,
                    onAction = if (canEdit) { { editingProduct = null; showAddSheet = true } } else null
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { prod ->
                        val unitCode = unitsMap[prod.unitId]?.code ?: "pcs"
                        val cat = catMap[prod.categoryId]
                        val isLow = !prod.archived && prod.minStockMilli > 0L && prod.stockQtyMilli <= prod.minStockMilli
                        val initial = prod.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P"
                        var menuExpanded by remember { mutableStateOf(false) }

                        CleanCard(
                            cornerRadius = 18.dp,
                            onClick = if (canEdit) { { editingProduct = prod; showAddSheet = true } } else null
                        ) {
                            Column(modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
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
                                            cat?.let { if (lang == AppLanguage.BN) it.nameBn else it.nameEn },
                                            prod.sku.ifBlank { null },
                                            prod.barcode.ifBlank { null }
                                        ).joinToString(" • ")
                                        if (meta.isNotBlank()) {
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            StatusPill(
                                                text = "${Accounting.milliToString(prod.stockQtyMilli, lang)} $unitCode",
                                                containerColor = if (isLow) (if (isDark) AmberContainerDark else AmberContainerLight) else MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = if (isLow) AmberWarning else MaterialTheme.colorScheme.onSurface
                                            )
                                            if (isLow) {
                                                StatusPill(
                                                    text = s.lowStock,
                                                    containerColor = if (isDark) CrimsonContainerDark else CrimsonContainerLight,
                                                    contentColor = CrimsonError
                                                )
                                            }
                                            if (prod.archived) {
                                                StatusPill(
                                                    text = s.archive,
                                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = Accounting.formatMoney(prod.retailPricePaisa, lang),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (canSeeCost) {
                                            Text(
                                                text = "${s.costPrice}: ${Accounting.formatMoney(prod.costPaisa, lang)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Box {
                                        IconButton(
                                            onClick = { menuExpanded = true },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.MoreVert,
                                                contentDescription = s.tabMore,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = menuExpanded,
                                            onDismissRequest = { menuExpanded = false }
                                        ) {
                                            if (canEdit) {
                                                DropdownMenuItem(
                                                    text = { Text(s.edit) },
                                                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                                    onClick = { menuExpanded = false; editingProduct = prod; showAddSheet = true }
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = { Text(s.stockHistory) },
                                                leadingIcon = { Icon(Icons.Outlined.History, contentDescription = null) },
                                                onClick = { menuExpanded = false; historyProduct = prod }
                                            )
                                            if (canEdit) {
                                                DropdownMenuItem(
                                                    text = { Text(s.stockAdjustment) },
                                                    leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                                                    onClick = { menuExpanded = false; stockAdjustProduct = prod }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(if (prod.archived) s.restore else s.archive) },
                                                    leadingIcon = {
                                                        Icon(
                                                            if (prod.archived) Icons.Outlined.RestoreFromTrash else Icons.Outlined.Archive,
                                                            contentDescription = null
                                                        )
                                                    },
                                                    onClick = {
                                                        menuExpanded = false
                                                        if (prod.archived) vm.toggleProductArchived(prod)
                                                        else archiveConfirmProduct = prod
                                                    }
                                                )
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
    }

    archiveConfirmProduct?.let { prod ->
        AlertDialog(
            onDismissRequest = { archiveConfirmProduct = null },
            title = { Text(s.archiveConfirmTitle, fontWeight = FontWeight.Bold) },
            text = { Text("${prod.name} — ${s.archiveConfirmBody}") },
            dismissButton = {
                OutlinedButton(onClick = { archiveConfirmProduct = null }, shape = RoundedCornerShape(12.dp)) {
                    Text(s.cancel)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.toggleProductArchived(prod)
                        archiveConfirmProduct = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(s.archive)
                }
            }
        )
    }

    if (showAddSheet) {
        ProductEditorSheet(
            existing = editingProduct,
            categories = categories,
            units = units,
            onDismiss = { showAddSheet = false },
            onSave = { name, sku, barcode, secBarcode, catId, unitId, costP, retailP, wholesaleP, minM, openM, onErr ->
                vm.saveProduct(
                    editingProduct?.id, name, sku, barcode, secBarcode, catId, unitId,
                    costP, retailP, wholesaleP, minM, openM,
                    onSuccess = { showAddSheet = false; vm.emitMessage(s.save) },
                    onError = onErr
                )
            }
        )
    }

    stockAdjustProduct?.let { prod ->
        StockAdjustmentDialog(
            product = prod,
            onDismiss = { stockAdjustProduct = null },
            onSubmit = { type, qtyMilli, isAbs, note, onErr ->
                vm.adjustStock(
                    prod.id, type, qtyMilli, isAbs, note,
                    onSuccess = { stockAdjustProduct = null; vm.emitMessage(s.stockAdjustment) },
                    onError = onErr
                )
            }
        )
    }

    historyProduct?.let { prod ->
        StockHistoryDialog(
            vm = vm,
            product = prod,
            onDismiss = { historyProduct = null }
        )
    }

    if (showCatUnitDialog) {
        CategoriesUnitsDialog(
            categories = categories,
            units = units,
            onAddCategory = { bn, en -> vm.saveCategory(bn, en) },
            onAddUnit = { code, bn, en, factor -> vm.saveUnit(code, bn, en, factor) },
            onDismiss = { showCatUnitDialog = false }
        )
    }

    if (showImportDialog) {
        CsvImportDialog(
            vm = vm,
            onDismiss = { showImportDialog = false }
        )
    }

    if (showSearchScanner) {
        BarcodeScannerDialog(
            onBarcodeScanned = { scanned ->
                query = scanned
                showSearchScanner = false
            },
            onDismiss = { showSearchScanner = false }
        )
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductEditorSheet(
    existing: ProductEntity?,
    categories: List<CategoryEntity>,
    units: List<UnitEntity>,
    onDismiss: () -> Unit,
    onSave: (
        name: String, sku: String, barcode: String, secBarcode: String,
        catId: String?, unitId: String, costP: Long, retailP: Long, wholesaleP: Long,
        minM: Long, openM: Long, onError: (String) -> Unit
    ) -> Unit
) {
    val s = LocalStrings.current
    val lang = s.language
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var sku by remember { mutableStateOf(existing?.sku.orEmpty()) }
    var barcode by remember { mutableStateOf(existing?.barcode.orEmpty()) }
    var secBarcode by remember { mutableStateOf(existing?.secondaryBarcode.orEmpty()) }
    var selectedCatId by remember { mutableStateOf(existing?.categoryId ?: categories.firstOrNull()?.id) }
    var selectedUnitId by remember { mutableStateOf(existing?.unitId ?: units.firstOrNull()?.id ?: "unit-pcs") }
    var costText by remember { mutableStateOf(existing?.let { Accounting.paisaToInputString(it.costPaisa) }.orEmpty()) }
    var retailText by remember { mutableStateOf(existing?.let { Accounting.paisaToInputString(it.retailPricePaisa) }.orEmpty()) }
    var wholesaleText by remember { mutableStateOf(existing?.let { Accounting.paisaToInputString(it.wholesalePricePaisa) }.orEmpty()) }
    var minStockText by remember { mutableStateOf(existing?.let { Accounting.milliToInputString(it.minStockMilli) } ?: "0") }
    var openStockText by remember { mutableStateOf("0") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var catExpanded by remember { mutableStateOf(false) }
    var unitExpanded by remember { mutableStateOf(false) }
    var scanTarget by remember { mutableStateOf<String?>(null) } // "primary" or "secondary"

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(if (existing == null) s.addProduct else s.editProduct, style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = name, onValueChange = { name = it; errorMsg = null },
                label = { Text(s.productName) }, singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("product_name_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = sku, onValueChange = { sku = it },
                    label = { Text(s.sku) }, singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = barcode, onValueChange = { barcode = it },
                    label = { Text(s.barcode) }, singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { scanTarget = "primary" }) {
                            Icon(Icons.Outlined.QrCodeScanner, contentDescription = s.barcode, tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = secBarcode, onValueChange = { secBarcode = it },
                label = { Text("${s.secondaryBarcode} (${s.optional})") }, singleLine = true,
                trailingIcon = {
                    IconButton(onClick = { scanTarget = "secondary" }) {
                        Icon(Icons.Outlined.QrCodeScanner, contentDescription = s.secondaryBarcode, tint = MaterialTheme.colorScheme.primary)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                    val catName = categories.firstOrNull { it.id == selectedCatId }?.let {
                        if (lang == AppLanguage.BN) it.nameBn else it.nameEn
                    } ?: s.category
                    OutlinedButton(onClick = { catExpanded = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                        Text(catName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(if (lang == AppLanguage.BN) cat.nameBn else cat.nameEn) },
                                onClick = { selectedCatId = cat.id; catExpanded = false }
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    val unitName = units.firstOrNull { it.id == selectedUnitId }?.let {
                        if (lang == AppLanguage.BN) it.nameBn else it.nameEn
                    } ?: s.unit
                    OutlinedButton(onClick = { unitExpanded = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                        Text(unitName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DropdownMenu(expanded = unitExpanded, onDismissRequest = { unitExpanded = false }) {
                        units.forEach { u ->
                            DropdownMenuItem(
                                text = { Text("${if (lang == AppLanguage.BN) u.nameBn else u.nameEn} (${u.code})") },
                                onClick = { selectedUnitId = u.id; unitExpanded = false }
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = costText, onValueChange = { costText = it },
                    label = { Text(s.costPrice) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = retailText, onValueChange = { retailText = it; errorMsg = null },
                    label = { Text(s.retailPrice) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f).testTag("product_retail_input")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = wholesaleText, onValueChange = { wholesaleText = it },
                    label = { Text(s.wholesalePrice) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = minStockText, onValueChange = { minStockText = it },
                    label = { Text(s.minStock) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
            if (existing == null) {
                OutlinedTextField(
                    value = openStockText, onValueChange = { openStockText = it },
                    label = { Text(s.openingStock) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (errorMsg != null) {
                Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) {
                    Text(s.cancel)
                }
                Button(
                    onClick = {
                        val costP = Accounting.parseMoneyToPaisa(costText) ?: 0L
                        val retailP = Accounting.parseMoneyToPaisa(retailText) ?: 0L
                        val wholesaleP = Accounting.parseMoneyToPaisa(wholesaleText) ?: retailP
                        val minM = Accounting.parseQtyToMilli(minStockText) ?: 0L
                        val openM = Accounting.parseQtyToMilli(openStockText) ?: 0L
                        onSave(name, sku, barcode, secBarcode, selectedCatId, selectedUnitId, costP, retailP, wholesaleP, minM, openM) {
                            errorMsg = it
                        }
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("product_save_button")
                ) {
                    Text(s.save)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (scanTarget != null) {
        BarcodeScannerDialog(
            onBarcodeScanned = { scanned ->
                if (scanTarget == "secondary") secBarcode = scanned else barcode = scanned
                scanTarget = null
            },
            onDismiss = { scanTarget = null }
        )
    }
}

@Composable
private fun StockAdjustmentDialog(
    product: ProductEntity,
    onDismiss: () -> Unit,
    onSubmit: (type: String, qtyMilli: Long, isAbs: Boolean, note: String, onError: (String) -> Unit) -> Unit
) {
    val s = LocalStrings.current
    val types = listOf("ADJUSTMENT", "DAMAGED", "LOST", "RECONCILIATION")
    var selectedType by remember { mutableStateOf("ADJUSTMENT") }
    var qtyText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${s.stockAdjustment} — ${product.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${s.currentStock}: ${Accounting.milliToString(product.stockQtyMilli, s.language)}")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    types.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = t },
                            label = { Text(t) }
                        )
                    }
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it; errorMsg = null },
                    label = {
                        Text(
                            if (selectedType == "RECONCILIATION") "Counted Balance"
                            else if (selectedType == "ADJUSTMENT") "Qty (+ add / - remove)"
                            else "Damaged/Lost Qty"
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(s.note) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text(s.cancel) } },
        confirmButton = {
            Button(onClick = {
                val isNeg = qtyText.trim().startsWith("-")
                val raw = qtyText.trim().removePrefix("-").removePrefix("+")
                val parsed = Accounting.parseQtyToMilli(raw)
                if (parsed == null) {
                    errorMsg = "Invalid quantity"
                    return@Button
                }
                val isAbs = selectedType == "RECONCILIATION"
                val finalQty = when {
                    isAbs -> parsed
                    selectedType == "DAMAGED" || selectedType == "LOST" -> -parsed
                    isNeg -> -parsed
                    else -> parsed
                }
                onSubmit(selectedType, finalQty, isAbs, note) { errorMsg = it }
            }) { Text(s.save) }
        }
    )
}

@Composable
private fun StockHistoryDialog(
    vm: PosViewModel,
    product: ProductEntity,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val movements by remember(product.id) { vm.observeStockMovements(product.id) }.collectAsState(initial = emptyList())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${s.stockHistory}: ${product.name}") },
        text = {
            if (movements.isEmpty()) {
                Text(s.noTransactionsYet)
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(movements, key = { it.id }) { m ->
                        Column {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(m.type, style = MaterialTheme.typography.labelLarge)
                                val sign = if (m.deltaQtyMilli >= 0) "+" else ""
                                Text(
                                    "$sign${Accounting.milliToString(m.deltaQtyMilli, s.language)}",
                                    fontWeight = FontWeight.Bold,
                                    color = if (m.deltaQtyMilli >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                            }
                            Text(
                                "Bal: ${Accounting.milliToString(m.balanceAfterMilli, s.language)} • ${Accounting.formatDateTime(m.createdAtUtc, s.language)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (m.note.isNotBlank() || m.refId.isNotBlank()) {
                                Text("${m.refId} ${m.note}".trim(), style = MaterialTheme.typography.bodySmall)
                            }
                            HorizontalDivider(modifier = Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text(s.close) } }
    )
}

@Composable
private fun CategoriesUnitsDialog(
    categories: List<CategoryEntity>,
    units: List<UnitEntity>,
    onAddCategory: (String, String) -> Unit,
    onAddUnit: (String, String, String, Long) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    var catBn by remember { mutableStateOf("") }
    var catEn by remember { mutableStateOf("") }
    var uCode by remember { mutableStateOf("") }
    var uName by remember { mutableStateOf("") }
    var uFactor by remember { mutableStateOf("1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.categoriesAndUnits) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${s.category} (${categories.size})", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = catBn, onValueChange = { catBn = it }, label = { Text("বাংলা") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = catEn, onValueChange = { catEn = it }, label = { Text("English") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedButton(onClick = {
                    if (catBn.isNotBlank() || catEn.isNotBlank()) {
                        onAddCategory(catBn, catEn)
                        catBn = ""; catEn = ""
                    }
                }) { Text(s.add) }
                HorizontalDivider()
                Text("${s.unit} (${units.size})", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = uCode, onValueChange = { uCode = it }, label = { Text("Code") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = uName, onValueChange = { uName = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = uFactor, onValueChange = { uFactor = it }, label = { Text("x") }, singleLine = true, modifier = Modifier.weight(0.7f))
                }
                OutlinedButton(onClick = {
                    val f = Accounting.parseQtyToMilli(uFactor) ?: 1000L
                    if (uCode.isNotBlank()) {
                        onAddUnit(uCode, uName, uName, f)
                        uCode = ""; uName = ""; uFactor = "1"
                    }
                }) { Text(s.add) }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text(s.done) } }
    )
}

@Composable
private fun CsvImportDialog(
    vm: PosViewModel,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var csvText by remember { mutableStateOf("") }
    var previewRows by remember { mutableStateOf<List<ExportUtils.CsvImportRow>>(emptyList()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    csvText = stream.bufferedReader(Charsets.UTF_8).readText()
                }
                scope.launch { previewRows = vm.parseCsvPreview(csvText) }
            } catch (e: Exception) {
                errorMsg = e.message ?: "Could not read CSV file"
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.importCsv) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { ExportUtils.shareCsvTemplate(context) }, modifier = Modifier.weight(1f)) {
                        Text(s.shareCsvTemplate, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { filePicker.launch(arrayOf("text/*", "application/csv", "application/octet-stream")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Pick CSV", maxLines = 1)
                    }
                }
                OutlinedTextField(
                    value = csvText,
                    onValueChange = { csvText = it; errorMsg = null },
                    label = { Text("Paste CSV rows") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = {
                    scope.launch { previewRows = vm.parseCsvPreview(csvText) }
                }) { Text(s.previewImport) }

                if (previewRows.isNotEmpty()) {
                    val invalidCount = previewRows.count { !it.isValid }
                    Text(
                        "${previewRows.size} rows (${previewRows.size - invalidCount} valid, $invalidCount errors)",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (invalidCount == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                    previewRows.take(10).forEach { row ->
                        Surface(
                            color = if (row.isValid) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(
                                    "#${row.rowNumber} ${row.name.ifBlank { "(blank)" }} — ${Accounting.formatMoney(row.retailPricePaisa, s.language)}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                if (!row.isValid) {
                                    Text(row.errors.joinToString("; "), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text(s.cancel) } },
        confirmButton = {
            Button(
                onClick = {
                    vm.importCsvRows(
                        previewRows,
                        onDone = { n -> vm.emitMessage("Imported $n products"); onDismiss() },
                        onError = { errorMsg = it }
                    )
                },
                enabled = previewRows.isNotEmpty() && previewRows.all { it.isValid }
            ) { Text(s.importAll) }
        }
    )
}
