package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.CashEntry
import com.example.model.CashbookMath
import com.example.model.DateUtils
import com.example.model.MoneyFormat
import com.example.model.StockItem
import com.example.ui.components.EmptyModuleCard
import com.example.ui.components.KpiTile
import com.example.ui.components.PhotoAttachField
import com.example.ui.components.PinVerifyDialog
import com.example.ui.components.SearchFieldRow
import com.example.ui.components.StatusPill
import com.example.ui.components.StockPickerDialog
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.ShopColors
import com.example.util.PdfReportGenerator
import com.example.util.ShareAndDialHelper
import com.example.viewmodel.ShopUiState
import com.example.viewmodel.ShopViewModel

@Composable
fun CashbookScreen(
    state: ShopUiState,
    viewModel: ShopViewModel
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf(DateUtils.today()) }
    var showAllDates by remember { mutableStateOf(false) }

    var entryFormType by remember { mutableStateOf<String?>(null) }
    var editingEntry by remember { mutableStateOf<CashEntry?>(null) }
    var showReportDialog by remember { mutableStateOf(false) }
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val totals = remember(state.cashEntries) { CashbookMath.computeTotals(state.cashEntries) }
    val dayBreakdown = remember(state.cashEntries, selectedDate) {
        CashbookMath.buildDailyBreakdown(state.cashEntries, selectedDate, selectedDate).firstOrNull()
    }

    val visibleEntries = remember(state.cashEntries, search, selectedDate, showAllDates) {
        val q = search.trim().lowercase()
        state.cashEntries.filter { e ->
            val matchDate = showAllDates || e.date == selectedDate
            val matchQ = q.isBlank() || e.desc.lowercase().contains(q) || e.mode.lowercase().contains(q)
            matchDate && matchQ
        }
    }

    fun guardPin(action: () -> Unit) {
        if (state.isPinCurrentlyUnlocked) action()
        else pendingPinAction = action
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiTile(
                    title = "Total Balance",
                    value = MoneyFormat.inr(totals.totalBalance),
                    subtitle = "Cash ${MoneyFormat.inr(totals.cashBalance)} • UPI ${MoneyFormat.inr(totals.onlineBalance)}",
                    accentColor = ShopColors.EmeraldIn,
                    modifier = Modifier.weight(1f)
                )
                KpiTile(
                    title = "Today Profit",
                    value = MoneyFormat.inr(totals.todayProfit),
                    subtitle = "IN ${MoneyFormat.inr(totals.todayIn)} • OUT ${MoneyFormat.inr(totals.todayOut)}",
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (state.role.hasPerm("canAdd")) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { editingEntry = null; entryFormType = "IN" },
                        colors = ButtonDefaults.buttonColors(containerColor = ShopColors.EmeraldIn),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("cash_in_button")
                    ) { Text("+ Cash IN") }
                    Button(
                        onClick = { editingEntry = null; entryFormType = "OUT" },
                        colors = ButtonDefaults.buttonColors(containerColor = ShopColors.CrimsonOut),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("cash_out_button")
                    ) { Text("- Cash OUT") }
                    OutlinedButton(
                        onClick = { showReportDialog = true },
                        modifier = Modifier.height(48.dp).testTag("cash_report_button")
                    ) {
                        Icon(Icons.Default.Assessment, contentDescription = "Cashbook Report", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = !showAllDates, onClick = { showAllDates = false }, label = { Text(DateUtils.formatPretty(selectedDate)) })
                FilterChip(selected = showAllDates, onClick = { showAllDates = true }, label = { Text("All Dates") })
                Spacer(Modifier.weight(1f))
                if (dayBreakdown != null && !showAllDates) {
                    Text(
                        "Open ${MoneyFormat.inr(dayBreakdown.opening)} → Close ${MoneyFormat.inr(dayBreakdown.closing)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            SearchFieldRow(query = search, onQueryChange = { search = it }, placeholder = "Search description or Cash/Online…")
        }

        if (visibleEntries.isEmpty()) {
            item {
                EmptyModuleCard(
                    title = "No Cash Entries",
                    subtitle = "Use + Cash IN or - Cash OUT to record counter cash or UPI transactions.",
                    icon = Icons.Default.AccountBalanceWallet
                )
            }
        } else {
            items(visibleEntries, key = { it.id }) { e ->
                val isIn = e.type == "IN"
                val tint = if (isIn) ShopColors.EmeraldIn else ShopColors.CrimsonOut
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(text = "${e.type} • ${e.mode}", color = tint)
                                if (e.profit > 0) StatusPill(text = "Profit ${MoneyFormat.inr(e.profit)}", color = MaterialTheme.colorScheme.primary)
                            }
                            Text(e.desc.ifBlank { e.category }, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${DateUtils.formatPretty(e.date)} ${e.time} • By ${e.enteredBy.ifBlank { "Owner" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = (if (isIn) "+" else "-") + MoneyFormat.inr(e.amt),
                                style = MaterialTheme.typography.titleMedium,
                                color = tint,
                                fontWeight = FontWeight.Bold
                            )
                            Row {
                                if (state.role.hasPerm("canEdit")) {
                                    IconButton(onClick = {
                                        guardPin {
                                            editingEntry = e
                                            entryFormType = e.type
                                        }
                                    }) { Icon(Icons.Default.Edit, contentDescription = "Edit cash entry") }
                                }
                                if (state.role.isOwner || state.role.hasPerm("canDelete")) {
                                    IconButton(onClick = {
                                        guardPin { viewModel.deleteCashEntry(e) }
                                    }) { Icon(Icons.Default.Delete, contentDescription = "Delete cash entry", tint = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (entryFormType != null) {
        CashEntryFormDialog(
            type = entryFormType!!,
            initial = editingEntry,
            stockList = state.stock,
            canSelectStock = state.role.hasPerm("selectStock"),
            uploadPhoto = viewModel::uploadPhotoDataUrl,
            resolvePhoto = viewModel::resolvePhotoDataUrl,
            onDismiss = { entryFormType = null; editingEntry = null },
            onSave = { entry, stk, qty ->
                viewModel.saveCashEntry(entry, stk, qty)
                entryFormType = null
                editingEntry = null
            }
        )
    }

    if (showReportDialog) {
        CashbookReportDialog(
            entries = state.cashEntries,
            onDismiss = { showReportDialog = false },
            onExportPdf = { from, to ->
                val pdf = PdfReportGenerator.generateCashbookReportPdf(context, state.meta.settings.shopName, from, to, state.cashEntries)
                ShareAndDialHelper.shareFile(context, pdf, "application/pdf", "Share Cashbook Report PDF")
            }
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

private fun evalCashExpression(raw: String): Double? {
    var clean = raw.replace("×", "*").replace("÷", "/").replace("−", "-").trim()
    while (clean.isNotEmpty() && clean.last() in "+-*/.") {
        clean = clean.dropLast(1)
    }
    if (clean.isBlank()) return null
    return runCatching {
        val tokens = mutableListOf<String>()
        var num = StringBuilder()
        clean.forEachIndexed { idx, ch ->
            if (ch.isDigit() || ch == '.' || (ch == '-' && (idx == 0 || clean[idx - 1] in "+-*/"))) {
                num.append(ch)
            } else if (ch in "+-*/") {
                if (num.isNotEmpty()) {
                    tokens.add(num.toString())
                    num = StringBuilder()
                }
                tokens.add(ch.toString())
            }
        }
        if (num.isNotEmpty()) tokens.add(num.toString())
        if (tokens.isEmpty()) return null

        val afterMul = mutableListOf<String>()
        var i = 0
        while (i < tokens.size) {
            val t = tokens[i]
            if ((t == "*" || t == "/") && afterMul.isNotEmpty() && i + 1 < tokens.size) {
                val left = afterMul.removeAt(afterMul.lastIndex).toDouble()
                val right = tokens[i + 1].toDouble()
                val res = if (t == "*") left * right else if (right != 0.0) left / right else 0.0
                afterMul.add(res.toString())
                i += 2
            } else {
                afterMul.add(t)
                i++
            }
        }
        var acc = afterMul.first().toDouble()
        var j = 1
        while (j + 1 < afterMul.size) {
            val op = afterMul[j]
            val rhs = afterMul[j + 1].toDouble()
            acc = if (op == "+") acc + rhs else acc - rhs
            j += 2
        }
        acc.takeIf { it.isFinite() && it >= 0.0 }
    }.getOrNull()
}

private fun formatCalcNumber(value: Double): String {
    return if (value % 1.0 == 0.0) value.toLong().toString() else String.format(java.util.Locale("en", "IN"), "%.2f", value)
}

@Composable
private fun CashEntryFormDialog(
    type: String,
    initial: CashEntry?,
    stockList: List<StockItem>,
    canSelectStock: Boolean,
    uploadPhoto: suspend (String) -> String?,
    resolvePhoto: suspend (String) -> String?,
    onDismiss: () -> Unit,
    onSave: (CashEntry, StockItem?, Int) -> Unit
) {
    val isIn = type == "IN"
    val modeColor = if (isIn) ShopColors.EmeraldIn else ShopColors.CrimsonOut
    var expr by remember {
        mutableStateOf(
            initial?.amt?.takeIf { it > 0.0 }?.let { formatCalcNumber(it) }.orEmpty()
        )
    }
    var memory by remember { mutableDoubleStateOf(0.0) }
    var desc by remember { mutableStateOf(initial?.desc.orEmpty()) }
    var mode by remember { mutableStateOf(initial?.mode ?: "CASH") }
    var cashStr by remember { mutableStateOf(initial?.cashAmt?.takeIf { it > 0 }?.let { formatCalcNumber(it) }.orEmpty()) }
    var onlineStr by remember { mutableStateOf(initial?.onlineAmt?.takeIf { it > 0 }?.let { formatCalcNumber(it) }.orEmpty()) }
    var dateStr by remember { mutableStateOf(initial?.date ?: DateUtils.today()) }
    var photoRef by remember { mutableStateOf(initial?.photoRef.orEmpty()) }
    var selectedStock by remember { mutableStateOf<StockItem?>(null) }
    var stockQtyStr by remember { mutableStateOf("1") }
    var showStockPicker by remember { mutableStateOf(false) }

    val evaluatedAmount = remember(expr, mode, cashStr, onlineStr) {
        if (mode == "SPLIT") {
            val splitSum = (cashStr.toDoubleOrNull() ?: 0.0) + (onlineStr.toDoubleOrNull() ?: 0.0)
            if (splitSum > 0.0) splitSum else (evalCashExpression(expr) ?: 0.0)
        } else {
            evalCashExpression(expr) ?: 0.0
        }
    }

    fun handleKey(key: String) {
        when (key) {
            "C" -> expr = ""
            "⌫" -> if (expr.isNotEmpty()) expr = expr.dropLast(1)
            "M+" -> memory += evaluatedAmount
            "M-" -> memory -= evaluatedAmount
            "=" -> {
                val res = evalCashExpression(expr)
                if (res != null) expr = formatCalcNumber(res)
            }
            "÷", "×", "−", "+" -> {
                if (expr.isNotEmpty() && expr.last().toString() !in listOf("÷", "×", "−", "+", "-", "*", "/")) {
                    expr += key
                }
            }
            "." -> {
                val tail = expr.takeLastWhile { it.isDigit() || it == '.' }
                if (!tail.contains('.')) {
                    expr += if (tail.isEmpty()) "0." else "."
                }
            }
            else -> {
                expr = if (expr == "0") key else expr + key
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 16.dp)
                .widthIn(max = 440.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                // calc-header (in-mode green / out-mode red tint)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(modeColor.copy(alpha = 0.14f))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isIn) {
                            "← IN entry of ${MoneyFormat.inr(evaluatedAmount)}"
                        } else {
                            "→ OUT entry of ${MoneyFormat.inr(evaluatedAmount)}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = modeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Cash Entry Modal",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // calc-amt-box
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (evaluatedAmount > 0.0) MoneyFormat.inr(evaluatedAmount) else "₹ Enter amount",
                                    fontFamily = OrbitronFamily,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = modeColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val hintParts = buildList {
                                    if (expr.isNotBlank()) add(expr)
                                    if (memory != 0.0) add("M: ${MoneyFormat.inr(memory)}")
                                }
                                if (hintParts.isNotEmpty()) {
                                    Text(
                                        text = hintParts.joinToString("  •  "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    expr = ""
                                    memory = 0.0
                                    if (mode == "SPLIT") {
                                        cashStr = ""
                                        onlineStr = ""
                                    }
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("CLEAR", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                            }
                        }
                    }

                    // calc-mode-row: Payment Mode pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Payment Mode",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("CASH" to "Cash", "ONLINE" to "Online", "SPLIT" to "Split").forEach { (key, label) ->
                                val selected = mode == key
                                Surface(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable { mode = key },
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (selected) modeColor else MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) modeColor else MaterialTheme.colorScheme.outline
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (mode == "SPLIT") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = cashStr,
                                onValueChange = { cashStr = it },
                                label = { Text("Cash ₹") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = onlineStr,
                                onValueChange = { onlineStr = it },
                                label = { Text("Online ₹") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Enter details (items, bill no., qty)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = dateStr,
                            onValueChange = { dateStr = it },
                            label = { Text("Date") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (canSelectStock && initial == null) {
                            OutlinedButton(
                                onClick = { showStockPicker = true },
                                modifier = Modifier.height(52.dp)
                            ) {
                                Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(selectedStock?.name?.take(12) ?: "+ Stock", maxLines = 1)
                            }
                        }
                    }

                    if (canSelectStock && initial == null && selectedStock != null) {
                        OutlinedTextField(
                            value = stockQtyStr,
                            onValueChange = { stockQtyStr = it.filter(Char::isDigit) },
                            label = { Text("Stock Qty (${selectedStock?.name})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    PhotoAttachField(
                        photoRef = photoRef,
                        onPhotoUploaded = { photoRef = it },
                        uploadPhoto = uploadPhoto,
                        resolvePhoto = resolvePhoto
                    )

                    // SAVE CTA matching btn-calc-save
                    Button(
                        onClick = {
                            if (evaluatedAmount <= 0.0) return@Button
                            val entry = (initial ?: CashEntry()).copy(
                                type = type,
                                mode = mode,
                                amt = evaluatedAmount,
                                cashAmt = cashStr.toDoubleOrNull() ?: 0.0,
                                onlineAmt = onlineStr.toDoubleOrNull() ?: 0.0,
                                desc = desc.trim(),
                                date = dateStr.trim().ifBlank { DateUtils.today() },
                                photoRef = photoRef
                            )
                            onSave(entry, selectedStock, stockQtyStr.toIntOrNull() ?: 1)
                        },
                        enabled = evaluatedAmount > 0.0,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = modeColor,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("cash_calc_save_button")
                    ) {
                        Text(
                            text = if (initial == null) "SAVE" else "UPDATE",
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )
                    }

                    // keypad-grid matching asi-shop.vercel.app
                    val keypadRows = listOf(
                        listOf("C", "M+", "M-", "⌫"),
                        listOf("7", "8", "9", "÷"),
                        listOf("4", "5", "6", "×"),
                        listOf("1", "2", "3", "−"),
                        listOf("0", ".", "=", "+")
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        keypadRows.forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                row.forEach { key ->
                                    val isOp = key in listOf("÷", "×", "−", "+")
                                    val isFn = key in listOf("C", "M+", "M-", "⌫", "=")
                                    val bg = when {
                                        key == "=" -> modeColor.copy(alpha = 0.22f)
                                        isOp -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        isFn -> MaterialTheme.colorScheme.surfaceVariant
                                        else -> MaterialTheme.colorScheme.background.copy(alpha = 0.6f)
                                    }
                                    val fg = when {
                                        key == "=" -> modeColor
                                        isOp -> MaterialTheme.colorScheme.primary
                                        key == "C" -> ShopColors.CrimsonOut
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { handleKey(key) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = bg,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = key,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = fg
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

    if (showStockPicker) {
        StockPickerDialog(
            stockList = stockList,
            onSelect = { item ->
                selectedStock = item
                if (expr.isBlank() && item.sellPrice > 0) expr = formatCalcNumber(item.sellPrice)
                if (desc.isBlank()) desc = item.name
            },
            onDismiss = { showStockPicker = false }
        )
    }
}

@Composable
private fun CashbookReportDialog(
    entries: List<CashEntry>,
    onDismiss: () -> Unit,
    onExportPdf: (String, String) -> Unit
) {
    val today = remember { DateUtils.today() }
    var fromDate by remember { mutableStateOf(today.substring(0, 8) + "01") }
    var toDate by remember { mutableStateOf(today) }
    val breakdown = remember(entries, fromDate, toDate) {
        CashbookMath.buildDailyBreakdown(entries, fromDate, toDate)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cashbook Date Report") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = fromDate, onValueChange = { fromDate = it }, label = { Text("From") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = toDate, onValueChange = { toDate = it }, label = { Text("To") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Text(
                    "Total IN: ${MoneyFormat.inr(breakdown.sumOf { it.totalIn })}  |  OUT: ${MoneyFormat.inr(breakdown.sumOf { it.totalOut })}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                LazyColumn(modifier = Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(breakdown, key = { it.date }) { d ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(DateUtils.formatPretty(d.date), style = MaterialTheme.typography.bodySmall)
                            Text("IN ${MoneyFormat.inr(d.totalIn)} | OUT ${MoneyFormat.inr(d.totalOut)} | Close ${MoneyFormat.inr(d.closing)}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onExportPdf(fromDate, toDate) }, modifier = Modifier.height(48.dp)) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export PDF")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Close") } }
    )
}
