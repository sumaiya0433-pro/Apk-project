package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.DateUtils
import com.example.model.KhataMath
import com.example.model.KhataParty
import com.example.model.MoneyFormat
import com.example.model.StockItem
import com.example.ui.components.EmptyModuleCard
import com.example.ui.components.KpiTile
import com.example.ui.components.SearchFieldRow
import com.example.ui.components.StatusPill
import com.example.ui.components.StockPickerDialog
import com.example.ui.theme.ShopColors
import com.example.util.PdfReportGenerator
import com.example.util.ShareAndDialHelper
import com.example.viewmodel.ShopUiState
import com.example.viewmodel.ShopViewModel
import kotlin.math.abs

@Composable
fun KhataScreen(
    state: ShopUiState,
    viewModel: ShopViewModel
) {
    var selectedPartyId by remember { mutableStateOf<String?>(null) }
    val selectedParty = remember(state.parties, selectedPartyId) {
        state.parties.firstOrNull { it.id == selectedPartyId }
    }

    if (selectedParty != null) {
        BackHandler { selectedPartyId = null }
        PartyLedgerDetailScreen(
            party = selectedParty,
            state = state,
            viewModel = viewModel,
            onBack = { selectedPartyId = null }
        )
        return
    }

    var search by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("ALL") } // ALL, CUSTOMER, SUPPLIER
    var showAddParty by remember { mutableStateOf(false) }

    val summary = remember(state.parties) { KhataMath.summarize(state.parties) }
    val filtered = remember(state.parties, search, typeFilter) {
        val q = search.trim().lowercase()
        state.parties.filter { p ->
            val matchType = typeFilter == "ALL" || p.partyType == typeFilter
            val matchQ = q.isBlank() || p.name.lowercase().contains(q) || p.phone.contains(q)
            matchType && matchQ
        }
    }

    Scaffold(
        floatingActionButton = {
            if (state.role.hasPerm("canAdd")) {
                FloatingActionButton(
                    onClick = { showAddParty = true },
                    modifier = Modifier.testTag("add_khata_party_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Khata Party")
                }
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTile(
                        title = "You Will Get",
                        value = MoneyFormat.inr(summary.youWillGet),
                        subtitle = "${summary.customerCount} Customers",
                        accentColor = ShopColors.EmeraldIn,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        title = "You Will Give",
                        value = MoneyFormat.inr(summary.youWillGive),
                        subtitle = "${summary.supplierCount} Suppliers",
                        accentColor = ShopColors.CrimsonOut,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                SearchFieldRow(query = search, onQueryChange = { search = it }, placeholder = "Search customer or supplier…")
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL", "CUSTOMER", "SUPPLIER").forEach { t ->
                        FilterChip(selected = typeFilter == t, onClick = { typeFilter = t }, label = { Text(t) })
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyModuleCard(
                        title = "No Khata Accounts",
                        subtitle = "Tap + to add a Customer or Supplier ledger.",
                        icon = Icons.Default.Book
                    )
                }
            } else {
                items(filtered, key = { it.id }) { party ->
                    val net = party.netBalance
                    val netColor = when {
                        net > 0 -> ShopColors.EmeraldIn
                        net < 0 -> ShopColors.CrimsonOut
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedPartyId = party.id },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(party.name, style = MaterialTheme.typography.titleMedium)
                                    StatusPill(
                                        text = party.partyType,
                                        color = if (party.partyType == "SUPPLIER") ShopColors.CyanInfo else MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    "${party.phone.ifBlank { "No phone" }} • ${party.entries.size} entries",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(MoneyFormat.inr(abs(net)), style = MaterialTheme.typography.titleMedium, color = netColor, fontWeight = FontWeight.Bold)
                                Text(
                                    when {
                                        net > 0 -> "You'll Get"
                                        net < 0 -> "You'll Give"
                                        else -> "Settled"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = netColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddParty) {
        AddPartyDialog(
            onDismiss = { showAddParty = false },
            onSave = { p ->
                viewModel.saveParty(p)
                showAddParty = false
            }
        )
    }
}

@Composable
private fun PartyLedgerDetailScreen(
    party: KhataParty,
    state: ShopUiState,
    viewModel: ShopViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var entryDialogType by remember { mutableStateOf<String?>(null) }
    val badges = remember(party.entries) { KhataMath.settlementBadges(party.entries) }
    val net = party.netBalance

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Khata list")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(party.name, style = MaterialTheme.typography.titleLarge)
                Text("${party.partyType} • ${party.phone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (party.phone.isNotBlank()) {
                IconButton(onClick = { ShareAndDialHelper.dialPhone(context, party.phone) }) {
                    Icon(Icons.Default.Call, contentDescription = "Call party")
                }
                IconButton(onClick = {
                    val statusMsg = if (net > 0) "Balance due is ${MoneyFormat.inr(net)}" else "Account balance is ${MoneyFormat.inr(abs(net))}"
                    ShareAndDialHelper.openWhatsApp(context, party.phone, "Namaste ${party.name}, reminder from ${state.meta.settings.shopName}: $statusMsg. Thank you!")
                }) {
                    Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "WhatsApp reminder", tint = ShopColors.EmeraldIn)
                }
            }
            IconButton(onClick = {
                val pdf = PdfReportGenerator.generateKhataStatementPdf(context, party, state.meta.settings.shopName)
                ShareAndDialHelper.shareFile(context, pdf, "application/pdf", "Share Khata Statement PDF")
            }) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = "Export Khata PDF")
            }
            if (state.role.isOwner) {
                IconButton(onClick = {
                    viewModel.deleteParty(party)
                    onBack()
                }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete party", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                KpiTile(
                    title = if (net >= 0) "Net Receivable (You Will Get)" else "Net Payable (You Will Give)",
                    value = MoneyFormat.inr(abs(net)),
                    subtitle = "${party.entries.size} total transactions",
                    accentColor = if (net >= 0) ShopColors.EmeraldIn else ShopColors.CrimsonOut,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (state.role.hasPerm("canAdd")) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { entryDialogType = "GAVE" },
                            colors = ButtonDefaults.buttonColors(containerColor = ShopColors.CrimsonOut),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("GAVE (-)") }
                        Button(
                            onClick = { entryDialogType = "GOT" },
                            colors = ButtonDefaults.buttonColors(containerColor = ShopColors.EmeraldIn),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("GOT (+)") }
                        OutlinedButton(
                            onClick = { entryDialogType = "RETURN" },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("RETURN") }
                    }
                }
            }

            items(party.entries.sortedByDescending { it.date }, key = { it.id }) { e ->
                val color = when (e.type) {
                    "GOT" -> ShopColors.EmeraldIn
                    "GAVE" -> ShopColors.CrimsonOut
                    else -> MaterialTheme.colorScheme.secondary
                }
                val badge = badges[e.id]
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(text = e.type, color = color)
                                if (badge != null) {
                                    StatusPill(
                                        text = badge,
                                        color = when (badge) {
                                            "PAID" -> ShopColors.EmeraldIn
                                            "PARTIAL" -> ShopColors.AmberWarn
                                            else -> ShopColors.CrimsonOut
                                        }
                                    )
                                }
                            }
                            Text(e.desc.ifBlank { e.type }, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${DateUtils.formatPretty(e.date)} ${e.time} • ${e.payMode}${if (e.stockName.isNotBlank()) " • ${e.stockName} x${e.stockQty}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (e.type == "RETURN") "₹0\n(Ret ${MoneyFormat.inr(e.origAmt)})" else MoneyFormat.inr(e.amt),
                            style = MaterialTheme.typography.titleMedium,
                            color = color,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (entryDialogType != null) {
        AddKhataEntryDialog(
            type = entryDialogType!!,
            stockList = state.stock,
            canSelectStock = state.role.hasPerm("selectStock"),
            onDismiss = { entryDialogType = null },
            onSave = { amt, desc, payMode, stockItem, stockQty ->
                viewModel.addKhataEntry(party.id, entryDialogType!!, amt, desc, payMode, stockItem, stockQty)
                entryDialogType = null
            }
        )
    }
}

@Composable
private fun AddPartyDialog(
    onDismiss: () -> Unit,
    onSave: (KhataParty) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var partyType by remember { mutableStateOf("CUSTOMER") }
    var address by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Khata Party") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("CUSTOMER", "SUPPLIER").forEach { t ->
                        FilterChip(selected = partyType == t, onClick = { partyType = t }, label = { Text(t) })
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Party Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address / Shop") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) return@Button
                    onSave(KhataParty(name = name.trim(), phone = phone.trim(), partyType = partyType, address = address.trim()))
                },
                modifier = Modifier.height(48.dp)
            ) { Text("Save Party") }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Cancel") } }
    )
}

