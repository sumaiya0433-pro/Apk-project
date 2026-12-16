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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhoneAndroid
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.DateUtils
import com.example.model.MoneyFormat
import com.example.model.PhoneDeal
import com.example.ui.components.EmptyModuleCard
import com.example.ui.components.PhotoAttachField
import com.example.ui.components.SearchFieldRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.ShopColors
import com.example.util.ShareAndDialHelper
import com.example.viewmodel.ShopUiState
import com.example.viewmodel.ShopViewModel

@Composable
fun PhoneDealsScreen(
    state: ShopUiState,
    viewModel: ShopViewModel
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("ALL") }
    var editing by remember { mutableStateOf<PhoneDeal?>(null) }

    val filtered = remember(state.phoneDeals, search, typeFilter) {
        val q = search.trim().lowercase()
        state.phoneDeals.filter { d ->
            val matchType = typeFilter == "ALL" || d.dealType == typeFilter
            val matchQ = q.isBlank() ||
                d.brandModel.lowercase().contains(q) ||
                d.imei1.contains(q) ||
                d.partyName.lowercase().contains(q) ||
                d.partyPhone.contains(q)
            matchType && matchQ
        }
    }

    Scaffold(
        floatingActionButton = {
            if (state.role.hasPerm("canAdd")) {
                FloatingActionButton(
                    onClick = { editing = PhoneDeal(date = DateUtils.today()) },
                    modifier = Modifier.testTag("add_phone_deal_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Phone Deal")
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
                SearchFieldRow(query = search, onQueryChange = { search = it }, placeholder = "Search model, IMEI, customer/seller…")
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL", "SELL", "BUY").forEach { t ->
                        FilterChip(selected = typeFilter == t, onClick = { typeFilter = t }, label = { Text(t) })
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyModuleCard(
                        title = "No Phone Deals Recorded",
                        subtitle = "Track Old & New Phone Buy/Sell bills with IMEI, warranty, and profit.",
                        icon = Icons.Default.PhoneAndroid
                    )
                }
            } else {
                items(filtered, key = { it.id }) { deal ->
                    val isSell = deal.dealType == "SELL"
                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(deal.brandModel, style = MaterialTheme.typography.titleMedium)
                                    Text("${deal.partyName} • ${deal.partyPhone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(text = "${deal.dealType} • ${deal.condition}", color = if (isSell) ShopColors.EmeraldIn else ShopColors.CyanInfo)
                            }
                            if (deal.imei1.isNotBlank()) {
                                Text("IMEI: ${deal.imei1}${if (deal.imei2.isNotBlank()) " / ${deal.imei2}" else ""}", style = MaterialTheme.typography.labelSmall)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Deal: ${MoneyFormat.inr(deal.amount)}", style = MaterialTheme.typography.labelLarge)
                                Text("Paid: ${MoneyFormat.inr(deal.paidAmount)}", color = ShopColors.EmeraldIn, style = MaterialTheme.typography.labelMedium)
                                if (deal.dueAmount > 0) {
                                    Text("Due: ${MoneyFormat.inr(deal.dueAmount)}", color = ShopColors.CrimsonOut, style = MaterialTheme.typography.labelLarge)
                                } else if (deal.profit > 0) {
                                    Text("Profit: ${MoneyFormat.inr(deal.profit)}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                if (deal.partyPhone.isNotBlank()) {
                                    IconButton(onClick = { ShareAndDialHelper.dialPhone(context, deal.partyPhone) }) {
                                        Icon(Icons.Default.Call, contentDescription = "Call party")
                                    }
                                    IconButton(onClick = {
                                        ShareAndDialHelper.openWhatsApp(context, deal.partyPhone, "${state.meta.settings.shopName} Phone Bill: ${deal.brandModel} (${deal.condition}) - ${MoneyFormat.inr(deal.amount)}. IMEI: ${deal.imei1}. Warranty: ${deal.warrantyText}")
                                    }) {
                                        Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "Share bill on WhatsApp", tint = ShopColors.EmeraldIn)
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                if (state.role.hasPerm("canEdit")) {
                                    IconButton(onClick = { editing = deal }) { Icon(Icons.Default.Edit, contentDescription = "Edit deal") }
                                }
                                if (state.role.isOwner) {
                                    IconButton(onClick = { viewModel.deletePhoneDeal(deal) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete deal", tint = MaterialTheme.colorScheme.error)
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
        PhoneDealFormDialog(
            initial = editing!!,
            uploadPhoto = viewModel::uploadPhotoDataUrl,
            resolvePhoto = viewModel::resolvePhotoDataUrl,
            onDismiss = { editing = null },
            onSave = { saved ->
                viewModel.savePhoneDeal(saved)
                editing = null
            }
        )
    }
}

@Composable
private fun PhoneDealFormDialog(
    initial: PhoneDeal,
    uploadPhoto: suspend (String) -> String?,
    resolvePhoto: suspend (String) -> String?,
    onDismiss: () -> Unit,
    onSave: (PhoneDeal) -> Unit
) {
    var dealType by remember { mutableStateOf(initial.dealType) }
    var condition by remember { mutableStateOf(initial.condition) }
    var model by remember { mutableStateOf(initial.brandModel) }
    var imei1 by remember { mutableStateOf(initial.imei1) }
    var imei2 by remember { mutableStateOf(initial.imei2) }
    var partyName by remember { mutableStateOf(initial.partyName) }
    var partyPhone by remember { mutableStateOf(initial.partyPhone) }
    var amtStr by remember { mutableStateOf(if (initial.amount > 0) initial.amount.toInt().toString() else "") }
    var buyCostStr by remember { mutableStateOf(if (initial.buyCost > 0) initial.buyCost.toInt().toString() else "") }
    var paidStr by remember { mutableStateOf(if (initial.paidAmount > 0) initial.paidAmount.toInt().toString() else "") }
    var warranty by remember { mutableStateOf(initial.warrantyText) }
    var photoRef by remember { mutableStateOf(initial.photoRef) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "New Phone Deal" else "Edit Phone Deal") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("SELL", "BUY").forEach { t -> FilterChip(selected = dealType == t, onClick = { dealType = t }, label = { Text(t) }) }
                    listOf("OLD", "NEW").forEach { c -> FilterChip(selected = condition == c, onClick = { condition = c }, label = { Text(c) }) }
                }
                OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Phone Brand & Model *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = imei1, onValueChange = { imei1 = it }, label = { Text("IMEI 1") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = imei2, onValueChange = { imei2 = it }, label = { Text("IMEI 2") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = partyName, onValueChange = { partyName = it }, label = { Text("Customer / Seller Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = partyPhone, onValueChange = { partyPhone = it }, label = { Text("Phone Number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amtStr, onValueChange = { amtStr = it }, label = { Text("Deal Amount ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = paidStr, onValueChange = { paidStr = it }, label = { Text("Paid ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                if (dealType == "SELL") {
                    OutlinedTextField(value = buyCostStr, onValueChange = { buyCostStr = it }, label = { Text("Purchase Cost ₹ (for profit)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(value = warranty, onValueChange = { warranty = it }, label = { Text("Warranty / Terms") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                PhotoAttachField(photoRef = photoRef, onPhotoUploaded = { photoRef = it }, uploadPhoto = uploadPhoto, resolvePhoto = resolvePhoto)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (model.isBlank()) return@Button
                    val amt = amtStr.toDoubleOrNull() ?: 0.0
                    onSave(
                        initial.copy(
                            dealType = dealType,
                            condition = condition,
                            brandModel = model.trim(),
                            imei1 = imei1.trim(),
                            imei2 = imei2.trim(),
                            partyName = partyName.trim(),
                            partyPhone = partyPhone.trim(),
                            amount = amt,
                            buyCost = buyCostStr.toDoubleOrNull() ?: 0.0,
                            paidAmount = paidStr.toDoubleOrNull() ?: amt,
                            warrantyText = warranty.trim(),
                            photoRef = photoRef
                        )
                    )
                },
                modifier = Modifier.height(48.dp)
            ) { Text("Save Deal") }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Cancel") } }
    )
}
