package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiPersona
import com.example.data.AiRepository
import com.example.data.AiTool
import com.example.data.AppDatabase
import com.example.data.AppLanguage
import com.example.data.AppTab
import com.example.data.ChatRepository
import com.example.data.ConversationEntity
import com.example.data.MessageEntity
import com.example.data.PolicyDocType
import com.example.data.ResponseLength
import com.example.data.StructuredIdea
import com.example.data.ThemeMode
import com.example.data.UserPreferences
import com.example.data.UserPreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "SmartBotViewModel"

data class ChatUiState(
    val activeConversationId: Long? = null,
    val selectedPersona: AiPersona = AiPersona.GENERAL,
    val inputText: String = "",
    val attachedImageUri: Uri? = null,
    val attachedBitmap: Bitmap? = null,
    val isLoadingImage: Boolean = false,
    val isStreaming: Boolean = false,
    val streamingText: String = "",
    val transientMessages: List<MessageEntity> = emptyList(),
    val errorMessage: String? = null,
    val statusSnackbar: String? = null,
)

data class ToolUiState(
    val activeTool: AiTool? = null,
    val selectedOption: String = "",
    val inputText: String = "",
    val isGenerating: Boolean = false,
    val outputText: String = "",
    val structuredIdeas: List<StructuredIdea> = emptyList(),
    val errorMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class SmartBotViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val chatRepo = ChatRepository(db.chatDao())
    private val aiRepo = AiRepository()
    private val prefsRepo = UserPreferencesRepository(application)

    private val _activeTab = MutableStateFlow(AppTab.CHAT)
    val activeTab: StateFlow<AppTab> = _activeTab.asStateFlow()

    private val _activePolicyDoc = MutableStateFlow<PolicyDocType?>(null)
    val activePolicyDoc: StateFlow<PolicyDocType?> = _activePolicyDoc.asStateFlow()

    private val _chatState = MutableStateFlow(ChatUiState())
    val chatState: StateFlow<ChatUiState> = _chatState.asStateFlow()

    private val _toolState = MutableStateFlow(ToolUiState())
    val toolState: StateFlow<ToolUiState> = _toolState.asStateFlow()

    private val _historyQuery = MutableStateFlow("")
    val historyQuery: StateFlow<String> = _historyQuery.asStateFlow()

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences(),
    )

    private val activeConvIdFlow = MutableStateFlow<Long?>(null)

    private val persistedMessagesFlow = activeConvIdFlow.flatMapLatest { convId ->
        if (convId == null) flowOf(emptyList()) else chatRepo.observeMessages(convId)
    }

    val currentMessages: StateFlow<List<MessageEntity>> = combine(
        persistedMessagesFlow,
        _chatState,
    ) { persisted, state ->
        if (state.activeConversationId != null) persisted else state.transientMessages
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val filteredConversations: StateFlow<List<ConversationEntity>> = combine(
        chatRepo.conversations,
        _historyQuery,
    ) { list, query ->
        val q = query.trim().lowercase()
        if (q.isEmpty()) list
        else list.filter {
            it.title.lowercase().contains(q) || it.previewText.lowercase().contains(q)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private var chatJob: Job? = null
    private var toolJob: Job? = null
    private var nextTransientId = -1L

    fun selectTab(tab: AppTab) {
        _activeTab.value = tab
        if (tab != AppTab.SETTINGS) _activePolicyDoc.value = null
        if (tab != AppTab.TOOLS) _toolState.update { it.copy(activeTool = null) }
    }

    fun openPolicyDoc(doc: PolicyDocType?) {
        _activePolicyDoc.value = doc
    }

    fun updateInputText(text: String) {
        _chatState.update { it.copy(inputText = text, errorMessage = null) }
    }

    fun selectPersona(persona: AiPersona) {
        _chatState.update { it.copy(selectedPersona = persona) }
        val convId = _chatState.value.activeConversationId
        if (convId != null) {
            viewModelScope.launch {
                chatRepo.updatePersona(convId, persona.id)
            }
        }
    }

    fun attachImage(uri: Uri) {
        viewModelScope.launch {
            _chatState.update { it.copy(isLoadingImage = true, errorMessage = null) }
            val bitmap = AiRepository.loadScaledBitmap(getApplication(), uri)
            if (bitmap != null) {
                _chatState.update {
                    it.copy(
                        attachedImageUri = uri,
                        attachedBitmap = bitmap,
                        isLoadingImage = false,
                    )
                }
            } else {
                _chatState.update {
                    it.copy(
                        isLoadingImage = false,
                        errorMessage = "Could not open that photo. Please pick another image.",
                    )
                }
            }
        }
    }

    fun removeAttachedImage() {
        _chatState.update { it.copy(attachedImageUri = null, attachedBitmap = null) }
    }

    fun startNewChat() {
        chatJob?.cancel()
        activeConvIdFlow.value = null
        _chatState.update {
            ChatUiState(selectedPersona = it.selectedPersona)
        }
        _activeTab.value = AppTab.CHAT
    }

    fun openConversation(conversation: ConversationEntity) {
        chatJob?.cancel()
        activeConvIdFlow.value = conversation.id
        _chatState.update {
            ChatUiState(
                activeConversationId = conversation.id,
                selectedPersona = AiPersona.fromId(conversation.personaId),
            )
        }
        _activeTab.value = AppTab.CHAT
    }

    fun sendMessage(overridePrompt: String? = null, overridePersona: AiPersona? = null) {
        val currentState = _chatState.value
        if (currentState.isStreaming) return

        val prompt = (overridePrompt ?: currentState.inputText).trim()
        val imageBitmap = if (overridePrompt == null) currentState.attachedBitmap else null
        if (prompt.isEmpty() && imageBitmap == null) return

        val displayPrompt = prompt.ifEmpty { "Analyze this photo" }
        val persona = overridePersona ?: currentState.selectedPersona
        val prefs = preferences.value

        _chatState.update {
            it.copy(
                selectedPersona = persona,
                inputText = if (overridePrompt == null) "" else it.inputText,
                attachedImageUri = if (overridePrompt == null) null else it.attachedImageUri,
                attachedBitmap = if (overridePrompt == null) null else it.attachedBitmap,
                isStreaming = true,
                streamingText = "",
                errorMessage = null,
            )
        }

        chatJob = viewModelScope.launch {
            var convId = _chatState.value.activeConversationId
            val historySnapshot: List<MessageEntity>
            try {
                if (prefs.autoSaveHistory) {
                    if (convId == null) {
                        convId = chatRepo.createConversation(
                            title = displayPrompt.take(44),
                            personaId = persona.id,
                        )
                        activeConvIdFlow.value = convId
                        _chatState.update { it.copy(activeConversationId = convId) }
                    }
                    historySnapshot = chatRepo.getMessagesOnce(convId)
                    chatRepo.appendMessage(
                        conversationId = convId,
                        role = "user",
                        content = displayPrompt,
                        hasImage = imageBitmap != null,
                    )
                } else {
                    historySnapshot = _chatState.value.transientMessages
                    val userMsg = MessageEntity(
                        id = nextTransientId--,
                        conversationId = 0L,
                        role = "user",
                        content = displayPrompt,
                        hasImageAttachment = imageBitmap != null,
                    )
                    _chatState.update { it.copy(transientMessages = it.transientMessages + userMsg) }
                }

                val fullReply = aiRepo.streamChatReply(
                    historyMessages = historySnapshot,
                    userPrompt = displayPrompt,
                    attachedImage = imageBitmap,
                    persona = persona,
                    preferences = prefs,
                    onChunk = { accumulated ->
                        _chatState.update { it.copy(streamingText = accumulated) }
                    },
                )

                if (fullReply.isBlank()) {
                    _chatState.update {
                        it.copy(
                            isStreaming = false,
                            streamingText = "",
                            errorMessage = "PR Smartbot AI returned an empty response. Please try again.",
                        )
                    }
                    return@launch
                }

                if (prefs.autoSaveHistory && convId != null) {
                    chatRepo.appendMessage(
                        conversationId = convId,
                        role = "model",
                        content = fullReply,
                    )
                } else {
                    val botMsg = MessageEntity(
                        id = nextTransientId--,
                        conversationId = 0L,
                        role = "model",
                        content = fullReply,
                    )
                    _chatState.update { it.copy(transientMessages = it.transientMessages + botMsg) }
                }

                _chatState.update { it.copy(isStreaming = false, streamingText = "") }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat request timed out", e)
                _chatState.update {
                    it.copy(
                        isStreaming = false,
                        streamingText = "",
                        errorMessage = "Response timed out. Check your connection and try again.",
                    )
                }
            } catch (e: CancellationException) {
                val partial = _chatState.value.streamingText
                if (partial.isNotBlank() && prefs.autoSaveHistory && convId != null) {
                    chatRepo.appendMessage(convId, "model", partial)
                }
                _chatState.update { it.copy(isStreaming = false, streamingText = "") }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation failed", e)
                _chatState.update {
                    it.copy(
                        isStreaming = false,
                        streamingText = "",
                        errorMessage = e.localizedMessage
                            ?: "Unable to reach PR Smartbot AI. Please check your internet connection.",
                    )
                }
            }
        }
    }

    fun stopStreaming() {
        chatJob?.cancel()
        _chatState.update { it.copy(isStreaming = false) }
    }

    fun regenerateLastReply() {
        val lastUserMsg = currentMessages.value.lastOrNull { it.role == "user" } ?: return
        sendMessage(overridePrompt = lastUserMsg.content)
    }

    fun clearError() {
        _chatState.update { it.copy(errorMessage = null) }
    }

    fun consumeSnackbar() {
        _chatState.update { it.copy(statusSnackbar = null) }
    }

    fun showMessage(msg: String) {
        _chatState.update { it.copy(statusSnackbar = msg) }
    }

    fun reportMessage(message: MessageEntity) {
        viewModelScope.launch {
            if (message.id > 0L) {
                chatRepo.markReported(message.id)
            } else {
                _chatState.update { state ->
                    state.copy(
                        transientMessages = state.transientMessages.map {
                            if (it.id == message.id) it.copy(isReported = true) else it
                        }
                    )
                }
            }
            _chatState.update {
                it.copy(statusSnackbar = "Thank you. This AI response has been flagged for review.")
            }
        }
    }

    // --- AI Tools ---
    fun openTool(tool: AiTool?) {
        toolJob?.cancel()
        _toolState.value = ToolUiState(
            activeTool = tool,
            selectedOption = tool?.options?.firstOrNull().orEmpty(),
        )
    }

    fun selectToolOption(option: String) {
        _toolState.update { it.copy(selectedOption = option) }
    }

    fun updateToolInput(text: String) {
        _toolState.update { it.copy(inputText = text, errorMessage = null) }
    }

    fun runActiveTool() {
        val state = _toolState.value
        val tool = state.activeTool ?: return
        val input = state.inputText.trim()
        if (input.isEmpty() || state.isGenerating) return

        toolJob?.cancel()
        _toolState.update {
            it.copy(
                isGenerating = true,
                outputText = "",
                structuredIdeas = emptyList(),
                errorMessage = null,
            )
        }

        val prefs = preferences.value
        toolJob = viewModelScope.launch {
            try {
                if (tool == AiTool.IDEAS) {
                    val ideas = aiRepo.generateStructuredIdeas(
                        option = state.selectedOption,
                        topic = input,
                        preferences = prefs,
                    )
                    _toolState.update {
                        it.copy(
                            isGenerating = false,
                            structuredIdeas = ideas,
                            outputText = ideas.joinToString("\n\n") { item ->
                                "• ${item.title} (${item.tag})\n${item.body}"
                            },
                        )
                    }
                } else {
                    val result = aiRepo.streamToolResponse(
                        tool = tool,
                        option = state.selectedOption,
                        userInput = input,
                        preferences = prefs,
                        onChunk = { accumulated ->
                            _toolState.update { it.copy(outputText = accumulated) }
                        },
                    )
                    if (result.isBlank()) {
                        _toolState.update {
                            it.copy(
                                isGenerating = false,
                                errorMessage = "Model returned an empty response. Try again.",
                            )
                        }
                    } else {
                        _toolState.update { it.copy(isGenerating = false, outputText = result) }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Tool timed out", e)
                _toolState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = "Request timed out. Please try again.",
                    )
                }
            } catch (e: CancellationException) {
                _toolState.update { it.copy(isGenerating = false) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tool failed", e)
                _toolState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = e.localizedMessage ?: "Generation failed. Please try again.",
                    )
                }
            }
        }
    }

    fun continueToolResultInChat() {
        val output = _toolState.value.outputText.trim()
        val tool = _toolState.value.activeTool ?: return
        if (output.isEmpty()) return
        val followUp = "Using this ${tool.title.lowercase()} result, let's refine or expand on it:\n\n$output"
        openTool(null)
        _activeTab.value = AppTab.CHAT
        startNewChat()
        _chatState.update { it.copy(inputText = followUp) }
    }

    // --- History ---
    fun updateHistoryQuery(query: String) {
        _historyQuery.value = query
    }

    fun togglePin(conversation: ConversationEntity) {
        viewModelScope.launch {
            chatRepo.setPinned(conversation.id, !conversation.isPinned)
        }
    }

    fun renameConversation(conversation: ConversationEntity, newTitle: String) {
        viewModelScope.launch {
            chatRepo.renameConversation(conversation.id, newTitle)
        }
    }

    fun deleteConversation(conversation: ConversationEntity) {
        viewModelScope.launch {
            chatRepo.deleteConversation(conversation.id)
            if (_chatState.value.activeConversationId == conversation.id) {
                startNewChat()
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            chatRepo.clearAll()
            startNewChat()
            _chatState.update { it.copy(statusSnackbar = "All local chat history deleted.") }
        }
    }

    suspend fun getExportText(): String = chatRepo.buildExportText()

    // --- Preferences ---
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setResponseLength(length: ResponseLength) {
        viewModelScope.launch { prefsRepo.setResponseLength(length) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefsRepo.setLanguage(language) }
    }

    fun setAutoSaveHistory(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoSaveHistory(enabled) }
    }
}
