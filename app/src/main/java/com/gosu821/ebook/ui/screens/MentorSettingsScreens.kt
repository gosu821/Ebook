package com.gosu821.ebook.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.gosu821.ebook.ai.Effort
import com.gosu821.ebook.ui.nav.AssistActions
import com.gosu821.ebook.ai.ModelInfo
import com.gosu821.ebook.ai.PROVIDER_PRESETS
import com.gosu821.ebook.ai.ProviderConfig
import com.gosu821.ebook.ai.ProviderType
import com.gosu821.ebook.mentor.MentorContext
import com.gosu821.ebook.mentor.MentorViewModel
import com.gosu821.ebook.ui.AppViewModel
import com.gosu821.ebook.ui.UiState
import com.gosu821.ebook.ui.components.DotCheck
import com.gosu821.ebook.ui.components.Label
import com.gosu821.ebook.ui.components.MarkdownText
import com.gosu821.ebook.ui.components.NButton
import com.gosu821.ebook.ui.components.NCard
import com.gosu821.ebook.ui.nav.collectAsStateCompat
import com.gosu821.ebook.ui.theme.N
import java.util.UUID

@Composable
fun MentorScreen(
    s: UiState, mentor: MentorViewModel, lessonId: String?,
    shareText: (String) -> Unit, initialQuestion: String? = null, openSettings: () -> Unit,
) {
    val ms by mentor.state.collectAsStateCompat()
    val lesson = lessonId?.let { s.content.lessons[it] }
    val threadId = lessonId ?: "general"
    val messages = ms.threads[threadId].orEmpty()
    var input by remember(initialQuestion) { mutableStateOf(initialQuestion.orEmpty()) }
    val listState = rememberLazyListState()
    var usageOpen by remember { mutableStateOf(false) }
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size) }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("MENTOR", lesson?.let { "Đang hỏi về: ${it.title}" } ?: "Hỏi chung")
        LaunchedEffect(ms.providerId) { mentor.refreshModelsIfEmpty() }
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Picker(ms.provider?.name ?: "Chưa có AI", ms.providers.map { it.id to it.name }) { mentor.selectProvider(it) }
            ms.provider?.let { ModelEffortPicker(it, ms.model, ms.effort, ms.loadingModels, mentor) }
        }
        if (ms.provider != null) {
            val u = ms.providerId?.let { ms.usage[it] }
            LaunchedEffect(ms.providerId, ms.model) { mentor.refreshUsage() }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).clickable { usageOpen = !usageOpen },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End,
            ) {
                Label(
                    when {
                        ms.usageLoading -> "HẠN MỨC · ĐANG ĐỌC…"
                        u != null -> "HẠN MỨC · CÒN ${u.percentLeft}%"
                        else -> "HẠN MỨC · CHƯA BIẾT"
                    },
                    color = if (u != null && u.percentLeft < 20) N.Red else N.Grey,
                )
                Box(Modifier.width(8.dp))
                UsageRing(u, ms.usageLoading)
            }
            if (usageOpen) {
                Text(
                    u?.let { "Còn ${it.remaining}/${it.limit} ${it.unit}" + (it.reset?.let { r -> " · làm mới: $r" } ?: "") + ". Hạn mức theo phút của API key, không phải số dư tiền." }
                        ?: "Provider này không báo hạn mức, hoặc key chưa dùng được.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                NButton(if (ms.usageLoading) "Đang đọc…" else "Đọc lại hạn mức", enabled = !ms.usageLoading, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                    mentor.refreshUsage(force = true)
                }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (messages.isEmpty()) item {
                Text(
                    "Hỏi bất cứ điều gì về bài đang học. Mentor biết bài, câu trả lời quiz của bạn và đáp án.\n" +
                        "Chưa có key AI? Bấm \"Qua app Claude/Gemini\" để hỏi bằng gói bạn đang dùng.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            items(messages) { m ->
                if (m.role == "user") {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        NCard(Modifier.fillMaxWidth(0.85f)) { Text(m.text, style = MaterialTheme.typography.bodyMedium) }
                    }
                } else {
                    Column { Label("Mentor"); MarkdownText(m.text) }
                }
            }
            if (ms.sending) item { Label("Mentor đang trả lời…", color = N.Red) }
            ms.error?.let { item { Text(it, color = N.Red, style = MaterialTheme.typography.bodySmall) } }
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth(), placeholder = { Text("Câu hỏi của bạn…") }, colors = nTextFieldColors(), maxLines = 5)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NButton("Gửi", accent = true, enabled = !ms.sending && input.isNotBlank()) {
                    mentor.send(threadId, input, MentorContext.system(s.content, lesson, s.progress, ms.memoryNotes, s.currentLessonId))
                    input = ""
                }
                NButton("Qua app Claude/Gemini") { shareText(MentorContext.shareText(s.content, lesson, s.progress, input.ifBlank { "Giải thích lại bài này giúp mình." })) }
                if (ms.providers.isEmpty()) NButton("Thêm AI") { openSettings() }
                else if (messages.isNotEmpty()) NButton("Xóa") { mentor.clear(threadId) }
            }
        }
    }
}

