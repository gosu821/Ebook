package com.gosu821.ebook.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gosu821.ebook.content.BABYPIPS_LEVELS
import com.gosu821.ebook.content.BABYPIPS_SCHOOL_URL
import com.gosu821.ebook.content.BlockType
import com.gosu821.ebook.content.Lesson
import com.gosu821.ebook.content.LessonKind
import com.gosu821.ebook.progress.Marks
import com.gosu821.ebook.progress.Progress
import com.gosu821.ebook.ui.components.MarkEditorDialog
import com.gosu821.ebook.ui.components.MarkdownBlocks
import com.gosu821.ebook.ui.components.MdBlock
import com.gosu821.ebook.ui.components.markdownPlainText
import com.gosu821.ebook.progress.ProgressRules
import com.gosu821.ebook.ui.AppViewModel
import com.gosu821.ebook.ui.UiState
import com.gosu821.ebook.ui.components.DotCheck
import com.gosu821.ebook.ui.components.DotDivider
import com.gosu821.ebook.ui.components.DotProgress
import com.gosu821.ebook.ui.components.Label
import com.gosu821.ebook.ui.components.MarkdownText
import com.gosu821.ebook.ui.components.NButton
import com.gosu821.ebook.ui.components.NCard
import com.gosu821.ebook.ui.components.SectionTitle
import com.gosu821.ebook.ui.components.StatusDot
import com.gosu821.ebook.ui.theme.N

@Composable
fun nTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = N.White, unfocusedBorderColor = N.Line, cursorColor = N.Red,
    focusedTextColor = N.White, unfocusedTextColor = N.White,
)

@Composable
fun ScreenHeader(title: String, subtitle: String) {
    Column(Modifier.padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 8.dp)) {
        SectionTitle(title)
        Label(subtitle)
        Spacer(Modifier.height(10.dp))
        DotDivider()
    }
}

@Composable
fun TodayScreen(s: UiState, vm: AppViewModel, openLesson: (String) -> Unit, openMentor: (String?) -> Unit) {
    val lesson = s.currentLessonId?.let { s.content.lessons[it] }
    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
        item { ScreenHeader("XAU EBOOK", "Hôm nay · nội dung v${s.content.manifest.contentVersion}") }
        if (s.newLessonsBanner > 0) item {
            Banner("Có ${s.newLessonsBanner} bài mới", accent = true) { vm.dismissBanner() }
        }
        s.update?.let { u -> item { Banner("Có bản app mới ${u.tag} – vào Cài đặt để cập nhật", accent = true) {} } }
        s.contentError?.let { item { Banner(it) {} } }
        s.syncStatus?.let { item { Banner(it) {} } }
        item {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Label("Bài đang học")
                if (lesson == null) {
                    Text("Bạn đã xong toàn bộ lộ trình hiện có.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    NCard(accent = true, onClick = { openLesson(lesson.id) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(lesson.title, style = MaterialTheme.typography.titleMedium)
                            val done = lesson.tasks.count { Progress.key(lesson.id, it.id) in s.progress.doneTasks }
                            if (lesson.tasks.isNotEmpty()) {
                                DotProgress(done, lesson.tasks.size)
                                Label("$done/${lesson.tasks.size} việc · bấm để mở bài")
                            }
                        }
                    }
                    lesson.tasks.forEach { t ->
                        DotCheck(t.text, Progress.key(lesson.id, t.id) in s.progress.doneTasks) { vm.toggleTask(lesson.id, t.id) }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Label("Tiến độ lộ trình")
                s.content.roadmap.phases.forEach { phase ->
                    val (d, total) = ProgressRules.phaseCompletion(phase, s.progress)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(phase.title, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(150.dp))
                        DotProgress(d, total, dot = 7.dp, currentIndex = phase.lessonIds.indexOf(s.currentLessonId).takeIf { it >= 0 })
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NButton("Hỏi mentor", accent = true) { openMentor(lesson?.id) }
                    NButton("Đồng bộ") { vm.syncNowAsync() }
                }
            }
        }
    }
}

@Composable
private fun Banner(text: String, accent: Boolean = false, onClick: () -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
        NCard(accent = accent, onClick = onClick) { Text(text, style = MaterialTheme.typography.bodySmall.copy(color = N.White)) }
    }
}

