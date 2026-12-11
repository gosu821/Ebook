package com.gosu821.ebook

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** RemoteViews (widgets) can only inflate a fixed set of views; anything else shows "Can't load widget". */
class WidgetLayoutTest {
    private val allowed = setOf(
        "FrameLayout", "LinearLayout", "RelativeLayout", "GridLayout", "AbsoluteLayout", "AnalogClock", "Button",
        "Chronometer", "ImageButton", "ImageView", "ProgressBar", "TextClock", "TextView", "ViewFlipper",
        "ListView", "GridView", "StackView", "AdapterViewFlipper", "ViewStub", "CheckBox", "RadioButton", "RadioGroup", "Switch",
    )

    @Test fun widgetLayoutOnlyUsesRemoteViewsClasses() {
        val file = listOf("src/main/res/layout/widget_lesson.xml", "app/src/main/res/layout/widget_lesson.xml").map(::File).first { it.exists() }
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val bad = mutableListOf<String>()
        fun walk(n: org.w3c.dom.Node) {
            if (n is org.w3c.dom.Element && n.tagName != "requestFocus") {
                if (n.tagName.substringAfterLast('.') !in allowed) bad += n.tagName
            }
            for (i in 0 until n.childNodes.length) walk(n.childNodes.item(i))
        }
        walk(doc.documentElement)
        assertTrue("Not allowed in a widget: $bad", bad.isEmpty())
    }
}