@Composable
private fun AddKhataEntryDialog(
    type: String,
    stockList: List<StockItem>,
    canSelectStock: Boolean,
    onDismiss: () -> Unit,
    onSave: (Double, String, String, StockItem?, Int) -> Unit
) {
    var amtStr by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var payMode by remember { mutableStateOf("CASH") }
    var linkedStock by remember { mutableStateOf<StockItem?>(null) }
    var stockQtyStr by remember { mutableStateOf("1") }
    var showStockPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Khata $type Entry") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = amtStr,
                    onValueChange = { amtStr = it },
                    label = { Text(if (type == "RETURN") "Original Item Value (₹)" else "Amount (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Item / Note") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CASH", "ONLINE", "CREDIT").forEach { pm ->
                        FilterChip(selected = payMode == pm, onClick = { payMode = pm }, label = { Text(pm) })
                    }
                }
                if (canSelectStock) {
                    OutlinedButton(onClick = { showStockPicker = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(linkedStock?.name ?: "Optional: Link Stock Item")
                    }
                    if (linkedStock != null) {
                        OutlinedTextField(
                            value = stockQtyStr,
                            onValueChange = { stockQtyStr = it.filter(Char::isDigit) },
                            label = { Text("Stock Qty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amtStr.toDoubleOrNull() ?: 0.0
                    if (amt <= 0.0) return@Button
                    onSave(amt, desc.trim(), payMode, linkedStock, stockQtyStr.toIntOrNull() ?: 1)
                },
                modifier = Modifier.height(48.dp)
            ) { Text("Save Entry") }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Cancel") } }
    )

    if (showStockPicker) {
        StockPickerDialog(
            stockList = stockList,
            onSelect = { item ->
                linkedStock = item
                if (amtStr.isBlank() && item.sellPrice > 0) amtStr = item.sellPrice.toInt().toString()
            },
            onDismiss = { showStockPicker = false }
        )
    }
}
