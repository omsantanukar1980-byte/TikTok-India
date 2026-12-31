package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiAppSnapshotContext
import com.example.ai.AiStreamEvent
import com.example.ai.TikTokAiService
import com.example.model.AiChatMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "TikTokAiViewModel"

sealed interface AiPromptUiState {
    data object Idle : AiPromptUiState
    data object Loading : AiPromptUiState
    data class Streaming(val partialText: String) : AiPromptUiState
    data class Error(val message: String) : AiPromptUiState
}

class TikTokAiViewModel(
    private val aiService: TikTokAiService
) : ViewModel() {

    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val _promptState = MutableStateFlow<AiPromptUiState>(AiPromptUiState.Idle)
    val promptState: StateFlow<AiPromptUiState> = _promptState.asStateFlow()

    fun sendPrompt(userPrompt: String, contextSnapshot: AiAppSnapshotContext) {
        val clean = userPrompt.trim()
        if (clean.isEmpty() || _promptState.value is AiPromptUiState.Loading || _promptState.value is AiPromptUiState.Streaming) {
            return
        }
        val historyBeforeTurn = _messages.value
        val userMsg = AiChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = clean
        )
        _messages.value = historyBeforeTurn + userMsg

        viewModelScope.launch {
            try {
                var finalReply = ""
                aiService.streamAssistantReply(clean, historyBeforeTurn, contextSnapshot).collect { event ->
                    when (event) {
                        is AiStreamEvent.Loading -> _promptState.value = AiPromptUiState.Loading
                        is AiStreamEvent.Delta -> _promptState.value = AiPromptUiState.Streaming(event.accumulatedText)
                        is AiStreamEvent.Completed -> finalReply = event.finalText
                    }
                }
                val (cleanedText, webHint) = extractWebHint(finalReply)
                _messages.value = _messages.value + AiChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = cleanedText,
                    searchQueryHint = webHint
                )
                _promptState.value = AiPromptUiState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "TikTok AI request timed out", e)
                _promptState.value = AiPromptUiState.Error("TikTok AI timed out after fallback. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "TikTok AI inference failed", e)
                _promptState.value = AiPromptUiState.Error(e.localizedMessage ?: "TikTok AI request failed.")
            }
        }
    }

    fun clearError() {
        if (_promptState.value is AiPromptUiState.Error) {
            _promptState.value = AiPromptUiState.Idle
        }
    }

    fun clearConversation() {
        _messages.value = emptyList()
        _promptState.value = AiPromptUiState.Idle
    }

    companion object {
        fun extractWebHint(raw: String): Pair<String, String?> {
            val lines = raw.lines()
            val hintLine = lines.lastOrNull { it.trim().startsWith("WEB_QUERY:") }
            if (hintLine == null) return raw.trim() to null
            val hint = hintLine.substringAfter("WEB_QUERY:").trim().takeIf { it.isNotBlank() }
            val body = lines.filterNot { it === hintLine }.joinToString("\n").trim()
            return body to hint
        }
    }
}
