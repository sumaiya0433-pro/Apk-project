package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.Surface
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
import com.example.model.IdGen
import com.example.model.JobAddIn
import com.example.model.JobTicket
import com.example.model.MoneyFormat
import com.example.model.StockItem
import com.example.ui.components.EmptyModuleCard
import com.example.ui.components.KpiTile
import com.example.ui.components.PatternLockPad
import com.example.ui.components.PhotoAttachField
import com.example.ui.components.SearchFieldRow
import com.example.ui.components.StatusPill
import com.example.ui.components.StockPickerDialog
import com.example.ui.theme.ShopColors
import com.example.util.PdfReportGenerator
import com.example.util.ShareAndDialHelper
import com.example.viewmodel.ShopUiState
import com.example.viewmodel.ShopViewModel

@Composable
fun JobsAndTcScreen(
    ticketType: String, // "SERVICE" or "TC_SERVICE"
    state: ShopUiState,
    viewModel: ShopViewModel
) {
    val context = LocalContext.current
    val isTc = ticketType == "TC_SERVICE"
    var search by remember { mutableStateOf("") }
    var modeFilter by remember { mutableStateOf("ALL") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var showDashboard by remember { mutableStateOf(false) }

    var editingJob by remember { mutableStateOf<JobTicket?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var collectDueJob by remember { mutableStateOf<JobTicket?>(null) }

    val typedJobs = remember(state.jobs, ticketType) {
        state.jobs.filter { it.ticketType == ticketType }
    }

    val filtered = remember(typedJobs, search, modeFilter, statusFilter) {
        val q = search.trim().lowercase()
        typedJobs.filter { j ->
            val matchMode = modeFilter == "ALL" || j.jobMode == modeFilter
            val matchStatus = statusFilter == "ALL" || j.status == statusFilter
            val matchQ = q.isBlank() ||
                j.customer.lowercase().contains(q) ||
                j.phone.contains(q) ||
                j.model.lowercase().contains(q) ||
                j.fault.lowercase().contains(q) ||
                j.supplierName.lowercase().contains(q)
            matchMode && matchStatus && matchQ
        }
    }

    Scaffold(
        floatingActionButton = {
            if (state.role.hasPerm("canAdd")) {
                FloatingActionButton(
                    onClick = {
                        editingJob = JobTicket(
                            ticketType = ticketType,
                            jobMode = if (isTc) "SUBMIT" else "PICKUP",
                            status = if (isTc) "TC_SERVICE" else "PROCESSING",
                            date = DateUtils.today(),
                            time = DateUtils.nowTime()
                        )
                        showForm = true
                    },
                    modifier = Modifier.testTag("add_job_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = if (isTc) "Add TC Service" else "Add Service Job")
                }
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SearchFieldRow(
                    query = search,
                    onQueryChange = { search = it },
                    placeholder = if (isTc) "Search TC customer, supplier, model…" else "Search customer, phone, model, fault…"
                )
            }

            item {
                val modes = if (isTc) listOf("ALL", "SUBMIT", "COLLECT") else listOf("ALL", "PICKUP", "DELIVERY")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    modes.forEach { m ->
                        FilterChip(
                            selected = modeFilter == m,
                            onClick = { modeFilter = m },
                            label = { Text(m) }
                        )
                    }
                    if (state.role.hasPerm("dashboards")) {
                        FilterChip(
                            selected = showDashboard,
                            onClick = { showDashboard = !showDashboard },
                            label = { Text("Dashboard") }
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("ALL", "PROCESSING", "TC_SERVICE", "COMPLETE", "FAILED").forEach { st ->
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = st },
                            label = { Text(st) }
                        )
                    }
                }
            }

            if (showDashboard) {
                item {
                    val totBill = typedJobs.sumOf { it.totalEffectiveBill }
                    val totPaid = typedJobs.sumOf { it.totalPaid }
                    val totDue = typedJobs.sumOf { it.dueAmount }
                    val profit = typedJobs.sumOf { maxOf(0.0, it.totalEffectiveBill - it.totalCost) }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            KpiTile("Total Bill", MoneyFormat.inr(totBill), "${typedJobs.size} Tickets", MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                            KpiTile("Collected", MoneyFormat.inr(totPaid), "Due ${MoneyFormat.inr(totDue)}", ShopColors.EmeraldIn, modifier = Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            KpiTile("Est. Profit", MoneyFormat.inr(profit), "After parts cost", MaterialTheme.colorScheme.secondary, modifier = Modifier.weight(1f))
                            KpiTile("Completed", "${typedJobs.count { it.status == "COMPLETE" }}", "${typedJobs.count { it.status == "PROCESSING" }} Processing", ShopColors.CyanInfo, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyModuleCard(
                        title = if (isTc) "No TC Service Tickets" else "No Repair Jobs Found",
                        subtitle = "Tap + to create a new ticket with parts, pattern lock, and payment tracking.",
                        icon = Icons.Default.Build
                    )
                }
            } else {
                items(filtered, key = { it.id }) { job ->
                    JobTicketCard(
                        job = job,
                        canEdit = state.role.hasPerm("canEdit"),
                        canDelete = state.role.isOwner || state.role.hasPerm("canDelete"),
                        onEdit = {
                            editingJob = job
                            showForm = true
                        },
                        onCollectDue = { collectDueJob = job },
                        onDelete = { viewModel.deleteJob(job) },
                        onCall = { ShareAndDialHelper.dialPhone(context, job.phone) },
                        onWhatsAppReady = {
                            val msg = "Namaste ${job.customer}, your ${job.model} repair is ${job.status}. Total Bill: ${MoneyFormat.inr(job.totalEffectiveBill)}, Balance Due: ${MoneyFormat.inr(job.dueAmount)}. - ${state.meta.settings.shopName}"
                            ShareAndDialHelper.openWhatsApp(context, job.phone, msg)
                        },
                        onSharePdf = {
                            val file = PdfReportGenerator.generateJobSlipPdf(context, job, state.meta.settings.shopName)
                            ShareAndDialHelper.shareFile(context, file, "application/pdf", "Share Job Slip PDF")
                        }
                    )
                }
            }
        }
    }

    if (showForm && editingJob != null) {
        JobFormDialog(
            initial = editingJob!!,
            stockList = state.stock,
            canSelectStock = state.role.hasPerm("selectStock"),
            uploadPhoto = viewModel::uploadPhotoDataUrl,
            resolvePhoto = viewModel::resolvePhotoDataUrl,
            onDismiss = { showForm = false },
            onSave = { saved ->
                viewModel.saveJob(saved)
                showForm = false
            }
        )
    }

    if (collectDueJob != null) {
        CollectJobDueDialog(
            job = collectDueJob!!,
            onDismiss = { collectDueJob = null },
            onConfirm = { amt, mode, cashP, onlineP ->
                viewModel.collectJobDue(collectDueJob!!, amt, mode, cashP, onlineP)
                collectDueJob = null
            }
        )
    }
}

@Composable
private fun JobTicketCard(
    job: JobTicket,
    canEdit: Boolean,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onCollectDue: () -> Unit,
    onDelete: () -> Unit,
    onCall: () -> Unit,
    onWhatsAppReady: () -> Unit,
    onSharePdf: () -> Unit
) {
    val statusColor = when (job.status) {
        "COMPLETE" -> ShopColors.EmeraldIn
        "FAILED" -> ShopColors.CrimsonOut
        "TC_SERVICE" -> ShopColors.CyanInfo
        else -> ShopColors.AmberWarn
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(job.customer.ifBlank { "Walk-in Customer" }, style = MaterialTheme.typography.titleMedium)
                    Text("${job.model} • ${job.jobMode}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                StatusPill(text = job.status, color = statusColor)
            }

            if (job.fault.isNotBlank()) {
                Text("Fault: ${job.fault}", style = MaterialTheme.typography.bodySmall)
            }
            if (job.supplierName.isNotBlank()) {
                Text("TC Supplier: ${job.supplierName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
            if (job.lockPass.isNotBlank() || job.lockPattern.isNotBlank()) {
                Text(
                    "Lock: ${listOfNotNull(job.lockPass.takeIf { it.isNotBlank() }, job.lockPattern.takeIf { it.isNotBlank() }?.let { "Pattern $it" }).joinToString(" | ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Bill: ${MoneyFormat.inr(job.totalEffectiveBill)}", style = MaterialTheme.typography.labelLarge)
                Text("Paid: ${MoneyFormat.inr(job.totalPaid)} (${job.payMode})", style = MaterialTheme.typography.labelMedium, color = ShopColors.EmeraldIn)
                Text(
                    "Due: ${MoneyFormat.inr(job.dueAmount)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (job.dueAmount > 0) ShopColors.CrimsonOut else ShopColors.EmeraldIn
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (job.phone.isNotBlank()) {
                    IconButton(onClick = onCall) {
                        Icon(Icons.Default.Call, contentDescription = "Call customer")
                    }
                    IconButton(onClick = onWhatsAppReady) {
                        Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "Send WhatsApp status", tint = ShopColors.EmeraldIn)
                    }
                }
                IconButton(onClick = onSharePdf) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = "Generate PDF job slip")
                }
                if (job.dueAmount > 0 && canEdit) {
                    OutlinedButton(onClick = onCollectDue, modifier = Modifier.height(48.dp)) {
                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Collect Due")
                    }
                }
                Spacer(Modifier.weight(1f))
                if (canEdit) {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit job")
                    }
                }
                if (canDelete) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete job", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun JobFormDialog(
    initial: JobTicket,
    stockList: List<StockItem>,
    canSelectStock: Boolean,
    uploadPhoto: suspend (String) -> String?,
    resolvePhoto: suspend (String) -> String?,
    onDismiss: () -> Unit,
    onSave: (JobTicket) -> Unit
) {
    val isTc = initial.ticketType == "TC_SERVICE"
    var customer by remember { mutableStateOf(initial.customer) }
    var phone by remember { mutableStateOf(initial.phone) }
    var supplierName by remember { mutableStateOf(initial.supplierName) }
    var model by remember { mutableStateOf(initial.model) }
    var fault by remember { mutableStateOf(initial.fault) }
    var jobMode by remember { mutableStateOf(initial.jobMode) }
    var status by remember { mutableStateOf(initial.status) }
    var billStr by remember { mutableStateOf(if (initial.bill > 0) initial.bill.toInt().toString() else "") }
    var costStr by remember { mutableStateOf(if (initial.cost > 0) initial.cost.toInt().toString() else "") }
    var paidStr by remember { mutableStateOf(if (initial.totalPaid > 0) initial.totalPaid.toInt().toString() else "") }
    var payMode by remember { mutableStateOf(initial.payMode) }
    var cashStr by remember { mutableStateOf(if (initial.cashPaid > 0) initial.cashPaid.toInt().toString() else "") }
    var onlineStr by remember { mutableStateOf(if (initial.onlinePaid > 0) initial.onlinePaid.toInt().toString() else "") }
    var lockPass by remember { mutableStateOf(initial.lockPass) }
    var lockPattern by remember { mutableStateOf(initial.lockPattern) }
    var warrantyStr by remember { mutableStateOf(if (initial.warrantyDays > 0) initial.warrantyDays.toString() else "") }
    var photoRef by remember { mutableStateOf(initial.photoRef) }
    var addIns by remember { mutableStateOf(initial.addIns) }
    var showStockPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) (if (isTc) "New TC Service" else "New Service Job") else "Edit Ticket") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val modes = if (isTc) listOf("SUBMIT", "COLLECT") else listOf("PICKUP", "DELIVERY")
                    modes.forEach { m ->
                        FilterChip(selected = jobMode == m, onClick = { jobMode = m }, label = { Text(m) })
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("PROCESSING", "TC_SERVICE", "COMPLETE", "FAILED").forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                    }
                }
                OutlinedTextField(value = customer, onValueChange = { customer = it }, label = { Text("Customer Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                if (isTc) {
                    OutlinedTextField(value = supplierName, onValueChange = { supplierName = it }, label = { Text("TC Supplier / Lab Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Phone Model *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = fault, onValueChange = { fault = it }, label = { Text("Problem / Fault") }, modifier = Modifier.fillMaxWidth())

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = billStr, onValueChange = { billStr = it }, label = { Text("Bill (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = costStr, onValueChange = { costStr = it }, label = { Text("Parts Cost (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = paidStr, onValueChange = { paidStr = it }, label = { Text("Advance / Paid (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CASH", "ONLINE", "SPLIT").forEach { pm ->
                        FilterChip(selected = payMode == pm, onClick = { payMode = pm }, label = { Text(pm) })
                    }
                }
                if (payMode == "SPLIT") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = cashStr, onValueChange = { cashStr = it }, label = { Text("Cash ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = onlineStr, onValueChange = { onlineStr = it }, label = { Text("Online ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                }

                if (canSelectStock) {
                    OutlinedButton(onClick = { showStockPicker = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Spare from Stock (${addIns.size})")
                    }
                    addIns.forEach { a ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("• ${a.name} (x${a.qty}) ${MoneyFormat.inr(a.amount)}", style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { addIns = addIns.filterNot { it.id == a.id } }) { Text("Remove") }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = lockPass, onValueChange = { lockPass = it }, label = { Text("Lock PIN/Pass") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = warrantyStr, onValueChange = { warrantyStr = it }, label = { Text("Warranty Days") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }

                PatternLockPad(patternValue = lockPattern, onPatternChange = { lockPattern = it })
                PhotoAttachField(photoRef = photoRef, onPhotoUploaded = { photoRef = it }, uploadPhoto = uploadPhoto, resolvePhoto = resolvePhoto)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (customer.isBlank() || model.isBlank()) return@Button
                    val paid = paidStr.toDoubleOrNull() ?: 0.0
                    onSave(
                        initial.copy(
                            customer = customer.trim(),
                            phone = phone.trim(),
                            supplierName = supplierName.trim(),
                            model = model.trim(),
                            fault = fault.trim(),
                            jobMode = jobMode,
                            status = status,
                            bill = billStr.toDoubleOrNull() ?: 0.0,
                            cost = costStr.toDoubleOrNull() ?: 0.0,
                            advance = paid,
                            paid = paid,
                            payMode = payMode,
                            cashPaid = cashStr.toDoubleOrNull() ?: 0.0,
                            onlinePaid = onlineStr.toDoubleOrNull() ?: 0.0,
                            lockPass = lockPass.trim(),
                            lockPattern = lockPattern,
                            warrantyDays = warrantyStr.toIntOrNull() ?: 0,
                            photoRef = photoRef,
                            addIns = addIns
                        )
                    )
                },
                modifier = Modifier.height(48.dp).testTag("save_job_button")
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Ticket")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Cancel") }
        }
    )

    if (showStockPicker) {
        StockPickerDialog(
            stockList = stockList,
            onSelect = { item ->
                addIns = addIns + JobAddIn(
                    id = IdGen.next("AI"),
                    name = item.name,
                    amount = item.sellPrice,
                    stockId = item.id,
                    qty = 1,
                    cost = item.buyPrice
                )
            },
            onDismiss = { showStockPicker = false }
        )
    }
}

@Composable
private fun CollectJobDueDialog(
    job: JobTicket,
    onDismiss: () -> Unit,
    onConfirm: (Double, String, Double, Double) -> Unit
) {
    var amtStr by remember { mutableStateOf(job.dueAmount.toInt().toString()) }
    var payMode by remember { mutableStateOf("CASH") }
    var cashStr by remember { mutableStateOf("") }
    var onlineStr by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Collect Balance Due") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${job.customer} (${job.model})\nRemaining Due: ${MoneyFormat.inr(job.dueAmount)}", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = amtStr,
                    onValueChange = { amtStr = it },
                    label = { Text("Amount Collecting Now (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CASH", "ONLINE", "SPLIT").forEach { pm ->
                        FilterChip(selected = payMode == pm, onClick = { payMode = pm }, label = { Text(pm) })
                    }
                }
                if (payMode == "SPLIT") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = cashStr, onValueChange = { cashStr = it }, label = { Text("Cash ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = onlineStr, onValueChange = { onlineStr = it }, label = { Text("Online ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amtStr.toDoubleOrNull() ?: 0.0
                    if (amt > 0) onConfirm(amt, payMode, cashStr.toDoubleOrNull() ?: 0.0, onlineStr.toDoubleOrNull() ?: 0.0)
                },
                modifier = Modifier.height(48.dp)
            ) { Text("Record Payment") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Cancel") }
        }
    )
}
