package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Whatsapp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.CashbookMath
import com.example.model.DateUtils
import com.example.model.KhataMath
import com.example.model.MoneyFormat
import com.example.ui.theme.ShopColors
import com.example.util.ShareAndDialHelper
import com.example.viewmodel.AiUiState
import com.example.viewmodel.AiViewModel
import com.example.viewmodel.ShopUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsBottomSheet(
    state: ShopUiState,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val cash = remember(state.cashEntries) { CashbookMath.computeTotals(state.cashEntries) }
    val khata = remember(state.parties) { KhataMath.summarize(state.parties) }
    val lowStock = remember(state.stock) { state.stock.filter { it.qty <= it.minAlert } }
    val readyJobs = remember(state.jobs) { state.jobs.filter { it.status == "COMPLETE" && it.phone.isNotBlank() } }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Shop Utility Tools", style = MaterialTheme.typography.titleLarge)

            Button(
                onClick = {
                    val closingText = buildString {
                        appendLine("📊 *${state.meta.settings.shopName} — Daily Closing (${DateUtils.formatPretty(DateUtils.today())})*")
                        appendLine("• Today IN: ${MoneyFormat.inr(cash.todayIn)} (Cash ${MoneyFormat.inr(cash.todayCashIn)}, UPI ${MoneyFormat.inr(cash.todayOnlineIn)})")
                        appendLine("• Today OUT: ${MoneyFormat.inr(cash.todayOut)}")
                        appendLine("• Total Cashbook Balance: ${MoneyFormat.inr(cash.totalBalance)}")
                        appendLine("• Today Est. Profit: ${MoneyFormat.inr(cash.todayProfit)}")
                        appendLine("• Pending Khata Receivable: ${MoneyFormat.inr(khata.youWillGet)}")
                        appendLine("• Low Stock Items: ${lowStock.size}")
                    }
                    ShareAndDialHelper.sharePlainText(context, "Daily Closing Report", closingText)
                },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Share Daily Closing Summary")
            }

            if (lowStock.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        val reorderText = "🛒 *Stock Reorder List (${state.meta.settings.shopName})*\n" +
                            lowStock.joinToString("\n") { "• ${it.name} (${it.category}) — Qty left: ${it.qty}" }
                        ShareAndDialHelper.sharePlainText(context, "Share Reorder List", reorderText)
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.ShoppingCart, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Share Low-Stock Reorder List (${lowStock.size})")
                }
            }

            if (readyJobs.isNotEmpty()) {
                Text("Ready Jobs — Tap to WhatsApp Customer:", style = MaterialTheme.typography.labelLarge)
                LazyColumn(modifier = Modifier.heightIn(max = 200.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(readyJobs.take(10), key = { it.id }) { j ->
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("${j.customer} (${j.model})", style = MaterialTheme.typography.titleSmall)
                                    Text("Due: ${MoneyFormat.inr(j.dueAmount)}", style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = {
                                    val msg = "Namaste ${j.customer}, your ${j.model} is READY for pickup at ${state.meta.settings.shopName}. Total Bill: ${MoneyFormat.inr(j.totalEffectiveBill)}, Balance Due: ${MoneyFormat.inr(j.dueAmount)}."
                                    ShareAndDialHelper.openWhatsApp(context, j.phone, msg)
                                }) {
                                    Icon(Icons.Default.Whatsapp, contentDescription = "Send WhatsApp", tint = ShopColors.EmeraldIn)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiCopilotSheet(
    shopState: ShopUiState,
    aiViewModel: AiViewModel,
    onDismiss: () -> Unit
) {
    val messages by aiViewModel.messages.collectAsStateWithLifecycle()
    val aiState by aiViewModel.aiState.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }

    val quickPrompts = listOf(
        "Summarize today's cash & profit",
        "Which stock items need urgent reorder?",
        "Draft a polite Hinglish due reminder",
        "Check pending repair jobs & dues"
    )

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Sumaiya Shop Copilot", style = MaterialTheme.typography.titleLarge)
                }
                Row {
                    IconButton(onClick = { aiViewModel.clearChat() }) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Clear AI chat")
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close AI Copilot")
                    }
                }
            }

            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                quickPrompts.forEach { p ->
                    FilterChip(
                        selected = false,
                        onClick = { aiViewModel.sendMessage(p, shopState) },
                        label = { Text(p) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { m ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start
                    ) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (m.fromUser) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.fillMaxWidth(0.88f)
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    text = if (m.text.isBlank() && m.isStreaming) "Thinking…" else m.text,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }

            if (aiState is AiUiState.Error) {
                Surface(color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = (aiState as AiUiState.Error).message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Ask Copilot about shop, stock, dues…") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("ai_prompt_input")
                )
                Button(
                    onClick = {
                        if (input.isNotBlank()) {
                            aiViewModel.sendMessage(input, shopState)
                            input = ""
                        }
                    },
                    enabled = aiState !is AiUiState.Thinking,
                    modifier = Modifier.height(52.dp).testTag("ai_send_button")
                ) {
                    if (aiState is AiUiState.Thinking) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send prompt")
                    }
                }
            }
        }
    }
}
