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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.DateUtils
import com.example.model.MoneyFormat
import com.example.model.NoteItem
import com.example.model.OrderItem
import com.example.ui.components.EmptyModuleCard
import com.example.ui.components.PhotoAttachField
import com.example.ui.components.SearchFieldRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.ShopColors
import com.example.util.ShareAndDialHelper
import com.example.viewmodel.ShopUiState
import com.example.viewmodel.ShopViewModel

@Composable
fun OrdersScreen(
    state: ShopUiState,
    viewModel: ShopViewModel
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var editing by remember { mutableStateOf<OrderItem?>(null) }

    val statuses = listOf("Order Book", "Collect Order", "Complete Order", "Delivery Order", "Cancel Order")
    val filtered = remember(state.orders, search, statusFilter) {
        val q = search.trim().lowercase()
        state.orders.filter { o ->
            val matchS = statusFilter == "ALL" || o.status == statusFilter
            val matchQ = q.isBlank() || o.custName.lowercase().contains(q) || o.items.lowercase().contains(q) || o.custPhone.contains(q)
            matchS && matchQ
        }
    }

    Scaffold(
        floatingActionButton = {
            if (state.role.hasPerm("canAdd")) {
                FloatingActionButton(
                    onClick = { editing = OrderItem(date = DateUtils.today()) },
                    modifier = Modifier.testTag("add_order_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Order")
                }
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { SearchFieldRow(query = search, onQueryChange = { search = it }, placeholder = "Search customer, ordered item…") }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = statusFilter == "ALL", onClick = { statusFilter = "ALL" }, label = { Text("ALL") })
                    statuses.forEach { st -> FilterChip(selected = statusFilter == st, onClick = { statusFilter = st }, label = { Text(st) }) }
                }
            }

            if (filtered.isEmpty()) {
                item { EmptyModuleCard("No Customer Orders", "Book spare/accessory orders and track collection & delivery.", Icons.Default.ShoppingBag) }
            } else {
                items(filtered, key = { it.id }) { o ->
                    val tint = when (o.status) {
                        "Complete Order", "Delivery Order" -> ShopColors.EmeraldIn
                        "Cancel Order" -> ShopColors.CrimsonOut
                        else -> ShopColors.AmberWarn
                    }
                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(o.custName, style = MaterialTheme.typography.titleMedium)
                                    Text("${o.category} • ${o.items}", style = MaterialTheme.typography.bodySmall)
                                }
                                StatusPill(text = o.status, color = tint)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Total: ${MoneyFormat.inr(o.totalAmt)}", style = MaterialTheme.typography.labelLarge)
                                Text("Paid: ${MoneyFormat.inr(o.totalPaid)}", color = ShopColors.EmeraldIn, style = MaterialTheme.typography.labelMedium)
                                Text("Due: ${MoneyFormat.inr(o.dueAmount)}", color = if (o.dueAmount > 0) ShopColors.CrimsonOut else ShopColors.EmeraldIn, style = MaterialTheme.typography.labelLarge)
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                if (o.custPhone.isNotBlank()) {
                                    IconButton(onClick = {
                                        ShareAndDialHelper.openWhatsApp(context, o.custPhone, "Namaste ${o.custName}, your order (${o.items}) status: ${o.status}. Total: ${MoneyFormat.inr(o.totalAmt)}, Due: ${MoneyFormat.inr(o.dueAmount)}. - ${state.meta.settings.shopName}")
                                    }) { Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "WhatsApp order update", tint = ShopColors.EmeraldIn) }
                                }
                                Spacer(Modifier.weight(1f))
                                if (state.role.hasPerm("canEdit")) {
                                    IconButton(onClick = { editing = o }) { Icon(Icons.Default.Edit, contentDescription = "Edit order") }
                                }
                                if (state.role.isOwner) {
                                    IconButton(onClick = { viewModel.deleteOrder(o) }) { Icon(Icons.Default.Delete, contentDescription = "Delete order", tint = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editing != null) {
        OrderFormDialog(
            initial = editing!!,
            categories = state.meta.settings.orderCategories,
            statuses = statuses,
            uploadPhoto = viewModel::uploadPhotoDataUrl,
            resolvePhoto = viewModel::resolvePhotoDataUrl,
            onDismiss = { editing = null },
            onSave = { saved -> viewModel.saveOrder(saved); editing = null }
        )
    }
}

@Composable
private fun OrderFormDialog(
    initial: OrderItem,
    categories: List<String>,
    statuses: List<String>,
    uploadPhoto: suspend (String) -> String?,
    resolvePhoto: suspend (String) -> String?,
    onDismiss: () -> Unit,
    onSave: (OrderItem) -> Unit
) {
    var custName by remember { mutableStateOf(initial.custName) }
    var custPhone by remember { mutableStateOf(initial.custPhone) }
    var items by remember { mutableStateOf(initial.items) }
    var category by remember { mutableStateOf(initial.category) }
    var status by remember { mutableStateOf(initial.status) }
    var totStr by remember { mutableStateOf(if (initial.totalAmt > 0) initial.totalAmt.toInt().toString() else "") }
    var advStr by remember { mutableStateOf(if (initial.totalPaid > 0) initial.totalPaid.toInt().toString() else "") }
    var payMode by remember { mutableStateOf(initial.payMode) }
    var photoRef by remember { mutableStateOf(initial.photoRef) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Book Customer Order" else "Edit Order") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = custName, onValueChange = { custName = it }, label = { Text("Customer Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = custPhone, onValueChange = { custPhone = it }, label = { Text("Phone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = items, onValueChange = { items = it }, label = { Text("Ordered Items *") }, modifier = Modifier.fillMaxWidth())
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { c -> FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) }) }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    statuses.forEach { st -> FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = totStr, onValueChange = { totStr = it }, label = { Text("Total ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = advStr, onValueChange = { advStr = it }, label = { Text("Paid/Adv ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CASH", "ONLINE", "SPLIT").forEach { pm -> FilterChip(selected = payMode == pm, onClick = { payMode = pm }, label = { Text(pm) }) }
                }
                PhotoAttachField(photoRef = photoRef, onPhotoUploaded = { photoRef = it }, uploadPhoto = uploadPhoto, resolvePhoto = resolvePhoto)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (custName.isBlank() || items.isBlank()) return@Button
                    val paid = advStr.toDoubleOrNull() ?: 0.0
                    onSave(
                        initial.copy(
                            custName = custName.trim(),
                            custPhone = custPhone.trim(),
                            items = items.trim(),
                            category = category,
                            status = status,
                            totalAmt = totStr.toDoubleOrNull() ?: 0.0,
                            advanceAmt = paid,
                            paidAmt = paid,
                            payMode = payMode,
                            photoRef = photoRef
                        )
                    )
                },
                modifier = Modifier.height(48.dp)
            ) { Text("Save Order") }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Cancel") } }
    )
}

@Composable
fun NotesScreen(
    state: ShopUiState,
    viewModel: ShopViewModel
) {
    var editing by remember { mutableStateOf<NoteItem?>(null) }

    Scaffold(
        floatingActionButton = {
            if (state.role.isOwner) {
                FloatingActionButton(onClick = { editing = NoteItem(date = DateUtils.today()) }) {
                    Icon(Icons.Default.Add, contentDescription = "Add Note")
                }
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.meta.notes.isEmpty()) {
                item { EmptyModuleCard("No Shop Notes", "Tap + to add supplier reminders, urgent tasks, or shop checklists.", Icons.Default.NoteAlt) }
            } else {
                items(state.meta.notes, key = { it.id }) { n ->
                    val pColor = when (n.priority) {
                        "HIGH" -> ShopColors.CrimsonOut
                        "LOW" -> ShopColors.EmeraldIn
                        else -> ShopColors.AmberWarn
                    }
                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(n.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                StatusPill(text = n.priority, color = pColor)
                            }
                            if (n.body.isNotBlank()) Text(n.body, style = MaterialTheme.typography.bodyMedium)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(DateUtils.formatPretty(n.date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (state.role.isOwner) {
                                    Row {
                                        IconButton(onClick = { editing = n }) { Icon(Icons.Default.Edit, contentDescription = "Edit note") }
                                        IconButton(onClick = { viewModel.deleteNote(n.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete note", tint = MaterialTheme.colorScheme.error) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editing != null) {
        var title by remember { mutableStateOf(editing!!.title) }
        var body by remember { mutableStateOf(editing!!.body) }
        var priority by remember { mutableStateOf(editing!!.priority) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (editing!!.id.isBlank()) "Add Note" else "Edit Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("HIGH", "MEDIUM", "LOW").forEach { p -> FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p) }) }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Note Details") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isBlank()) return@Button
                        viewModel.saveNote(editing!!.copy(title = title.trim(), body = body.trim(), priority = priority))
                        editing = null
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }, modifier = Modifier.height(48.dp)) { Text("Cancel") } }
        )
    }
}
