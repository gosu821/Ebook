package com.gosu821.ebook.mentor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gosu821.ebook.ai.AiClient
import com.gosu821.ebook.sync.GitHubFiles
import com.gosu821.ebook.ai.RateUsage
import com.gosu821.ebook.ai.ChatMessage
import com.gosu821.ebook.ai.Effort
import com.gosu821.ebook.ai.ModelInfo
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
/** Remembers the last quota seen per provider so the ring is not empty after a restart. */
class UsageStore(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = MapSerializer(String.serializer(), RateUsage.serializer())

    fun load(): Map<String, RateUsage> =
        runCatching { json.decodeFromString(serializer, file.readText()) }.getOrDefault(emptyMap())

    fun save(all: Map<String, RateUsage>) {
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(serializer, all))
    }
}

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
    val effort: Effort = Effort.OFF,
    val loadingModels: Boolean = false,
    val threads: Map<String, List<StoredMessage>> = emptyMap(),
    val sending: Boolean = false,
    val error: String? = null,
    /** Quota left per provider id, from the last reply that reported it. */
    val usage: Map<String, RateUsage> = emptyMap(),
    val usageLoading: Boolean = false,
    /** mentor/notes.md left by the Claude chat (read by the mentor). */
    val memoryNotes: String = "",
    val memoryStatus: String? = null,
) {
    val provider: ProviderConfig? get() = providers.firstOrNull { it.id == providerId }
}

