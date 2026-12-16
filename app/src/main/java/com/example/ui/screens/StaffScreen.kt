package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.DateUtils
import com.example.model.MoneyFormat
import com.example.model.StaffMath
import com.example.model.StaffMember
import com.example.model.StaffPermissions
import com.example.ui.components.EmptyModuleCard
import com.example.ui.components.KpiTile
import com.example.ui.components.StatusPill
import com.example.ui.theme.ShopColors
import com.example.viewmodel.ShopUiState
import com.example.viewmodel.ShopViewModel
import java.util.Locale

@Composable
fun StaffScreen(
    state: ShopUiState,
    viewModel: ShopViewModel
) {
    var selectedStaffId by remember { mutableStateOf<String?>(null) }
    val selectedStaff = remember(state.staff, selectedStaffId) { state.staff.firstOrNull { it.id == selectedStaffId } }

    if (selectedStaff != null) {
        BackHandler { selectedStaffId = null }
        StaffDetailScreen(
            member = selectedStaff,
            isOwner = state.role.isOwner,
            viewModel = viewModel,
            onBack = { selectedStaffId = null }
        )
        return
    }

    var editingStaff by remember { mutableStateOf<StaffMember?>(null) }
    val (year, month) = remember { DateUtils.currentYearMonth() }

    Scaffold(
        floatingActionButton = {
            if (state.role.isOwner) {
                FloatingActionButton(onClick = { editingStaff = StaffMember() }) {
                    Icon(Icons.Default.Add, contentDescription = "Add Staff Member")
                }
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.staff.isEmpty()) {
                item {
                    EmptyModuleCard(
                        title = "No Staff Members Added",
                        subtitle = "Add staff with Google email role permissions, attendance calendar, and salary tracking.",
                        icon = Icons.Default.Groups
                    )
                }
            } else {
                items(state.staff, key = { it.id }) { member ->
                    val sal = remember(member, year, month) { StaffMath.computeMonthSalary(member, year, month) }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().clickable { selectedStaffId = member.id }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(member.name, style = MaterialTheme.typography.titleMedium)
                                    StatusPill(
                                        text = member.accessMode,
                                        color = if (member.accessMode == "FULL") MaterialTheme.colorScheme.primary else ShopColors.CyanInfo
                                    )
                                }
                                Text("${member.roleTitle} • ${member.email.ifBlank { "No login email" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Present: ${sal.presentDays}d | Half: ${sal.halfDays} | Pending Salary: ${MoneyFormat.inr(sal.pendingSalary)}", style = MaterialTheme.typography.labelMedium, color = ShopColors.EmeraldIn)
                            }
                            if (state.role.isOwner) {
                                IconButton(onClick = { editingStaff = member }) { Icon(Icons.Default.Edit, contentDescription = "Edit staff") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingStaff != null) {
        StaffFormDialog(
            initial = editingStaff!!,
            onDismiss = { editingStaff = null },
            onSave = { saved ->
                viewModel.saveStaff(saved)
                editingStaff = null
            }
        )
    }
}

@Composable
private fun StaffDetailScreen(
    member: StaffMember,
    isOwner: Boolean,
    viewModel: ShopViewModel,
    onBack: () -> Unit
) {
    val (year, month) = remember { DateUtils.currentYearMonth() }
    val summary = remember(member, year, month) { StaffMath.computeMonthSalary(member, year, month) }
    val days = remember(year, month) { DateUtils.daysInMonth(year, month) }
    var showPayout by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to staff list") }
            Column(Modifier.weight(1f)) {
                Text(member.name, style = MaterialTheme.typography.titleLarge)
                Text("${member.roleTitle} • ${member.salaryType} ${MoneyFormat.inr(member.baseSalary)}", style = MaterialTheme.typography.bodySmall)
            }
            if (isOwner) {
                IconButton(onClick = { viewModel.deleteStaff(member); onBack() }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete staff", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiTile("Earned This Month", MoneyFormat.inr(summary.earnedSalary), "P:${summary.presentDays} H:${summary.halfDays} PL:${summary.paidLeaveDays}", ShopColors.EmeraldIn, modifier = Modifier.weight(1f))
                    KpiTile("Pending Salary", MoneyFormat.inr(summary.pendingSalary), "Paid: ${MoneyFormat.inr(summary.paidThisMonth)}", ShopColors.AmberWarn, modifier = Modifier.weight(1f))
                }
            }

            if (isOwner) {
                item {
                    Button(onClick = { showPayout = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Icon(Icons.Default.Payments, contentDescription = null)
                        Spacer(Modifier.padding(4.dp))
                        Text("Pay Salary (Syncs to Cashbook OUT)")
                    }
                }
            }

            item {
                Text("Attendance Calendar (Tap day to cycle P → H → A → PL)", style = MaterialTheme.typography.titleSmall)
            }

            item {
                val weeks = (1..days).toList().chunked(7)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    weeks.forEach { rowDays ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowDays.forEach { d ->
                                val dateStr = String.format(Locale.US, "%04d-%02d-%02d", year, month, d)
                                val st = member.attendance[dateStr].orEmpty()
                                val tint = when (st) {
                                    "P" -> ShopColors.EmeraldIn
                                    "H" -> ShopColors.AmberWarn
                                    "A" -> ShopColors.CrimsonOut
                                    "PL" -> ShopColors.CyanInfo
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable(enabled = isOwner) {
                                            val next = when (st) {
                                                "" -> "P"
                                                "P" -> "H"
                                                "H" -> "A"
                                                "A" -> "PL"
                                                else -> ""
                                            }
                                            viewModel.markStaffAttendance(member.id, dateStr, next)
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (st.isNotBlank()) tint.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("$d", style = MaterialTheme.typography.labelSmall)
                                            if (st.isNotBlank()) Text(st, style = MaterialTheme.typography.labelMedium, color = tint, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            repeat(7 - rowDays.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }

    if (showPayout) {
        var amtStr by remember { mutableStateOf(summary.pendingSalary.toInt().takeIf { it > 0 }?.toString().orEmpty()) }
        var note by remember { mutableStateOf("Salary") }
        var payMode by remember { mutableStateOf("CASH") }

        AlertDialog(
            onDismissRequest = { showPayout = false },
            title = { Text("Record Salary Payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amtStr, onValueChange = { amtStr = it }, label = { Text("Amount (₹) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CASH", "ONLINE").forEach { m -> FilterChip(selected = payMode == m, onClick = { payMode = m }, label = { Text(m) }) }
                    }
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amtStr.toDoubleOrNull() ?: 0.0
                        if (amt > 0) {
                            viewModel.recordStaffPayout(member.id, amt, payMode, note)
                            showPayout = false
                        }
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Pay & Record") }
            },
            dismissButton = { TextButton(onClick = { showPayout = false }, modifier = Modifier.height(48.dp)) { Text("Cancel") } }
        )
    }
}

@Composable
private fun StaffFormDialog(
    initial: StaffMember,
    onDismiss: () -> Unit,
    onSave: (StaffMember) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var email by remember { mutableStateOf(initial.email) }
    var phone by remember { mutableStateOf(initial.phone) }
    var roleTitle by remember { mutableStateOf(initial.roleTitle) }
    var salaryType by remember { mutableStateOf(initial.salaryType) }
    var salaryStr by remember { mutableStateOf(if (initial.baseSalary > 0) initial.baseSalary.toInt().toString() else "") }
    var accessMode by remember { mutableStateOf(initial.accessMode) }
    var perms by remember { mutableStateOf(initial.permissions) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Add Staff Member" else "Edit Staff & Permissions") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Staff Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Google Email ID (for Staff Login)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = roleTitle, onValueChange = { roleTitle = it }, label = { Text("Role (e.g., Technician)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("MONTHLY", "DAILY").forEach { st -> FilterChip(selected = salaryType == st, onClick = { salaryType = st }, label = { Text(st) }) }
                }
                OutlinedTextField(value = salaryStr, onValueChange = { salaryStr = it }, label = { Text("Base Salary (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LIMITED", "FULL").forEach { am -> FilterChip(selected = accessMode == am, onClick = { accessMode = am }, label = { Text("$am Access") }) }
                }
                if (accessMode == "LIMITED") {
                    Text("Module Permissions", style = MaterialTheme.typography.labelLarge)
                    @Composable
                    fun permRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
                        Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = onChange)
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    permRow("Service Jobs", perms.jobs) { perms = perms.copy(jobs = it) }
                    permRow("TC Service", perms.tc) { perms = perms.copy(tc = it) }
                    permRow("Khata", perms.khata) { perms = perms.copy(khata = it) }
                    permRow("Stock", perms.stock) { perms = perms.copy(stock = it) }
                    permRow("Cashbook", perms.cash) { perms = perms.copy(cash = it) }
                    permRow("Orders", perms.orders) { perms = perms.copy(orders = it) }
                    permRow("Phone Deals", perms.phones) { perms = perms.copy(phones = it) }
                    permRow("Can Add", perms.canAdd) { perms = perms.copy(canAdd = it) }
                    permRow("Can Edit", perms.canEdit) { perms = perms.copy(canEdit = it) }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) return@Button
                    onSave(
                        initial.copy(
                            name = name.trim(),
                            email = email.trim().lowercase(),
                            phone = phone.trim(),
                            roleTitle = roleTitle.trim(),
                            salaryType = salaryType,
                            baseSalary = salaryStr.toDoubleOrNull() ?: 0.0,
                            accessMode = accessMode,
                            permissions = if (accessMode == "FULL") StaffPermissions.full() else perms
                        )
                    )
                },
                modifier = Modifier.height(48.dp)
            ) { Text("Save Staff") }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Cancel") } }
    )
}
