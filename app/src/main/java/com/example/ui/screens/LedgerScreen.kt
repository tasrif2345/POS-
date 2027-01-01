package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.Accounting
import com.example.core.LocalStrings
import com.example.core.PosPermission
import com.example.data.PartyEntity
import com.example.ui.PosViewModel
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyState
import com.example.ui.components.LoosFilterPill
import com.example.ui.components.MetricCard
import com.example.ui.components.PosSearchField
import com.example.ui.components.SegmentedToggle
import com.example.ui.theme.AmberContainerDark
import com.example.ui.theme.AmberContainerLight
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.SuccessContainerDark
import com.example.ui.theme.SuccessContainerLight
import com.example.ui.theme.SuccessGreen

@Composable
fun LedgerScreen(
    vm: PosViewModel,
    parties: List<PartyEntity>
) {
    val s = LocalStrings.current
    val lang = s.language
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    var tabIdx by remember { mutableStateOf(0) } // 0 = Customer, 1 = Supplier
    val activeType = if (tabIdx == 0) "CUSTOMER" else "SUPPLIER"
    var search by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var payParty by remember { mutableStateOf<PartyEntity?>(null) }
    var statementParty by remember { mutableStateOf<PartyEntity?>(null) }

    val typeParties = remember(parties, activeType) { parties.filter { it.type == activeType } }
    val filtered = remember(typeParties, search) {
        val q = search.trim().lowercase()
        typeParties.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.phone.contains(q) }
    }
    val totalDue = remember(typeParties) { typeParties.sumOf { it.balancePaisa } }
    val canAddOrPaySupplier = activeType == "CUSTOMER" || vm.can(PosPermission.PURCHASES_AND_STOCK_ADJUST)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (canAddOrPaySupplier) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_party_fab")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = if (tabIdx == 0) s.addCustomer else s.addSupplier)
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(start = 16.dp, end = 16.dp, top = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = s.tabLedger,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            SegmentedToggle(
                options = listOf(s.customers, s.suppliers),
                selectedIndex = tabIdx,
                onSelect = { tabIdx = it },
                accentActive = true
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard(
                    title = if (tabIdx == 0) s.receivableDue else s.payableDue,
                    value = Accounting.formatMoney(totalDue, lang),
                    icon = Icons.Outlined.AccountBalanceWallet,
                    accentColor = AmberWarning,
                    containerColor = if (isDark) AmberContainerDark else AmberContainerLight,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = if (tabIdx == 0) s.totalCustomers else s.totalSuppliers,
                    value = Accounting.localizeDigits(typeParties.size.toString(), lang),
                    icon = if (tabIdx == 0) Icons.Outlined.PeopleOutline else Icons.Outlined.Storefront,
                    accentColor = SuccessGreen,
                    containerColor = if (isDark) SuccessContainerDark else SuccessContainerLight,
                    modifier = Modifier.weight(1f)
                )
            }

            PosSearchField(
                value = search,
                onValueChange = { search = it },
                placeholder = s.search,
                testTag = "ledger_search"
            )

            if (filtered.isEmpty()) {
                EmptyState(
                    icon = Icons.Outlined.PeopleOutline,
                    title = s.noPartiesYet,
                    actionLabel = if (canAddOrPaySupplier) (if (tabIdx == 0) s.addCustomer else s.addSupplier) else null,
                    onAction = if (canAddOrPaySupplier) { { showAddDialog = true } } else null
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 90.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { party ->
                        CleanCard(cornerRadius = 18.dp, onClick = { statementParty = party }) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (tabIdx == 0) Icons.Outlined.PersonOutline else Icons.Outlined.Storefront,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = party.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (party.phone.isNotBlank()) {
                                        Text(
                                            text = party.phone,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "${s.due}: ${Accounting.formatMoney(party.balancePaisa, lang)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (party.balancePaisa > 0L) CrimsonError else SuccessGreen
                                    )
                                    if (canAddOrPaySupplier && party.balancePaisa > 0L) {
                                        Button(
                                            onClick = { payParty = party },
                                            shape = RoundedCornerShape(50),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                            modifier = Modifier.heightIn(min = 38.dp)
                                        ) {
                                            Text(
                                                text = if (tabIdx == 0) s.collectDue else s.paySupplier,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold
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

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var address by remember { mutableStateOf("") }
        var opening by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (tabIdx == 0) s.addCustomer else s.addSupplier, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it; err = null }, label = { Text("Name") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(s.phone) }, singleLine = true, shape = RoundedCornerShape(14.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(s.address) }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = opening, onValueChange = { opening = it }, label = { Text(s.openingBalance) }, singleLine = true, shape = RoundedCornerShape(14.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    if (err != null) Text(err.orEmpty(), color = CrimsonError, style = MaterialTheme.typography.bodySmall)
                }
            },
            dismissButton = { OutlinedButton(onClick = { showAddDialog = false }, shape = RoundedCornerShape(12.dp)) { Text(s.cancel) } },
            confirmButton = {
                Button(
                    onClick = {
                        val openPaisa = Accounting.parseMoneyToPaisa(opening) ?: 0L
                        vm.saveParty(null, activeType, name, phone, address, openPaisa,
                            onSuccess = { showAddDialog = false },
                            onError = { err = it })
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Text(s.save) }
            }
        )
    }

    payParty?.let { party ->
        val methods = listOf("CASH", "BKASH", "NAGAD", "ROCKET", "BANK")
        var amountText by remember { mutableStateOf(Accounting.paisaToInputString(party.balancePaisa)) }
        var method by remember { mutableStateOf("CASH") }
        var note by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { payParty = null },
            title = { Text("${if (party.type == "CUSTOMER") s.collectDue else s.paySupplier} — ${party.name}", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("${s.currentDue}: ${Accounting.formatMoney(party.balancePaisa, lang)}", fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = amountText, onValueChange = { amountText = it; err = null },
                        label = { Text(s.amount) }, singleLine = true, shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        methods.forEach { m ->
                            LoosFilterPill(text = m, selected = method == m, onClick = { method = m })
                        }
                    }
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(s.note) }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    if (err != null) Text(err.orEmpty(), color = CrimsonError, style = MaterialTheme.typography.bodySmall)
                }
            },
            dismissButton = { OutlinedButton(onClick = { payParty = null }, shape = RoundedCornerShape(12.dp)) { Text(s.cancel) } },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = Accounting.parseMoneyToPaisa(amountText) ?: 0L
                        vm.recordPartyPayment(party.id, amt, method, note,
                            onSuccess = { payParty = null; vm.emitMessage(s.save) },
                            onError = { err = it })
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Text(s.confirm) }
            }
        )
    }

    statementParty?.let { party ->
        val txs by remember(party.id) { vm.observeLedger(party.id) }.collectAsState(initial = emptyList())
        AlertDialog(
            onDismissRequest = { statementParty = null },
            title = { Text("${s.statement} — ${party.name}", fontWeight = FontWeight.Bold) },
            text = {
                if (txs.isEmpty()) {
                    Text(s.noTransactionsYet)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(txs, key = { it.id }) { tx ->
                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${tx.type} (${tx.paymentMethod})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        Accounting.formatMoney(tx.amountPaisa, lang),
                                        fontWeight = FontWeight.Bold,
                                        color = if (tx.amountPaisa >= 0L) CrimsonError else SuccessGreen
                                    )
                                }
                                Text(
                                    Accounting.formatDateTime(tx.createdAtUtc, lang),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (tx.note.isNotBlank()) Text(tx.note, style = MaterialTheme.typography.bodySmall)
                                HorizontalDivider(modifier = Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = { statementParty = null }, shape = RoundedCornerShape(12.dp)) { Text(s.close) } }
        )
    }
}
