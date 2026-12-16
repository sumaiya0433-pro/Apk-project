package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.MoneyFormat
import com.example.model.StockItem
import com.example.ui.components.EmptyModuleCard
import com.example.ui.components.KpiTile
import com.example.ui.components.SearchFieldRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.ShopColors
import com.example.viewmodel.ShopUiState
import com.example.viewmodel.ShopViewModel

@Composable
fun StockScreen(
    state: ShopUiState,
    viewModel: ShopViewModel
) {
    var search by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf("ALL") }
    var lowOnly by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<StockItem?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var adjustTarget by remember { mutableStateOf<Pair<StockItem, String>?>(null) }

    val lowCount = remember(state.stock) { state.stock.count { it.qty <= it.minAlert } }
    val totalVal = remember(state.stock) { state.stock.sumOf { it.qty * it.buyPrice } }

    val filtered = remember(state.stock, search, selectedCat, lowOnly) {
        val q = search.trim().lowercase()
        state.stock.filter { item ->
            val matchCat = selectedCat == "ALL" || item.category.equals(selectedCat, ignoreCase = true)
            val matchLow = !lowOnly || item.qty <= item.minAlert
            val matchQ = q.isBlank() || item.name.lowercase().contains(q) || item.category.lowercase().contains(q)
            matchCat && matchLow && matchQ
        }
    }

    Scaffold(
        floatingActionButton = {
            if (state.role.hasPerm("canAdd")) {
                FloatingActionButton(
                    onClick = {
                        editingItem = StockItem(category = state.meta.settings.stockCategories.firstOrNull() ?: "General")
                        showForm = true
                    },
                    modifier = Modifier.testTag("add_stock_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Stock SKU")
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
                    KpiTile("Total SKUs", "${state.stock.size}", "Value ${MoneyFormat.inr(totalVal)}", MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                    KpiTile(
                        title = "Low Alerts",
                        value = "$lowCount Items",
                        subtitle = if (lowOnly) "Showing Low Only" else "Tap to filter",
                        accentColor = if (lowCount > 0) ShopColors.CrimsonOut else ShopColors.EmeraldIn,
                        modifier = Modifier.weight(1f),
                        onClick = { lowOnly = !lowOnly }
                    )
                }
            }

            item {
                SearchFieldRow(query = search, onQueryChange = { search = it }, placeholder = "Search spare parts, combo, battery…")
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(selected = selectedCat == "ALL", onClick = { selectedCat = "ALL" }, label = { Text("ALL") })
                    state.meta.settings.stockCategories.forEach { c ->
                        FilterChip(selected = selectedCat == c, onClick = { selectedCat = c }, label = { Text(c) })
                    }
                }
            }

            if (state.role.hasPerm("canAdd")) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.seedDisplayComboCatalog() },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sync Combos")
                        }
                        if (state.role.isOwner) {
                            OutlinedButton(
                                onClick = { viewModel.mergeDuplicateStock() },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.MergeType, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Merge Dups")
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyModuleCard(
                        title = "No Stock Items",
                        subtitle = "Tap + to add inventory or Sync Combos for starter mobile display parts.",
                        icon = Icons.Default.Inventory2
                    )
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val isLow = item.qty <= item.minAlert
                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.titleMedium)
                                    Text(item.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(
                                    text = "Qty: ${item.qty}",
                                    color = if (isLow) ShopColors.CrimsonOut else ShopColors.EmeraldIn
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Buy: ${MoneyFormat.inr(item.buyPrice)}", style = MaterialTheme.typography.bodySmall)
                                Text("Sell: ${MoneyFormat.inr(item.sellPrice)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text("Min Alert: ${item.minAlert}", style = MaterialTheme.typography.bodySmall)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (state.role.hasPerm("canEdit")) {
                                    OutlinedButton(
                                        onClick = { adjustTarget = item to "IN" },
                                        modifier = Modifier.height(48.dp)
                                    ) { Text("+ In") }
                                    OutlinedButton(
                                        onClick = { adjustTarget = item to "OUT" },
                                        modifier = Modifier.height(48.dp)
                                    ) { Text("- Out") }
                                }
                                Spacer(Modifier.weight(1f))
                                if (state.role.hasPerm("canEdit")) {
                                    IconButton(onClick = { editingItem = item; showForm = true }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit stock item")
                                    }
                                }
                                if (state.role.isOwner) {
                                    IconButton(onClick = { viewModel.deleteStockItem(item) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete stock item", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm && editingItem != null) {
        StockFormDialog(
            initial = editingItem!!,
            categories = state.meta.settings.stockCategories,
            onDismiss = { showForm = false },
            onSave = { saved ->
                viewModel.saveStockItem(saved)
                showForm = false
            }
        )
    }

    if (adjustTarget != null) {
        val (item, dir) = adjustTarget!!
        StockAdjustDialog(
            item = item,
            direction = dir,
            onDismiss = { adjustTarget = null },
            onConfirm = { qty, cost, sell, desc ->
                viewModel.adjustStock(item.id, dir, qty, cost, sell, desc)
                adjustTarget = null
            }
        )
    }
}

@Composable
private fun StockFormDialog(
    initial: StockItem,
    categories: List<String>,
    onDismiss: () -> Unit,
    onSave: (StockItem) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var category by remember { mutableStateOf(initial.category) }
    var qtyStr by remember { mutableStateOf(initial.qty.toString()) }
    var minStr by remember { mutableStateOf(initial.minAlert.toString()) }
    var buyStr by remember { mutableStateOf(if (initial.buyPrice > 0) initial.buyPrice.toInt().toString() else "") }
    var sellStr by remember { mutableStateOf(if (initial.sellPrice > 0) initial.sellPrice.toInt().toString() else "") }
    var supplier by remember { mutableStateOf(initial.supplier) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Add Stock Item" else "Edit Stock Item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Item Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = qtyStr, onValueChange = { qtyStr = it.filter(Char::isDigit) }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = minStr, onValueChange = { minStr = it.filter(Char::isDigit) }, label = { Text("Min Alert") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = buyStr, onValueChange = { buyStr = it }, label = { Text("Buy Price ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sellStr, onValueChange = { sellStr = it }, label = { Text("Sell Price ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Supplier") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) return@Button
                    onSave(
                        initial.copy(
                            name = name.trim(),
                            category = category,
                            qty = qtyStr.toIntOrNull() ?: 0,
                            minAlert = minStr.toIntOrNull() ?: 2,
                            buyPrice = buyStr.toDoubleOrNull() ?: 0.0,
                            sellPrice = sellStr.toDoubleOrNull() ?: 0.0,
                            supplier = supplier.trim()
                        )
                    )
                },
                modifier = Modifier.height(48.dp)
            ) { Text("Save Stock") }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Cancel") } }
    )
}

@Composable
private fun StockAdjustDialog(
    item: StockItem,
    direction: String,
    onDismiss: () -> Unit,
    onConfirm: (Int, Double, Double, String) -> Unit
) {
    var qtyStr by remember { mutableStateOf("1") }
    var costStr by remember { mutableStateOf(item.buyPrice.toInt().toString()) }
    var sellStr by remember { mutableStateOf(item.sellPrice.toInt().toString()) }
    var desc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${if (direction == "IN") "+ Stock In" else "- Stock Out"} • ${item.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = qtyStr, onValueChange = { qtyStr = it.filter(Char::isDigit) }, label = { Text("Quantity *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = costStr, onValueChange = { costStr = it }, label = { Text("Cost ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sellStr, onValueChange = { sellStr = it }, label = { Text("Sell ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Remark") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val q = qtyStr.toIntOrNull() ?: 0
                    if (q > 0) onConfirm(q, costStr.toDoubleOrNull() ?: 0.0, sellStr.toDoubleOrNull() ?: 0.0, desc.trim())
                },
                modifier = Modifier.height(48.dp)
            ) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Cancel") } }
    )
}
