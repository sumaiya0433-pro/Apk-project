package com.example.viewmodel

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiRepository
import com.example.data.AiResponseChunk
import com.example.model.CashbookMath
import com.example.model.DateUtils
import com.example.model.KhataMath
import com.example.model.MoneyFormat
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val usedFallback: Boolean = false
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Thinking : AiUiState
    data class Error(val message: String) : AiUiState
}

class AiViewModel(
    private val aiRepository: AiRepository = AiRepository()
) : ViewModel() {

    private val _messages = MutableStateFlow(
        listOf(
            ChatMessage(
                id = "welcome",
                fromUser = false,
                text = "Namaste! I am Sumaiya Copilot. Ask me about today's cashbook, pending repair jobs, low stock parts, khata dues, or draft a WhatsApp reminder."
            )
        )
    )
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private var activeJob: Job? = null

    fun sendMessage(prompt: String, shopState: ShopUiState) {
        val clean = prompt.trim()
        if (clean.isBlank()) return

        activeJob?.cancel()
        val userMsg = ChatMessage("u_${System.currentTimeMillis()}", fromUser = true, text = clean)
        val botId = "a_${System.currentTimeMillis()}"
        val placeholderBot = ChatMessage(botId, fromUser = false, text = "", isStreaming = true)

        _messages.update { it + userMsg + placeholderBot }
        _aiState.value = AiUiState.Thinking

        val contextSummary = buildShopContextSummary(shopState)
        activeJob = viewModelScope.launch {
            aiRepository.askShopCopilotStream(clean, contextSummary).collect { chunk ->
                when (chunk) {
                    is AiResponseChunk.Partial -> {
                        _messages.update { list ->
                            list.map { if (it.id == botId) it.copy(text = chunk.text, isStreaming = true) else it }
                        }
                    }
                    is AiResponseChunk.Complete -> {
                        _messages.update { list ->
                            list.map {
                                if (it.id == botId) {
                                    it.copy(text = chunk.fullText, isStreaming = false, usedFallback = chunk.usedFallback)
                                } else it
                            }
                        }
                        _aiState.value = AiUiState.Idle
                    }
                    is AiResponseChunk.Error -> {
                        _messages.update { list ->
                            list.filterNot { it.id == botId && it.text.isBlank() }
                        }
                        _aiState.value = AiUiState.Error(chunk.message)
                    }
                }
            }
        }
    }

    fun clearError() {
        _aiState.value = AiUiState.Idle
    }

    fun clearChat() {
        activeJob?.cancel()
        _aiState.value = AiUiState.Idle
        _messages.value = listOf(
            ChatMessage(
                id = "welcome",
                fromUser = false,
                text = "Chat cleared. Ask anything about Sumaiya Telecom's live shop numbers."
            )
        )
    }

    private fun buildShopContextSummary(s: ShopUiState): String {
        val cash = CashbookMath.computeTotals(s.cashEntries)
        val khata = KhataMath.summarize(s.parties)
        val activeJobs = s.jobs.filter { it.status == "PROCESSING" || it.status == "TC_SERVICE" }
        val completedDueJobs = s.jobs.filter { it.dueAmount > 0.0 }
        val lowStock = s.stock.filter { it.qty <= it.minAlert }
        val openOrders = s.orders.filter { it.status != "Delivery Order" && it.status != "Cancel Order" }

        return buildString {
            appendLine("Shop: ${s.meta.settings.shopName} (Suranjana Cinema Gali, Nandigram)")
            appendLine("Today: ${DateUtils.today()}")
            appendLine("Cashbook Total Balance: ${MoneyFormat.inr(cash.totalBalance)} (Cash ${MoneyFormat.inr(cash.cashBalance)}, Online ${MoneyFormat.inr(cash.onlineBalance)})")
            appendLine("Today IN: ${MoneyFormat.inr(cash.todayIn)}, Today OUT: ${MoneyFormat.inr(cash.todayOut)}, Today Profit: ${MoneyFormat.inr(cash.todayProfit)}")
            appendLine("Active/Pending Jobs: ${activeJobs.size}, Jobs With Due Balance: ${completedDueJobs.size} (Total Due: ${MoneyFormat.inr(completedDueJobs.sumOf { it.dueAmount })})")
            appendLine("Khata Receivable (You Will Get): ${MoneyFormat.inr(khata.youWillGet)}, Payable (You Will Give): ${MoneyFormat.inr(khata.youWillGive)} across ${s.parties.size} parties")
            appendLine("Stock SKUs: ${s.stock.size}, Low Stock Alerts: ${lowStock.size} (${lowStock.take(8).joinToString { "${it.name}:${it.qty}" }})")
            appendLine("Open Orders: ${openOrders.size}, Phone Deals: ${s.phoneDeals.size}, Staff Count: ${s.staff.size}")
        }
    }
}