/** Small ring showing the API quota left (red under 20%). Grey and empty when unknown. */
@Composable
private fun UsageRing(u: com.gosu821.ebook.ai.RateUsage?, loading: Boolean) {
    val pct = u?.percentLeft
    val color = if (pct != null && pct < 20) N.Red else N.White
    val track = N.Line
    Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize().padding(3.dp)) {
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawArc(track, 0f, 360f, false, style = stroke)
            if (pct != null && pct > 0) drawArc(color, -90f, 360f * pct / 100f, false, style = stroke)
        }
        Text(if (loading) "…" else pct?.toString() ?: "?", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.sp), color = color)
    }
}

/** One button "Model · Effort ▾" opening a menu with the model list and effort levels, like the Claude app. */
@Composable
private fun ModelEffortPicker(p: ProviderConfig, model: String, effort: Effort, loading: Boolean, mentor: MentorViewModel) {
    var open by remember { mutableStateOf(false) }
    val title = when {
        loading -> "Đang tải model…"
        model.isBlank() -> "Chọn model"
        else -> p.displayName(model)
    }
    val label = if (p.thinkingSupported && effort != Effort.OFF) "$title · ${effort.label}" else title
    Box {
        NButton("$label ▾", accent = true) {
            open = true
            mentor.refreshModelsIfEmpty()
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 480.dp)) {
            MenuHeader("Model")
            if (p.models.isEmpty()) {
                DropdownMenuItem(text = { Text(if (loading) "Đang tải…" else "Chưa có model. Kiểm tra API key.") }, onClick = {}, enabled = false)
            }
            p.models.forEach { id ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(p.displayName(id), style = MaterialTheme.typography.bodyMedium)
                            if (p.displayName(id) != id) Text(id, style = MaterialTheme.typography.bodySmall)
                        }
                    },
                    trailingIcon = { if (id == model) Text("✓", color = N.Red) },
                    onClick = { mentor.selectModel(id); open = false },
                )
            }
            if (p.thinkingSupported) {
                HorizontalDivider(color = N.Line)
                MenuHeader("Effort (độ suy nghĩ)")
                Effort.entries.forEach { e ->
                    DropdownMenuItem(
                        text = { Text(effortHint(e), style = MaterialTheme.typography.bodyMedium) },
                        trailingIcon = { if (e == effort) Text("✓", color = N.Red) },
                        onClick = { mentor.setEffort(e); open = false },
                    )
                }
            }
            HorizontalDivider(color = N.Line)
            DropdownMenuItem(text = { Text("↻ Tải lại danh sách model") }, onClick = { mentor.refreshModels(); open = false })
        }
    }
}

private fun effortHint(e: Effort) = when (e) {
    Effort.OFF -> "Tắt – trả lời nhanh"
    Effort.LOW -> "Low – nghĩ ít"
    Effort.MEDIUM -> "Medium – cân bằng"
    Effort.HIGH -> "High – nghĩ kỹ, chậm hơn"
}

