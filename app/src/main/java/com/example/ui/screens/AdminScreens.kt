package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.Accounting
import com.example.core.LocalStrings
import com.example.core.UserRole
import com.example.data.AuditLogEntity
import com.example.data.BackupRecordEntity
import com.example.data.BusinessSettingsEntity
import com.example.data.UserEntity
import com.example.ui.PosViewModel
import com.example.ui.components.CleanCard
import com.example.ui.components.SegmentedToggle
import com.example.ui.components.StatusPill

@Composable
fun UsersScreen(
    vm: PosViewModel,
    users: List<UserEntity>,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<UserEntity?>(null) }

    SubScreenScaffold(
        title = s.usersAndRoles,
        onBack = onBack,
        fab = {
            FloatingActionButton(
                onClick = { editing = null; showDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) { Icon(Icons.Outlined.Add, contentDescription = s.addUser) }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(users, key = { it.id }) { u ->
                CleanCard(onClick = { editing = u; showDialog = true }) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${u.name} (@${u.username})", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Discount limit: ${u.maxDiscountBps / 100}% • Profit view: ${if (u.canSeeCostProfit || u.role == "OWNER") s.yes else s.no}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            text = u.role,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }

    if (showDialog) {
        var name by remember { mutableStateOf(editing?.name.orEmpty()) }
        var username by remember { mutableStateOf(editing?.username.orEmpty()) }
        var role by remember { mutableStateOf(editing?.let { UserRole.valueOf(it.role) } ?: UserRole.CASHIER) }
        var password by remember { mutableStateOf("") }
        var pin by remember { mutableStateOf("") }
        var maxDisc by remember { mutableStateOf(((editing?.maxDiscountBps ?: 500) / 100).toString()) }
        var seeProfit by remember { mutableStateOf(editing?.canSeeCostProfit ?: false) }
        var active by remember { mutableStateOf(editing?.active ?: true) }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (editing == null) s.addUser else s.edit) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = username, onValueChange = { username = it.trim() }, label = { Text(s.username) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (editing?.role != "OWNER") {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(UserRole.MANAGER, UserRole.CASHIER).forEach { r ->
                                FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.name) })
                            }
                        }
                    }
                    OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("${s.password}${if (editing != null) " (${s.optional})" else ""}") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = pin, onValueChange = { pin = Accounting.normalizeDigits(it).filter { c -> c.isDigit() }.take(6) }, label = { Text("${s.pin}${if (editing != null) " (${s.optional})" else ""}") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
                    if (role == UserRole.CASHIER) {
                        OutlinedTextField(value = maxDisc, onValueChange = { maxDisc = it }, label = { Text("Max Discount (%)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    }
                    if (role == UserRole.MANAGER) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Can view cost & profit")
                            Switch(checked = seeProfit, onCheckedChange = { seeProfit = it })
                        }
                    }
                    if (editing?.role != "OWNER") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Active")
                            Switch(checked = active, onCheckedChange = { active = it })
                        }
                    }
                    if (err != null) Text(err.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            },
            dismissButton = { OutlinedButton(onClick = { showDialog = false }) { Text(s.cancel) } },
            confirmButton = {
                Button(onClick = {
                    val bps = (Accounting.parsePercentToBps(maxDisc) ?: 500)
                    vm.saveUser(editing?.id, name, username, role, password.ifBlank { null }, pin.ifBlank { null }, bps, seeProfit, active,
                        onSuccess = { showDialog = false },
                        onError = { err = it })
                }) { Text(s.save) }
            }
        )
    }
}