@Composable
fun RoadmapScreen(s: UiState, vm: AppViewModel, openLesson: (String) -> Unit) {
    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
        item { ScreenHeader("ROADMAP", "Lộ trình 10 tuần") }
        s.content.roadmap.phases.forEach { phase ->
            item {
                val (d, total) = ProgressRules.phaseCompletion(phase, s.progress)
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp)) {
                    Label("Tuần ${phase.weeks} · $d/$total")
                    Text(phase.title, style = MaterialTheme.typography.titleMedium)
                }
            }
            items(phase.lessonIds.mapNotNull { s.content.lessons[it] }) { lesson ->
                Row(
                    Modifier.fillMaxWidth().clickable { openLesson(lesson.id) }.padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusDot(done = lesson.id in s.progress.doneLessons, current = lesson.id == s.currentLessonId)
                    Spacer(Modifier.width(12.dp))
                    Text(lesson.title, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (phase.milestones.isNotEmpty()) item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Label("Mốc")
                    phase.milestones.forEach { m ->
                        DotCheck(m.text, m.id in s.progress.doneMilestones) { vm.toggleMilestone(m.id) }
                    }
                }
            }
        }
    }
}

@Composable
fun NotesScreen(s: UiState, openLesson: (String) -> Unit, openGlossary: () -> Unit, openUrl: (String) -> Unit) {
    val notes = s.content.lessons.values.filter { it.kind == LessonKind.NOTE }.sortedBy { it.id }
    val byLevel = notes.groupBy { it.source?.level ?: "Khác" }
    val levels = BABYPIPS_LEVELS.filter { it in byLevel } + byLevel.keys.filter { it !in BABYPIPS_LEVELS }
    val nextLevel = BABYPIPS_LEVELS.firstOrNull { it !in byLevel }
    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
        item { ScreenHeader("NOTES", "Ghi chú Babypips · thuật ngữ") }
        item {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NCard(onClick = openGlossary) {
                    Column {
                        Text("Bảng thuật ngữ", style = MaterialTheme.typography.titleMedium)
                        Label("${s.content.glossary.size} từ · có tìm kiếm")
                    }
                }
                NCard(onClick = { openUrl(BABYPIPS_SCHOOL_URL) }) {
                    Column {
                        Text("School of Pipsology ↗", style = MaterialTheme.typography.titleMedium)
                        Label("Mở web Babypips · ${BABYPIPS_LEVELS.size} cấp từ Preschool")
                    }
                }
            }
        }
        levels.forEach { level ->
            val list = byLevel[level].orEmpty()
            item(key = "lv-$level") {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Label("$level · ${list.count { it.id in s.progress.doneLessons }}/${list.size}")
                }
            }
            items(list, key = { it.id }) { note ->
                Row(
                    Modifier.fillMaxWidth().clickable { openLesson(note.id) }.padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusDot(done = note.id in s.progress.doneLessons, current = false)
                    Spacer(Modifier.width(12.dp))
                    Text(note.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    note.source?.let { src ->
                        Text(
                            "WEB ↗", style = MaterialTheme.typography.labelSmall, color = N.Red,
                            modifier = Modifier.clickable { openUrl(src.url) }.padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
                        )
                    }
                }
            }
        }
        if (nextLevel != null) item {
            Column(Modifier.padding(20.dp)) {
                Label("Cấp tiếp theo: $nextLevel – học trên web, rồi nhờ Claude ghi chú vào app")
            }
        }
    }
}

@Composable
fun GlossaryScreen(s: UiState) {
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()
    val list = s.content.glossary.filter { q.isEmpty() || it.term.lowercase().contains(q) || it.meaning.lowercase().contains(q) }
    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
        item { ScreenHeader("GLOSSARY", "Bảng thuật ngữ") }
        item {
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                placeholder = { Text("Tìm thuật ngữ…") }, singleLine = true, colors = nTextFieldColors(),
            )
        }
        items(list) { g ->
            Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                Text(g.term, style = MaterialTheme.typography.titleMedium)
                Text(g.meaning, style = MaterialTheme.typography.bodyMedium)
                if (g.source.isNotBlank()) Label("Bài ${g.source}")
            }
        }
    }
}

private fun blockLabel(type: BlockType, kind: LessonKind): String? = when (type) {
    BlockType.EXPLAIN -> if (kind == LessonKind.NOTE) "Ý chính" else "Giải thích đơn giản"
    BlockType.WHY -> "Tại sao lại vậy"
    BlockType.EXAMPLE -> if (kind == LessonKind.NOTE) "Ví dụ" else "Ví dụ với vàng"
    BlockType.APPLY_GOLD -> "Áp dụng cho vàng"
    BlockType.FORMULA -> "Công thức"
    else -> null
}

