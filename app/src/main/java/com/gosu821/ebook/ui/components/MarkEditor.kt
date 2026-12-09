package com.gosu821.ebook.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.gosu821.ebook.progress.Mark
import com.gosu821.ebook.progress.MarkStyle
import com.gosu821.ebook.progress.Marks
import com.gosu821.ebook.ui.theme.N

/**
 * Highlight editor for one paragraph: select text, then tap a style. Tapping a style again on the
 * same range removes it. [markdown] is the paragraph's raw text (with `**`), [plain] its plain text.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarkEditorDialog(
    markdown: String,
    plain: String,
    initial: List<Mark>,
    onDone: (List<Mark>) -> Unit,
    onDismiss: () -> Unit,
) {
    var marks by remember { mutableStateOf(initial) }
    var selection by remember { mutableStateOf(TextRange.Zero) }
    var lastRange by remember { mutableStateOf<TextRange?>(null) }

    fun apply(op: (List<Mark>, Int, Int) -> List<Mark>) {
        val r = lastRange ?: return
        marks = op(marks, r.min, r.max)
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().background(N.Black, RoundedCornerShape(16.dp))
                .border(1.dp, N.Line, RoundedCornerShape(16.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Label("Bút đánh dấu")
            Text(
                if (lastRange == null) "Giữ và kéo để chọn đoạn chữ, rồi bấm một kiểu bên dưới."
                else "Đã chọn ${lastRange!!.length} ký tự. Bấm lại cùng kiểu để bỏ.",
                style = MaterialTheme.typography.bodySmall,
            )
            BasicTextField(
                value = TextFieldValue(markedText(markdown, marks), selection),
                onValueChange = {
                    selection = it.selection
                    if (!it.selection.collapsed) lastRange = it.selection
                },
                readOnly = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = N.White),
                cursorBrush = SolidColor(N.Red),
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState())
                    .border(1.dp, N.Line, RoundedCornerShape(8.dp)).padding(12.dp),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val on = lastRange != null
                NButton("Đậm", enabled = on) { apply { m, s, e -> Marks.toggle(m, plain.length, s, e, MarkStyle.BOLD) } }
                NButton("Nghiêng", enabled = on) { apply { m, s, e -> Marks.toggle(m, plain.length, s, e, MarkStyle.ITALIC) } }
                NButton("Gạch chân", enabled = on) { apply { m, s, e -> Marks.toggle(m, plain.length, s, e, MarkStyle.UNDERLINE) } }
                NButton("● Đỏ", accent = true, enabled = on) { apply { m, s, e -> Marks.toggle(m, plain.length, s, e, MarkStyle.RED) } }
                NButton("● Xanh lá", enabled = on) { apply { m, s, e -> Marks.toggle(m, plain.length, s, e, MarkStyle.GREEN) } }
                NButton("Xóa kiểu", enabled = on) { apply { m, s, e -> Marks.clear(m, plain.length, s, e) } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NButton("Lưu", accent = true) { onDone(marks) }
                NButton("Hủy") { onDismiss() }
                if (marks.isNotEmpty()) NButton("Xóa hết") { marks = emptyList() }
            }
        }
    }
}
