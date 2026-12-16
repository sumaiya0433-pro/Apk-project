package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.DateUtils
import com.example.model.ExpenseItem
import com.example.model.InvestmentItem
import com.example.model.LoanItem
import com.example.model.LoanMath
import com.example.model.MoneyFormat
import com.example.ui.components.EmptyModuleCard
import com.example.ui.components.KpiTile
import com.example.ui.components.PinVerifyDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.ShopColors
import com.example.viewmodel.ShopUiState
import com.example.viewmodel.ShopViewModel

@Composable
fun FinanceScreen(
    state: ShopUiState,
    viewModel: ShopViewModel
) {
    var tab by remember { mutableIntStateOf(0) }
    var editingLoan by remember { mutableStateOf<LoanItem?>(null) }
    var editingInv by remember { mutableStateOf<InvestmentItem?>(null) }
    var editingExp by remember { mutableStateOf<ExpenseItem?>(null) }
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun guardPin(action: () -> Unit) {
        if (state.isPinCurrentlyUnlocked) action() else pendingPinAction = action
    }

    Scaffold(
        floatingActionButton = {
            if (state.role.isOwner) {
                FloatingActionButton(
                    onClick = {
                        when (tab) {
                            0 -> editingLoan = LoanItem(startDate = DateUtils.today())
                            1 -> editingInv = InvestmentItem(date = DateUtils.today())
                            else -> editingExp = ExpenseItem(date = DateUtils.today())
                        }
                    }
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Finance Record")
                }
            }
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad)) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Loans (${state.meta.loans.size})") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Invest (${state.meta.investments.size})") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Expenses (${state.meta.expenses.size})") })
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (tab) {
                    0 -> {
                        val totalRem = state.meta.loans.sumOf { LoanMath.calculateMetrics(it).remainingAmount }
                        item {
                            KpiTile("Total Loan Remaining", MoneyFormat.inr(totalRem), "${state.meta.loans.size} active loans", ShopColors.CrimsonOut, modifier = Modifier.fillMaxWidth())
                        }
                        if (state.meta.loans.isEmpty()) {
                            item { EmptyModuleCard("No Loans Tracked", "Add shop/personal EMIs to calculate monthly schedules and balances.", Icons.Default.AccountBalance) }
                        } else {
                            items(state.meta.loans, key = { it.id }) { loan ->
                                val m = remember(loan) { LoanMath.calculateMetrics(loan) }
                                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(loan.name, style = MaterialTheme.typography.titleMedium)
                                                Text("${loan.bankName} • ${loan.category}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            StatusPill(text = "EMI ${MoneyFormat.inr(m.emi)}", color = MaterialTheme.colorScheme.primary)
                                        }
                                        LinearProgressIndicator(
                                            progress = { m.progressFraction },
                                            modifier = Modifier.fillMaxWidth().height(8.dp)
                                        )
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Paid: ${m.paidMonths}/${loan.tenureMonths} mo", style = MaterialTheme.typography.bodySmall)
                                            Text("Rem: ${MoneyFormat.inr(m.remainingAmount)}", style = MaterialTheme.typography.labelLarge, color = ShopColors.CrimsonOut)
                                        }
                                        if (state.role.isOwner) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                                IconButton(onClick = { editingLoan = loan }) { Icon(Icons.Default.Edit, contentDescription = "Edit loan") }
                                                IconButton(onClick = { guardPin { viewModel.deleteLoan(loan.id) } }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete loan", tint = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        val invested = state.meta.investments.sumOf { it.invested }
                        val current = state.meta.investments.sumOf { it.currentValue }
                        item {
                            KpiTile("Portfolio Current Value", MoneyFormat.inr(current), "Invested: ${MoneyFormat.inr(invested)}", ShopColors.EmeraldIn, modifier = Modifier.fillMaxWidth())
                        }
                        if (state.meta.investments.isEmpty()) {
                            item { EmptyModuleCard("No Investments", "Track SIP, Mutual Funds, Stocks, Gold & FD values.", Icons.Default.AccountBalance) }
                        } else {
                            items(state.meta.investments, key = { it.id }) { iv ->
                                val gl = iv.gainLoss
                                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(iv.name, style = MaterialTheme.typography.titleMedium)
                                            Text("${iv.type} • Invested ${MoneyFormat.inr(iv.invested)}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(MoneyFormat.inr(iv.currentValue), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text("${if (gl >= 0) "+" else ""}${MoneyFormat.inr(gl)}", color = if (gl >= 0) ShopColors.EmeraldIn else ShopColors.CrimsonOut, style = MaterialTheme.typography.labelSmall)
                                        }
                                        if (state.role.isOwner) {
                                            IconButton(onClick = { guardPin { viewModel.deleteInvestment(iv.id) } }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete investment", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        val totalExp = state.meta.expenses.sumOf { it.amount }
                        item { KpiTile("Total Recorded Expenses", MoneyFormat.inr(totalExp), "${state.meta.expenses.size} entries", ShopColors.AmberWarn, modifier = Modifier.fillMaxWidth()) }
                        if (state.meta.expenses.isEmpty()) {
                            item { EmptyModuleCard("No Expenses", "Track shop rent, electricity, internet, and maintenance.", Icons.Default.AccountBalance) }
                        } else {
                            items(state.meta.expenses, key = { it.id }) { ex ->
                                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(ex.title, style = MaterialTheme.typography.titleMedium)
                                            Text("${ex.category} • ${DateUtils.formatPretty(ex.date)} • ${ex.payMode}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        Text(MoneyFormat.inr(ex.amount), color = ShopColors.CrimsonOut, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        if (state.role.isOwner) {
                                            IconButton(onClick = { guardPin { viewModel.deleteExpense(ex.id) } }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete expense", tint = MaterialTheme.colorScheme.error)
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

    if (editingLoan != null) {
        var name by remember { mutableStateOf(editingLoan!!.name) }
        var bank by remember { mutableStateOf(editingLoan!!.bankName) }
        var prinStr by remember { mutableStateOf(if (editingLoan!!.principal > 0) editingLoan!!.principal.toInt().toString() else "") }
        var rateStr by remember { mutableStateOf(editingLoan!!.annualRate.toString()) }
        var tenStr by remember { mutableStateOf(editingLoan!!.tenureMonths.toString()) }
        var paidMoStr by remember { mutableStateOf(editingLoan!!.manualPaidMonths.toString()) }
        val previewEmi = LoanMath.computeEmi(prinStr.toDoubleOrNull() ?: 0.0, rateStr.toDoubleOrNull() ?: 12.0, tenStr.toIntOrNull() ?: 12)

        AlertDialog(
            onDismissRequest = { editingLoan = null },
            title = { Text("Save Loan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Loan Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bank, onValueChange = { bank = it }, label = { Text("Bank / Lender") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = prinStr, onValueChange = { prinStr = it }, label = { Text("Principal ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = rateStr, onValueChange = { rateStr = it }, label = { Text("Rate %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = tenStr, onValueChange = { tenStr = it }, label = { Text("Months") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = paidMoStr, onValueChange = { paidMoStr = it }, label = { Text("Paid Mo") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    Text("Estimated Monthly EMI: ${MoneyFormat.inr(previewEmi)}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isBlank()) return@Button
                        viewModel.saveLoan(
                            editingLoan!!.copy(
                                name = name.trim(),
                                bankName = bank.trim(),
                                principal = prinStr.toDoubleOrNull() ?: 0.0,
                                annualRate = rateStr.toDoubleOrNull() ?: 12.0,
                                tenureMonths = tenStr.toIntOrNull() ?: 12,
                                manualPaidMonths = paidMoStr.toIntOrNull() ?: 0
                            )
                        )
                        editingLoan = null
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingLoan = null }, modifier = Modifier.height(48.dp)) { Text("Cancel") } }
        )
    }

    if (editingInv != null) {
        var name by remember { mutableStateOf(editingInv!!.name) }
        var type by remember { mutableStateOf(editingInv!!.type) }
        var invStr by remember { mutableStateOf(if (editingInv!!.invested > 0) editingInv!!.invested.toInt().toString() else "") }
        var curStr by remember { mutableStateOf(if (editingInv!!.currentValue > 0) editingInv!!.currentValue.toInt().toString() else "") }
        AlertDialog(
            onDismissRequest = { editingInv = null },
            title = { Text("Save Investment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Investment Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("SIP", "Mutual Fund", "Stocks", "Other").forEach { t -> FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = invStr, onValueChange = { invStr = it }, label = { Text("Invested ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = curStr, onValueChange = { curStr = it }, label = { Text("Current ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isBlank()) return@Button
                        viewModel.saveInvestment(editingInv!!.copy(name = name.trim(), type = type, invested = invStr.toDoubleOrNull() ?: 0.0, currentValue = curStr.toDoubleOrNull() ?: 0.0))
                        editingInv = null
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingInv = null }, modifier = Modifier.height(48.dp)) { Text("Cancel") } }
        )
    }

    if (editingExp != null) {
        var title by remember { mutableStateOf(editingExp!!.title) }
        var cat by remember { mutableStateOf(editingExp!!.category) }
        var amtStr by remember { mutableStateOf(if (editingExp!!.amount > 0) editingExp!!.amount.toInt().toString() else "") }
        AlertDialog(
            onDismissRequest = { editingExp = null },
            title = { Text("Save Shop Expense") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Expense Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Rent", "Electricity", "Tea/Staff", "Other").forEach { c -> FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c) }) }
                    }
                    OutlinedTextField(value = amtStr, onValueChange = { amtStr = it }, label = { Text("Amount ₹ *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amtStr.toDoubleOrNull() ?: 0.0
                        if (title.isBlank() || amt <= 0) return@Button
                        viewModel.saveExpense(editingExp!!.copy(title = title.trim(), category = cat, amount = amt))
                        editingExp = null
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingExp = null }, modifier = Modifier.height(48.dp)) { Text("Cancel") } }
        )
    }

    if (pendingPinAction != null) {
        PinVerifyDialog(
            onDismiss = { pendingPinAction = null },
            onSubmitPin = { pin ->
                val ok = viewModel.verifyOwnerPin(pin)
                if (ok) pendingPinAction?.invoke()
                ok
            }
        )
    }
}