@Composable
fun SettingsScreen(
    vm: PosViewModel,
    settings: BusinessSettingsEntity,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    var shopName by remember(settings) { mutableStateOf(settings.shopName) }
    var phone by remember(settings) { mutableStateOf(settings.phone) }
    var address by remember(settings) { mutableStateOf(settings.address) }
    var prefix by remember(settings) { mutableStateOf(settings.invoicePrefix) }
    var taxEnabled by remember(settings) { mutableStateOf(settings.taxEnabled) }
    var taxRate by remember(settings) { mutableStateOf((settings.taxRateBps / 100.0).toString()) }
    var taxMode by remember(settings) { mutableStateOf(settings.taxMode) }
    var roundTaka by remember(settings) { mutableStateOf(settings.roundToWholeTaka) }
    var negStock by remember(settings) { mutableStateOf(settings.allowNegativeStock) }
    var langIdx by remember(settings) { mutableStateOf(if (settings.languageCode == "en") 1 else 0) }
    var themeIdx by remember(settings) {
        mutableStateOf(when (settings.themeMode) { "LIGHT" -> 0; "DARK" -> 1; else -> 2 })
    }
    var featWholesale by remember(settings) { mutableStateOf(settings.featureWholesalePrice) }
    var featHold by remember(settings) { mutableStateOf(settings.featureHoldBills) }
    var featSplit by remember(settings) { mutableStateOf(settings.featureSplitPayments) }
    var featExpense by remember(settings) { mutableStateOf(settings.featureExpenses) }

    SubScreenScaffold(title = s.settings, onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CleanCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.businessProfile, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = shopName, onValueChange = { shopName = it }, label = { Text(s.shopName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(s.phone) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(s.address) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = prefix, onValueChange = { prefix = it.uppercase().take(6) }, label = { Text("Invoice Prefix") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }

            CleanCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.languageLabel, style = MaterialTheme.typography.titleMedium)
                    SegmentedToggle(listOf("বাংলা", "English"), langIdx, { langIdx = it })
                    Text(s.themeLabel, style = MaterialTheme.typography.titleMedium)
                    SegmentedToggle(listOf("Light", "Dark", "System"), themeIdx, { themeIdx = it })
                }
            }

            CleanCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(s.taxSettings, style = MaterialTheme.typography.titleMedium)
                    ToggleRow(s.taxEnabled, taxEnabled) { taxEnabled = it }
                    if (taxEnabled) {
                        OutlinedTextField(value = taxRate, onValueChange = { taxRate = it }, label = { Text("Tax Rate (%)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                        SegmentedToggle(
                            listOf(s.taxExclusive, s.taxInclusive),
                            if (taxMode == "INCLUSIVE") 1 else 0,
                            { taxMode = if (it == 1) "INCLUSIVE" else "EXCLUSIVE" }
                        )
                    }
                    ToggleRow(s.roundWholeTaka, roundTaka) { roundTaka = it }
                    ToggleRow(s.allowNegativeStock, negStock) { negStock = it }
                }
            }

            CleanCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(s.featureEngine, style = MaterialTheme.typography.titleMedium)
                    Text("Disabling a feature never deletes history.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ToggleRow(s.wholesaleMode, featWholesale) { featWholesale = it }
                    ToggleRow(s.holdBill, featHold) { featHold = it }
                    ToggleRow("Split Payments", featSplit) { featSplit = it }
                    ToggleRow(s.expenses, featExpense) { featExpense = it }
                }
            }

            Button(
                onClick = {
                    val updated = settings.copy(
                        shopName = shopName.trim(),
                        phone = phone.trim(),
                        address = address.trim(),
                        invoicePrefix = prefix.ifBlank { "INV" },
                        languageCode = if (langIdx == 1) "en" else "bn",
                        themeMode = when (themeIdx) { 0 -> "LIGHT"; 1 -> "DARK"; else -> "SYSTEM" },
                        taxEnabled = taxEnabled,
                        taxRateBps = Accounting.parsePercentToBps(taxRate) ?: settings.taxRateBps,
                        taxMode = taxMode,
                        roundToWholeTaka = roundTaka,
                        allowNegativeStock = negStock,
                        featureWholesalePrice = featWholesale,
                        featureHoldBills = featHold,
                        featureSplitPayments = featSplit,
                        featureExpenses = featExpense
                    )
                    vm.updateSettings(updated) { vm.emitMessage(s.save) }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text(s.save) }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun BackupScreen(
    vm: PosViewModel,
    settings: BusinessSettingsEntity,
    records: List<BackupRecordEntity>,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val lang = s.language
    val context = LocalContext.current
    var password by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            val fileName = "universal_pos_backup_${System.currentTimeMillis()}.upos"
            vm.createAndWriteBackup(
                context = context,
                targetUri = uri,
                fileName = fileName,
                password = password,
                onDone = { statusMsg = it; vm.emitMessage(it) },
                onError = { statusMsg = it }
            )
        }
    }

    val openLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            vm.restoreFromUri(
                context = context,
                sourceUri = uri,
                password = password,
                onDone = { statusMsg = it; vm.emitMessage(it) },
                onError = { statusMsg = it }
            )
        }
    }

    SubScreenScaffold(title = s.backupAndRestore, onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        s.backupWarning,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            item {
                CleanCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Encryption: AES-256-GCM (PBKDF2-SHA256 derived from backup password; portable to a new phone).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("${s.backupPassword} (min 6 chars)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (password.length < 6) {
                                    statusMsg = "Enter a backup password (min 6 characters)"
                                } else {
                                    saveLauncher.launch("universal_pos_${System.currentTimeMillis()}.upos")
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Outlined.Backup, contentDescription = null)
                            Spacer(Modifier.padding(4.dp))
                            Text(s.createEncryptedBackup)
                        }
                        OutlinedButton(
                            onClick = {
                                if (password.length < 6) {
                                    statusMsg = "Enter the backup password first"
                                } else {
                                    openLauncher.launch(arrayOf("*/*"))
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Outlined.Restore, contentDescription = null)
                            Spacer(Modifier.padding(4.dp))
                            Text(s.restoreEncryptedBackup)
                        }
                        if (statusMsg != null) {
                            Text(statusMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            item {
                Text(
                    "Last External Backup: ${settings.lastExternalBackupUtc?.let { Accounting.formatDateTime(it, lang) } ?: "Never"}",
                    style = MaterialTheme.typography.labelLarge
                )
            }
            items(records, key = { it.id }) { rec ->
                CleanCard {
                    Column(Modifier.padding(14.dp)) {
                        Text(rec.fileName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${rec.sizeBytes / 1024 + 1} KB • ${Accounting.formatDateTime(rec.createdAtUtc, lang)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PrinterSettingsScreen(
    vm: PosViewModel,
    settings: BusinessSettingsEntity,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    var widthIdx by remember(settings) { mutableStateOf(if (settings.printerWidthMm == 80) 1 else 0) }
    var footer by remember(settings) { mutableStateOf(settings.receiptFooter) }
    var btStatus by remember { mutableStateOf("Permission not requested yet") }

    val btLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = grants.values.all { it }
        btStatus = if (ok) "Bluetooth permission granted. Pair your ESC/POS printer in Android Settings." else "Bluetooth permission denied."
    }

    SubScreenScaffold(title = s.printerAndInvoice, onBack = onBack) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CleanCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Thermal Paper Width", style = MaterialTheme.typography.titleMedium)
                    SegmentedToggle(listOf("58 mm", "80 mm"), widthIdx, { widthIdx = it })
                    OutlinedTextField(
                        value = footer,
                        onValueChange = { footer = it },
                        label = { Text("Receipt Footer Message") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            vm.updateSettings(
                                settings.copy(
                                    printerWidthMm = if (widthIdx == 1) 80 else 58,
                                    receiptFooter = footer.trim()
                                )
                            ) { vm.emitMessage(s.save) }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text(s.save) }
                }
            }
            CleanCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Print, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Bluetooth ESC/POS Hardware", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Direct Bluetooth ESC/POS printing and Bengali bitmap rendering require physical printer verification. PDF invoices are ready to print or share right now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(btStatus, style = MaterialTheme.typography.labelMedium)
                    OutlinedButton(onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            btLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
                        } else {
                            btStatus = "Legacy Bluetooth uses install-time permission."
                        }
                    }) { Text("Request Bluetooth Permission") }
                }
            }
        }
    }
}

@Composable
fun AuditLogScreen(
    logs: List<AuditLogEntity>,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val lang = s.language
    SubScreenScaffold(title = s.auditLog, onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(logs, key = { it.id }) { log ->
                CleanCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(log.action, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(Accounting.formatTime(log.createdAtUtc, lang), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                        Text("${log.actorNameSnapshot} • ${Accounting.formatDate(log.createdAtUtc, lang)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (logs.isEmpty()) {
                item {
                    HorizontalDivider()
                    Text(s.noTransactionsYet, modifier = Modifier.padding(24.dp))
                }
            }
        }
    }
}