class MentorViewModel(
    private val providerRepo: ProviderRepo,
    private val ai: AiClient,
    private val chats: ChatStore,
    private val usageStore: UsageStore? = null,
    private val files: GitHubFiles? = null,
    private val notesFile: File? = null,
    private val token: () -> String? = { null },
) : ViewModel() {
    private var lastLog: String? = null
    private var titles: (String) -> String = { if (it == "general") "Hỏi chung" else it }
    private val _state = MutableStateFlow(MentorState())
    val state: StateFlow<MentorState> = _state

    init {
        reloadProviders()
        viewModelScope.launch {
            val threads = withContext(Dispatchers.IO) { chats.load() }
            val saved = withContext(Dispatchers.IO) { usageStore?.load().orEmpty() }
            val notes = withContext(Dispatchers.IO) { runCatching { notesFile?.readText() }.getOrNull().orEmpty() }
            _state.update { it.copy(threads = threads, usage = saved + it.usage, memoryNotes = it.memoryNotes.ifEmpty { notes }) }
        }
    }

    fun reloadProviders() {
        val list = providerRepo.load()
        _state.update { s ->
            val pick = list.firstOrNull { it.id == s.providerId } ?: list.firstOrNull()
            s.copy(
                providers = list,
                providerId = pick?.id,
                model = pick?.let { modelFor(it) }.orEmpty(),
                effort = pick?.effort ?: Effort.OFF,
            )
        }
    }

    private fun modelFor(p: ProviderConfig): String =
        p.selectedModel?.takeIf { it in p.models } ?: p.models.firstOrNull().orEmpty()

    fun saveProviders(list: List<ProviderConfig>) {
        providerRepo.save(list)
        reloadProviders()
    }

    private fun updateProvider(id: String, change: (ProviderConfig) -> ProviderConfig) {
        saveProviders(_state.value.providers.map { if (it.id == id) change(it) else it })
    }

    fun selectProvider(id: String) {
        _state.update { it.copy(providerId = id) }
        reloadProviders()
        refreshModelsIfEmpty()
    }

    fun selectModel(model: String) {
        val id = _state.value.providerId ?: return
        updateProvider(id) { it.copy(selectedModel = model) }
    }

    fun setEffort(effort: Effort) {
        val id = _state.value.providerId ?: return
        updateProvider(id) { it.copy(effort = effort) }
    }

    /** Asks the provider which models this key can use (used by the provider editor too). */
    suspend fun fetchModels(cfg: ProviderConfig): Result<List<ModelInfo>> = ai.listModels(cfg)

    /** Reloads the model list of the current provider and saves it. */
    fun refreshModels() {
        val p = _state.value.provider ?: return
        if (p.apiKey.isBlank()) return
        _state.update { it.copy(loadingModels = true, error = null) }
        viewModelScope.launch {
            ai.listModels(p).onSuccess { list ->
                updateProvider(p.id) { it.copy(models = list.map { m -> m.id }, modelNames = list.associate { m -> m.id to m.name }) }
            }.onFailure { e -> _state.update { it.copy(error = e.message) } }
            _state.update { it.copy(loadingModels = false) }
        }
    }

    fun refreshModelsIfEmpty() {
        val p = _state.value.provider ?: return
        if (p.models.isEmpty() && !_state.value.loadingModels) refreshModels()
    }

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
            if (s.model.isBlank()) _state.update { it.copy(error = "Chưa có model. Bấm chọn model ở trên để tải danh sách từ provider.") }
            return
        }
        val history = s.threads[threadId].orEmpty() + StoredMessage("user", text.trim())
        _state.update { it.copy(threads = it.threads + (threadId to history), sending = true, error = null) }
        persist()
        viewModelScope.launch {
            val result = ai.send(provider, s.model, s.effort, system, history.takeLast(20).map { ChatMessage(it.role, it.text) }) { u ->
                setUsage(provider.id, u)
            }
            result.onSuccess { reply ->
                _state.update { st -> st.copy(threads = st.threads + (threadId to (st.threads[threadId].orEmpty() + StoredMessage("assistant", reply))), sending = false) }
                persist()
                syncMemory(token(), titles)
            }.onFailure { e -> _state.update { it.copy(sending = false, error = e.message) } }
        }
    }

    /**
     * Two-way mentor memory through the private repo: pulls mentor/notes.md (written by the Claude chat)
     * and pushes mentor/log.md (the in-app chats). Safe to call often; the log is only written when it changed.
     */
    fun syncMemory(token: String?, titleOf: (String) -> String) {
        titles = titleOf
        val gh = files ?: return
        if (token.isNullOrBlank()) return
        viewModelScope.launch {
            val msg = withContext(Dispatchers.IO) {
                runCatching {
                    val notes = gh.read(token, MentorMemory.NOTES_PATH)?.text.orEmpty()
                    notesFile?.let { f -> f.parentFile?.mkdirs(); f.writeText(notes) }
                    _state.update { it.copy(memoryNotes = notes) }
                    val log = MentorMemory.renderLog(_state.value.threads, titleOf)
                    if (log != lastLog && _state.value.threads.values.any { it.isNotEmpty() }) {
                        val cur = gh.read(token, MentorMemory.LOG_PATH)
                        val code = gh.write(token, MentorMemory.LOG_PATH, log, cur?.sha, "mentor: log from app")
                        check(code in 200..299) { "ghi nhật ký lỗi $code" }
                        lastLog = log
                    }
                    null
                }.getOrElse { it.message ?: "lỗi" }
            }
            _state.update { it.copy(memoryStatus = msg) }
        }
    }

    private fun setUsage(id: String, u: RateUsage?) {
        if (u == null) return
        _state.update { it.copy(usage = it.usage + (id to u)) }
        val snapshot = _state.value.usage
        viewModelScope.launch(Dispatchers.IO) { usageStore?.save(snapshot) }
    }

    /** Reads the quota with a 1-token call. [force] also refreshes a value we already have. */
    fun refreshUsage(force: Boolean = false) {
        val s = _state.value
        val p = s.provider ?: return
        if (s.usageLoading || s.model.isBlank() || p.apiKey.isBlank()) return
        if (!force && s.usage[p.id] != null) return
        _state.update { it.copy(usageLoading = true) }
        viewModelScope.launch {
            setUsage(p.id, ai.probeUsage(p, s.model))
            _state.update { it.copy(usageLoading = false) }
        }
    }

    private fun persist() {
        val snapshot = _state.value.threads
        viewModelScope.launch(Dispatchers.IO) { chats.save(snapshot) }
    }
}