@Composable
fun LessonScreen(
    lesson: Lesson, s: UiState, vm: AppViewModel,
    openMentor: (String) -> Unit, shareToApp: (Lesson) -> Unit, openUrl: (String) -> Unit = {},
) {
    val done = lesson.id in s.progress.doneLessons
    var marking by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    fun marksAt(b: Int, p: Int) = Marks.decode(s.progress.marks[Progress.key(lesson.id, "$b.$p")].orEmpty())

    editing?.let { (b, p) ->
        val block = lesson.blocks.getOrNull(b)
        val raw = block?.let { MarkdownBlocks.parse(it.markdown).getOrNull(p) }
        val text = when (raw) {
            is MdBlock.Paragraph -> raw.text
            is MdBlock.Bullet -> raw.text
            is MdBlock.Numbered -> raw.text
            else -> null
        }
        val plain = block?.let { markdownPlainText(it.markdown, p) }
        if (text == null || plain == null) editing = null
        else MarkEditorDialog(
            markdown = text, plain = plain, initial = marksAt(b, p),
            onDone = { vm.setMarks(lesson.id, "$b.$p", it); editing = null },
            onDismiss = { editing = null },
        )
    }

    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
        item {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Label(if (lesson.kind == LessonKind.NOTE) "Ghi chú Babypips" else "Lộ trình")
                Text(lesson.title, style = MaterialTheme.typography.titleMedium.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize * 1.25))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NButton(if (marking) "✎ Đang đánh dấu" else "✎ Bút đánh dấu", accent = marking) { marking = !marking }
                    lesson.source?.let { src -> NButton("Bài gốc ${src.level} ↗") { openUrl(src.url) } }
                }
                if (marking) Label("Chạm vào đoạn văn để đánh dấu")
                DotDivider()
            }
        }
        itemsIndexed(lesson.blocks) { b, block ->
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                blockLabel(block.type, lesson.kind)?.let { Label(it) }
                MarkdownText(
                    block.markdown,
                    marks = { p -> marksAt(b, p) },
                    onParagraphClick = if (marking) { p -> editing = b to p } else null,
                )
            }
        }
        if (lesson.tasks.isNotEmpty()) item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                Label("Việc làm")
                lesson.tasks.forEach { t ->
                    DotCheck(t.text, Progress.key(lesson.id, t.id) in s.progress.doneTasks) { vm.toggleTask(lesson.id, t.id) }
                }
            }
        }
        items(lesson.quiz) { quiz -> QuizCard(lesson, quiz, s, vm) }
        item {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DotDivider()
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NButton(if (done) "Đã xong ✓" else "Đánh dấu xong", accent = !done) { vm.setLessonDone(lesson.id, !done) }
                    if (lesson.kind == LessonKind.ROADMAP && !done) {
                        val pinned = s.progress.pinnedLessonId == lesson.id
                        NButton(if (pinned) "Bỏ ghim" else "Ghim bài này") { vm.pinLesson(if (pinned) null else lesson.id) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NButton("Hỏi mentor") { openMentor(lesson.id) }
                    NButton("Hỏi qua app Claude/Gemini") { shareToApp(lesson) }
                }
            }
        }
    }
}

@Composable
private fun QuizCard(lesson: Lesson, quiz: com.gosu821.ebook.content.Quiz, s: UiState, vm: AppViewModel) {
    val k = Progress.key(lesson.id, quiz.id)
    val saved = s.progress.quizAnswers[k].orEmpty()
    var draft by remember(k, saved) { mutableStateOf(saved) }
    val revealed = k in s.progress.revealedQuiz
    Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
        NCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Label("Quiz tự kiểm tra")
                Text(quiz.question, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    draft, { draft = it }, Modifier.fillMaxWidth(),
                    placeholder = { Text("Câu trả lời của bạn…") }, colors = nTextFieldColors(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NButton("Lưu", enabled = draft.trim() != saved) { vm.answerQuiz(lesson.id, quiz.id, draft) }
                    NButton(if (revealed) "Đáp án" else "Xem đáp án", accent = !revealed) { vm.revealQuiz(lesson.id, quiz.id) }
                }
                if (revealed) MarkdownText(quiz.answer)
            }
        }
    }
}
