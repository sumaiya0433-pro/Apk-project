package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

sealed interface AiResponseChunk {
    data class Partial(val text: String) : AiResponseChunk
    data class Complete(val fullText: String, val usedFallback: Boolean = false) : AiResponseChunk
    data class Error(val message: String) : AiResponseChunk
}

class AiRepository {

    private val systemPrompt = content {
        text(
            """
            You are Sumaiya Copilot, the built-in smart shop manager assistant for Sumaiya Telecom (Suranjana Cinema Gali, Nandigram).
            Help the shop owner and staff analyze live shop telemetry, pending repair jobs, low-stock spares, customer/supplier khata balances, cashbook closing figures, and draft polite WhatsApp/SMS messages in English, Hindi/Hinglish, or Bengali when asked.
            Always rely strictly on the real shop snapshot provided in the prompt context. Never fabricate numbers. Keep answers concise, crisp, and actionable.
            """.trimIndent()
        )
    }

    private val primaryModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                temperature = 0.4f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                temperature = 0.4f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = systemPrompt
        )
    }

    fun askShopCopilotStream(
        userPrompt: String,
        shopContextSummary: String
    ): Flow<AiResponseChunk> = flow {
        val fullPrompt = """
            [LIVE SHOP SNAPSHOT]
            $shopContextSummary

            [USER REQUEST]
            $userPrompt
        """.trimIndent()

        var usedFallback = false
        try {
            val acc = StringBuilder()
            withTimeout(25_000L) {
                primaryModel.generateContentStream(fullPrompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        acc.append(piece)
                        emit(AiResponseChunk.Partial(acc.toString()))
                    }
                }
            }
            if (acc.isBlank()) {
                throw IllegalStateException("Empty model response")
            }
            emit(AiResponseChunk.Complete(acc.toString(), usedFallback = false))
        } catch (e: CancellationException) {
            throw e
        } catch (primaryErr: Exception) {
            if (isNonTransientError(primaryErr)) {
                emit(AiResponseChunk.Error(formatFriendlyError(primaryErr)))
                return@flow
            }
            usedFallback = true
            try {
                val accFallback = StringBuilder()
                withTimeout(35_000L) {
                    fallbackModel.generateContentStream(fullPrompt).collect { chunk ->
                        val piece = chunk.text.orEmpty()
                        if (piece.isNotEmpty()) {
                            accFallback.append(piece)
                            emit(AiResponseChunk.Partial(accFallback.toString()))
                        }
                    }
                }
                if (accFallback.isBlank()) {
                    emit(AiResponseChunk.Error("Assistant returned an empty response. Please try again."))
                } else {
                    emit(AiResponseChunk.Complete(accFallback.toString(), usedFallback = usedFallback))
                }
            } catch (e2: CancellationException) {
                throw e2
            } catch (fallbackErr: Exception) {
                emit(AiResponseChunk.Error(formatFriendlyError(fallbackErr)))
            }
        }
    }

    private fun isNonTransientError(t: Throwable): Boolean {
        val msg = (t.message ?: "").lowercase()
        return msg.contains("permission") || msg.contains("403") || msg.contains("app check") ||
            msg.contains("safety") || msg.contains("blocked") || msg.contains("invalid")
    }

    private fun formatFriendlyError(t: Throwable): String {
        val raw = t.message ?: t.toString()
        return when {
            raw.contains("403") || raw.contains("App Check", ignoreCase = true) ->
                "AI verification failed (App Check attestation). Please ensure Firebase AI Logic & App Check are enabled for this build."
            raw.contains("Timed out", ignoreCase = true) || raw.contains("timeout", ignoreCase = true) ->
                "Request timed out while waiting for Gemini. Check connectivity and try again."
            else -> "AI request failed: $raw"
        }
    }
}
