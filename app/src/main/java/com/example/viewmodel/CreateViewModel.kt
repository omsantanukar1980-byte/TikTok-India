package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeneratedPostDraft
import com.example.ai.TikTokAiService
import com.example.data.PublishPostRequest
import com.example.data.PublishStage
import com.example.data.VideoRepository
import com.example.model.CreationSourceContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface CreateUiState {
    data object Idle : CreateUiState
    data class Uploading(val progress: Float) : CreateUiState
    data object SavingMetadata : CreateUiState
    data class Success(val videoId: String) : CreateUiState
    data class Error(val message: String, val isStorageConfigError: Boolean = false) : CreateUiState
}

class CreateViewModel(
    private val videoRepository: VideoRepository,
    private val tikTokAiService: TikTokAiService
) : ViewModel() {

    private val _publishState = MutableStateFlow<CreateUiState>(CreateUiState.Idle)
    val publishState: StateFlow<CreateUiState> = _publishState.asStateFlow()

    private val _creationSource = MutableStateFlow<CreationSourceContext>(CreationSourceContext.Standard)
    val creationSource: StateFlow<CreationSourceContext> = _creationSource.asStateFlow()

    private val _aiGenerating = MutableStateFlow(false)
    val aiGenerating: StateFlow<Boolean> = _aiGenerating.asStateFlow()

    fun setCreationSource(source: CreationSourceContext) {
        _creationSource.value = source
    }

    fun clearCreationSource() {
        _creationSource.value = CreationSourceContext.Standard
    }

    fun resetState() {
        _publishState.value = CreateUiState.Idle
    }

    fun generateAiDraftAndCaptions(
        topicOrScript: String,
        soundTitle: String,
        languageName: String,
        onResult: (Result<GeneratedPostDraft>) -> Unit
    ) {
        viewModelScope.launch {
            _aiGenerating.value = true
            val res = tikTokAiService.generatePostDraftAndCaptions(topicOrScript, soundTitle, languageName)
            _aiGenerating.value = false
            onResult(res)
        }
    }

    fun publishPost(request: PublishPostRequest) {
        viewModelScope.launch {
            videoRepository.publishPost(request).collect { stage ->
                _publishState.value = when (stage) {
                    is PublishStage.Uploading -> CreateUiState.Uploading(stage.progress)
                    is PublishStage.SavingMetadata -> CreateUiState.SavingMetadata
                    is PublishStage.Completed -> CreateUiState.Success(stage.videoId)
                    is PublishStage.Failed -> CreateUiState.Error(stage.message, stage.isStorageConfigError)
                }
            }
        }
    }
}