@Composable
private fun MenuHeader(text: String) {
    Label(text, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
}

@Composable
private fun Picker(label: String, options: List<Pair<String, String>>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        NButton(label, enabled = options.isNotEmpty()) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (id, name) -> DropdownMenuItem(text = { Text(name) }, onClick = { onPick(id); open = false }) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    s: UiState, vm: AppViewModel, mentor: MentorViewModel,
    token: String?, saveToken: (String) -> Unit, versionName: String,
    installUpdate: () -> Unit, exportProgress: () -> Unit, setEink: (Boolean) -> Unit,
    setAutoSync: (Int) -> Unit, assist: AssistActions,
) {
    val ms by mentor.state.collectAsStateCompat()
    var tokenDraft by remember(token) { mutableStateOf(token.orEmpty()) }
    var editing by remember { mutableStateOf<ProviderConfig?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
        ScreenHeader("SETTINGS", "Cài đặt")
        Section("Chế độ đọc") {
            Text(
                "E-ink: nền giấy ngà, chữ đen, độ tương phản dịu như máy đọc sách. Đỡ mỏi mắt khi học buổi tối.",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NButton("Tối (Nothing)", accent = !N.eink) { setEink(false) }
                NButton("E-ink", accent = N.eink) { setEink(true) }
            }
        }
        Section("Đồng bộ tiến độ (repo ebook-progress)") {
            Text(
                "GitHub token fine-grained: chỉ repo ebook-progress, quyền Contents: Read and write. Token chỉ lưu trên máy (mã hóa).",
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedTextField(
                tokenDraft, { tokenDraft = it }, Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("github_pat_…") }, visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), colors = nTextFieldColors(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NButton("Lưu token", enabled = tokenDraft.trim() != token.orEmpty()) { saveToken(tokenDraft) }
                NButton("Đồng bộ ngay", accent = true, enabled = !s.syncing) { vm.syncNowAsync() }
            }
            s.syncStatus?.let { Label(it, color = if (it.startsWith("Đã")) N.Grey else N.Red) }
            Label("Tự đồng bộ khi mở app (phút)")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 5, 15, 30, 60).forEach { m ->
                    NButton(if (m == 0) "Tắt" else "$m", accent = s.autoSyncMinutes == m) { setAutoSync(m) }
                }
            }
            Text(
                "App còn tự đồng bộ mỗi lần mở lại và 10 giây sau khi bạn tích việc. Claude trong chat đọc cùng file này.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Section("AI mentor") {
            if (ms.providers.isEmpty()) Text("Chưa có provider. Thêm từ mẫu bên dưới rồi dán API key.", style = MaterialTheme.typography.bodySmall)
            ms.providers.forEach { p ->
                NCard(onClick = { editing = p }) {
                    Column {
                        Text(p.name, style = MaterialTheme.typography.titleMedium)
                        Label("${if (p.models.isEmpty()) "chưa có model" else "${p.models.size} model"} · key ${if (p.apiKey.isBlank()) "trống" else "đã lưu"}")
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Label("Thêm từ mẫu")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PROVIDER_PRESETS.forEach { preset ->
                    NButton(preset.name) { editing = preset.copy(id = preset.id + "-" + UUID.randomUUID().toString().take(6)) }
                }
            }
            editing?.let { draft ->
                ProviderEditor(
                    draft,
                    fetchModels = { mentor.fetchModels(it) },
                    onSave = { updated ->
                        mentor.saveProviders(ms.providers.filter { it.id != updated.id } + updated)
                        editing = null
                    },
                    onDelete = { mentor.saveProviders(ms.providers.filter { it.id != draft.id }); editing = null },
                    onCancel = { editing = null },
                )
            }
        }
        Section("Nội dung bài học") {
            Label("Phiên bản nội dung v${s.content.manifest.contentVersion} · ${s.content.manifest.updatedAt}")
            NButton("Cập nhật nội dung ngay") { vm.refreshContentAsync() }
            s.contentError?.let { Label(it, color = N.Red) }
            NButton("Xuất tiến độ (chia sẻ)") { exportProgress() }
        }
        AssistSection(assist)
        Section("Cập nhật ứng dụng (OTA từ GitHub)") {
            Label("Đang dùng bản $versionName")
            s.updateStatus?.let { Label(it, color = if (s.update != null) N.Red else N.Grey) }
            s.update?.let { u ->
                if (u.notes.isNotBlank()) NCard { MarkdownText(u.notes) }
            }
            s.downloadPercent?.let { pct ->
                Label(if (pct < 0) "Đang tải bản cập nhật…" else "Đang tải $pct%", color = N.Red)
                if (pct < 0) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth(), color = N.Red, trackColor = N.Line)
                else androidx.compose.material3.LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth(), color = N.Red, trackColor = N.Line)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                s.update?.let { u -> NButton(if (s.downloadPercent != null) "Đang tải…" else "Tải & cài ${u.tag}", accent = true, enabled = s.downloadPercent == null) { installUpdate() } }
                NButton(if (s.checkingUpdate) "Đang kiểm tra…" else "Kiểm tra bản mới", enabled = !s.checkingUpdate) { vm.checkAppUpdateAsync() }
            }
            Text(
                "App tự kiểm tra mỗi lần mở. Nội dung bài học cập nhật riêng ở mục trên, không cần cài lại app.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun AssistSection(a: AssistActions) {
    // Re-read permission state each time the screen comes back (user returns from system settings).
    var tick by remember { mutableStateOf(0) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) tick++ }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    val overlay = remember(tick) { a.canDrawOverlays() }
    val access = remember(tick) { a.accessibilityOn() }
    val on = remember(tick) { a.bubbleOn() }
    Section("Trợ lý nổi trên TradingView") {
        Text(
            "Bong bóng mentor nổi trên app khác: hướng dẫn từng bước theo bài đang học, gợi ý câu hỏi, " +
                "tính khối lượng và vẽ vạch Vào/SL/TP. Không đưa tín hiệu mua bán.",
            style = MaterialTheme.typography.bodySmall,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Label("1. Hiển thị trên app khác: ${if (overlay) "đã bật" else "chưa bật"}", color = if (overlay) N.Grey else N.Red)
            if (!overlay) NButton("Cấp quyền", accent = true) { a.openOverlaySettings() }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Label("2. Trợ năng (viền nút, đọc trục giá): ${if (access) "đã bật" else "chưa bật"}", color = if (access) N.Grey else N.Red)
            if (!access) NButton("Mở") { a.openAccessibilitySettings() }
        }
        if (!access) Text(
            "Nếu Android báo \"Cài đặt bị hạn chế\": bấm \"Thông tin ứng dụng\" bên dưới → nút ⋮ góc trên → " +
                "\"Cho phép cài đặt bị hạn chế\", rồi bật lại Trợ năng → XAU EBOOK. Bước 2 không bắt buộc.",
            style = MaterialTheme.typography.bodySmall,
        )
        if (!access) NButton("Thông tin ứng dụng") { a.openAppDetails() }
        Text(
            "Tắt trợ lý (nút ở đây hoặc widget) tắt luôn Trợ năng, để dùng app ngân hàng. Bật lại từ widget: " +
                "Android bắt bạn tự bật Trợ năng, trừ khi cấp quyền 1 lần qua máy tính: " +
                "adb shell pm grant com.gosu821.ebook android.permission.WRITE_SECURE_SETTINGS",
            style = MaterialTheme.typography.bodySmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (on) NButton("Tắt trợ lý (cả Trợ năng)") { a.stopBubble(); tick++ }
            else NButton("Bật bong bóng", accent = true, enabled = overlay) { a.startBubble(); tick++ }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Label(title)
        content()
    }
}

@Composable
private fun ProviderEditor(
    draft: ProviderConfig,
    fetchModels: suspend (ProviderConfig) -> Result<List<ModelInfo>>,
    onSave: (ProviderConfig) -> Unit, onDelete: () -> Unit, onCancel: () -> Unit,
) {
    var name by remember(draft.id) { mutableStateOf(draft.name) }
    var baseUrl by remember(draft.id) { mutableStateOf(draft.baseUrl) }
    var key by remember(draft.id) { mutableStateOf(draft.apiKey) }
    var models by remember(draft.id) { mutableStateOf(draft.models.joinToString(", ")) }
    var names by remember(draft.id) { mutableStateOf(draft.modelNames) }
    var thinkingModel by remember(draft.id) { mutableStateOf(draft.thinkingModel.orEmpty()) }
    var thinkingSupported by remember(draft.id) { mutableStateOf(draft.thinkingSupported) }
    var status by remember(draft.id) { mutableStateOf<String?>(null) }
    var loading by remember(draft.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun current() = draft.copy(
        name = name.trim(), baseUrl = baseUrl.trim(), apiKey = key.filterNot { it.isWhitespace() },
        models = models.split(',').map { it.trim() }.filter { it.isNotEmpty() },
        modelNames = names, thinkingModel = thinkingModel.trim().ifBlank { null }, thinkingSupported = thinkingSupported,
    )

    fun load() {
        loading = true
        status = "Đang lấy danh sách model…"
        scope.launch {
            fetchModels(current()).onSuccess { list ->
                models = list.joinToString(", ") { it.id }
                names = list.associate { it.id to it.name }
                status = "Tìm thấy ${list.size} model. Bấm Lưu."
            }.onFailure { status = it.message }
            loading = false
        }
    }

    NCard(accent = true) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Label(if (draft.type == ProviderType.ANTHROPIC) "Kiểu Anthropic (Claude)" else "Kiểu OpenAI-compatible")
            Field("Tên", name) { name = it }
            Field("Địa chỉ API", baseUrl) { baseUrl = it }
            OutlinedTextField(
                key, { key = it }, Modifier.fillMaxWidth(), label = { Text("API key") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), colors = nTextFieldColors(),
            )
            NButton(if (loading) "Đang tải…" else "Lấy danh sách model", accent = true, enabled = !loading && key.isNotBlank() && baseUrl.isNotBlank()) { load() }
            status?.let { Label(it, color = if (it.startsWith("Tìm thấy") || it.startsWith("Đang")) N.Grey else N.Red) }
            Field("Model (tự điền khi lấy danh sách, hoặc gõ tay, cách nhau dấu phẩy)", models) { models = it }
            Field("Model khi bật effort (chỉ DeepSeek, để trống nếu không cần)", thinkingModel) { thinkingModel = it }
            DotCheck("Provider hỗ trợ effort / thinking", thinkingSupported) { thinkingSupported = !thinkingSupported }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NButton("Lưu", accent = true, enabled = name.isNotBlank() && baseUrl.isNotBlank()) {
                    val cfg = current()
                    if (cfg.models.isEmpty() && cfg.apiKey.isNotBlank()) {
                        scope.launch {
                            fetchModels(cfg).onSuccess { list ->
                                onSave(cfg.copy(models = list.map { it.id }, modelNames = list.associate { it.id to it.name }))
                            }.onFailure { onSave(cfg) }
                        }
                    } else onSave(cfg)
                }
                NButton("Xóa") { onDelete() }
                NButton("Hủy") { onCancel() }
            }
        }
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true, colors = nTextFieldColors())
}

@Composable
fun OnboardingScreen(onAddAi: () -> Unit, onStart: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Spacer(Modifier.height(40.dp))
        com.gosu821.ebook.ui.components.SectionTitle("XAU EBOOK", size = 44)
        Label("Tự học trading vàng · 10 tuần")
        com.gosu821.ebook.ui.components.DotDivider(rows = 3)
        Text("1. Thêm AI key và GitHub token trong Cài đặt (có thể làm sau).", style = MaterialTheme.typography.bodyMedium)
        Text("2. Mở HÔM NAY để thấy bài đang học và việc tối nay.", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NButton("Cài đặt") { onAddAi() }
            NButton("Bắt đầu học", accent = true) { onStart() }
        }
        Spacer(Modifier.width(1.dp))
    }
}
