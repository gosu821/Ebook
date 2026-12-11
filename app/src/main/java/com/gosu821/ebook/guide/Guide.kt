package com.gosu821.ebook.guide

import kotlinx.serialization.Serializable

/** A step-by-step TradingView walkthrough for one roadmap lesson (content/guides/<lessonId>.json). */
@Serializable
data class Guide(
    val id: String,
    val lessonId: String,
    val title: String,
    val steps: List<GuideStep>,
    /** Questions the bubble suggests while this lesson is current. */
    val questions: List<String> = emptyList(),
)

@Serializable
data class GuideStep(
    val text: String,
    /** Words on the TradingView button to outline (any match, case-insensitive). */
    val target: List<String> = emptyList(),
    /** Lesson task this step completes. */
    val taskId: String? = null,
)

/** A piece of text on screen and where it is, from the accessibility tree. */
data class ScreenNode(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int, val clickable: Boolean = false) {
    val width get() = right - left
    val height get() = bottom - top
}

object GuideEngine {
    /**
     * Guide to show now: the current lesson's guide, else the next unfinished roadmap lesson that has one.
     * [order] is the roadmap lesson order.
     */
    fun guideFor(order: List<String>, current: String?, doneLessons: Set<String>, guides: Map<String, Guide>): Guide? {
        current?.let { c -> guides[c]?.let { return it } }
        val from = current?.let { order.indexOf(it) }?.takeIf { it >= 0 } ?: 0
        return order.drop(from).firstOrNull { it !in doneLessons && it in guides }?.let { guides[it] }
    }

    /** Index of the first step not yet done, or null when the guide is finished. */
    fun nextStep(guide: Guide, doneSteps: Set<Int>): Int? = guide.steps.indices.firstOrNull { it !in doneSteps }

    /**
     * The on-screen element for a step: exact word match beats "contains", clickable beats not,
     * then the smallest box (a button rather than the panel around it). Null if nothing matches.
     */
    fun findTarget(step: GuideStep, nodes: List<ScreenNode>): ScreenNode? {
        if (step.target.isEmpty()) return null
        val wanted = step.target.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        fun score(n: ScreenNode): Int? {
            val t = n.text.trim().lowercase()
            if (t.isEmpty() || n.width <= 0 || n.height <= 0) return null
            val exact = wanted.any { t == it }
            val word = wanted.any { w -> Regex("(^|\\W)${Regex.escape(w)}(\\W|$)").containsMatchIn(t) }
            if (!exact && !word) return null
            return (if (exact) 0 else 10) + (if (n.clickable) 0 else 5)
        }
        return nodes.mapNotNull { n -> score(n)?.let { n to it } }
            .minWithOrNull(compareBy({ it.second }, { it.first.width.toLong() * it.first.height }))?.first
    }
}
