package com.gosu821.ebook.mentor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gosu821.ebook.ai.AiClient
import com.gosu821.ebook.ai.ChatMessage
import com.gosu821.ebook.ai.ProviderConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File

interface ProviderRepo {
    fun load(): List<ProviderConfig>
    fun save(list: List<ProviderConfig>)
}

@Serializable
data class StoredMessage(val role: String, val text: String)

/** Mentor chat history: one thread per lesson id ("general" when none), saved as JSON in app storage. */
class ChatStore(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = MapSerializer(String.serializer(), ListSerializer(StoredMessage.serializer()))

    fun load(): Map<String, List<StoredMessage>> =
        runCatching { json.decodeFromString(serializer, file.readText()) }.getOrDefault(emptyMap())

    fun save(all: Map<String, List<StoredMessage>>) {
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(serializer, all))
    }
}

data class MentorState(
    val providers: List<ProviderConfig> = emptyList(),
    val providerId: String? = null,
    val model: String = "",
    val thinking: Boolean = false,
    val threads: Map<String, List<StoredMessage>> = emptyMap(),
    val sending: Boolean = false,
    val error: String? = null,
) {
    val provider: ProviderConfig? get() = providers.firstOrNull { it.id == providerId }
}

class MentorViewModel(
    private val providerRepo: ProviderRepo,
    private val ai: AiClient,
    private val chats: ChatStore,
) : ViewModel() {
    private val _state = MutableStateFlow(MentorState())
    val state: StateFlow<MentorState> = _state

    init {
        reloadProviders()
        viewModelScope.launch {
            val threads = withContext(Dispatchers.IO) { chats.load() }
            _state.update { it.copy(threads = threads) }
        }
    }

    fun reloadProviders() {
        val list = providerRepo.load()
        _state.update { s ->
            val pick = list.firstOrNull { it.id == s.providerId } ?: list.firstOrNull()
            s.copy(
                providers = list,
                providerId = pick?.id,
                model = if (pick != null && s.model in pick.models) s.model else pick?.models?.firstOrNull().orEmpty(),
            )
        }
    }

    fun saveProviders(list: List<ProviderConfig>) {
        providerRepo.save(list)
        reloadProviders()
    }

    fun selectProvider(id: String) = _state.update { s ->
        val p = s.providers.firstOrNull { it.id == id }
        s.copy(providerId = id, model = p?.models?.firstOrNull().orEmpty(), thinking = s.thinking && (p?.thinkingSupported ?: false))
    }

    fun selectModel(model: String) = _state.update { it.copy(model = model) }
    fun setThinking(on: Boolean) = _state.update { it.copy(thinking = on) }

    fun clear(threadId: String) {
        _state.update { it.copy(threads = it.threads - threadId, error = null) }
        persist()
    }

    fun send(threadId: String, text: String, system: String) {
        val s = _state.value
        val provider = s.provider ?: run {
            _state.update { it.copy(error = "Chưa có AI provider. Thêm key trong Cài đặt, hoặc dùng nút Hỏi qua app Claude/Gemini.") }
            return
        }
        if (text.isBlank() || s.model.isBlank()) {
            if (s.model.isBlank()) _state.update { it.copy(error = "Chưa chọn model. Thêm tên model cho provider trong Cài đặt.") }
            return
        }
        val history = s.threads[threadId].orEmpty() + StoredMessage("user", text.trim())
        _state.update { it.copy(threads = it.threads + (threadId to history), sending = true, error = null) }
        persist()
        viewModelScope.launch {
            val result = ai.send(provider, s.model, s.thinking, system, history.takeLast(20).map { ChatMessage(it.role, it.text) })
            result.onSuccess { reply ->
                _state.update { st -> st.copy(threads = st.threads + (threadId to (st.threads[threadId].orEmpty() + StoredMessage("assistant", reply))), sending = false) }
                persist()
            }.onFailure { e -> _state.update { it.copy(sending = false, error = e.message) } }
        }
    }

    private fun persist() {
        val snapshot = _state.value.threads
        viewModelScope.launch(Dispatchers.IO) { chats.save(snapshot) }
    }
}
