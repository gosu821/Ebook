package com.gosu821.ebook.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
    shareText: (String) -> Unit, openSettings: () -> Unit,
) {
    val ms by mentor.state.collectAsStateCompat()
    val lesson = lessonId?.let { s.content.lessons[it] }
    val threadId = lessonId ?: "general"
    val messages = ms.threads[threadId].orEmpty()
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size) }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("MENTOR", lesson?.let { "Đang hỏi về: ${it.title}" } ?: "Hỏi chung")
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Picker(ms.provider?.name ?: "Chưa có AI", ms.providers.map { it.id to it.name }) { mentor.selectProvider(it) }
            Picker(ms.model.ifBlank { "model?" }, ms.provider?.models.orEmpty().map { it to it }) { mentor.selectModel(it) }
            Spacer(Modifier.weight(1f))
            Label("Thinking")
            Switch(
                checked = ms.thinking, onCheckedChange = { mentor.setThinking(it) },
                enabled = ms.provider?.thinkingSupported == true,
                colors = SwitchDefaults.colors(checkedTrackColor = N.Red, checkedThumbColor = N.White, uncheckedTrackColor = N.Black, uncheckedBorderColor = N.Grey),
            )
        }
        if (ms.provider != null && !ms.provider!!.thinkingSupported) {
            Label("Provider này không hỗ trợ thinking", Modifier.padding(horizontal = 20.dp))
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
                    mentor.send(threadId, input, MentorContext.system(s.content, lesson, s.progress))
                    input = ""
                }
                NButton("Qua app Claude/Gemini") { shareText(MentorContext.shareText(s.content, lesson, s.progress, input.ifBlank { "Giải thích lại bài này giúp mình." })) }
                if (ms.providers.isEmpty()) NButton("Thêm AI") { openSettings() }
                else if (messages.isNotEmpty()) NButton("Xóa") { mentor.clear(threadId) }
            }
        }
    }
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

@Composable
fun SettingsScreen(
    s: UiState, vm: AppViewModel, mentor: MentorViewModel,
    token: String?, saveToken: (String) -> Unit, versionName: String,
    installUpdate: () -> Unit, exportProgress: () -> Unit, setEink: (Boolean) -> Unit,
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
        }
        Section("AI mentor") {
            if (ms.providers.isEmpty()) Text("Chưa có provider. Thêm từ mẫu bên dưới rồi dán API key.", style = MaterialTheme.typography.bodySmall)
            ms.providers.forEach { p ->
                NCard(onClick = { editing = p }) {
                    Column {
                        Text(p.name, style = MaterialTheme.typography.titleMedium)
                        Label("${p.models.joinToString().ifBlank { "chưa có model" }} · key ${if (p.apiKey.isBlank()) "trống" else "đã lưu"}")
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Label("Thêm từ mẫu")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PROVIDER_PRESETS.forEach { preset ->
                    NButton(preset.name) { editing = preset.copy(id = preset.id + "-" + UUID.randomUUID().toString().take(6)) }
                }
            }
            editing?.let { draft ->
                ProviderEditor(
                    draft,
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
        Section("Ứng dụng") {
            Label("Phiên bản $versionName")
            if (s.update != null) NButton("Cài bản ${s.update.tag}", accent = true) { installUpdate() }
            else NButton("Kiểm tra bản mới") { vm.checkAppUpdateAsync() }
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
private fun ProviderEditor(draft: ProviderConfig, onSave: (ProviderConfig) -> Unit, onDelete: () -> Unit, onCancel: () -> Unit) {
    var name by remember(draft.id) { mutableStateOf(draft.name) }
    var baseUrl by remember(draft.id) { mutableStateOf(draft.baseUrl) }
    var key by remember(draft.id) { mutableStateOf(draft.apiKey) }
    var models by remember(draft.id) { mutableStateOf(draft.models.joinToString(", ")) }
    var thinkingModel by remember(draft.id) { mutableStateOf(draft.thinkingModel.orEmpty()) }
    var thinkingSupported by remember(draft.id) { mutableStateOf(draft.thinkingSupported) }
    NCard(accent = true) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Label(if (draft.type == ProviderType.ANTHROPIC) "Kiểu Anthropic (Claude)" else "Kiểu OpenAI-compatible")
            Field("Tên", name) { name = it }
            Field("Địa chỉ API", baseUrl) { baseUrl = it }
            OutlinedTextField(
                key, { key = it }, Modifier.fillMaxWidth(), label = { Text("API key") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), colors = nTextFieldColors(),
            )
            Field("Model (cách nhau dấu phẩy)", models) { models = it }
            Field("Model khi bật thinking (để trống nếu không có)", thinkingModel) { thinkingModel = it }
            DotCheck("Provider hỗ trợ thinking", thinkingSupported) { thinkingSupported = !thinkingSupported }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NButton("Lưu", accent = true, enabled = name.isNotBlank() && baseUrl.isNotBlank()) {
                    onSave(
                        draft.copy(
                            name = name.trim(), baseUrl = baseUrl.trim(), apiKey = key.trim(),
                            models = models.split(',').map { it.trim() }.filter { it.isNotEmpty() },
                            thinkingModel = thinkingModel.trim().ifBlank { null }, thinkingSupported = thinkingSupported,
                        ),
                    )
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
