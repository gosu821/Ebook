package com.gosu821.ebook.assist

import com.gosu821.ebook.guide.ScreenNode

/** What the accessibility service sees in TradingView. */
data class ScreenContext(
    val inTradingView: Boolean = false,
    val symbol: String? = null,
    val timeframe: String? = null,
    val nodes: List<ScreenNode> = emptyList(),
    val screenWidth: Int = 0,
    val screenHeight: Int = 0,
) {
    companion object {
        const val TRADINGVIEW_PACKAGE = "com.tradingview.tradingviewapp"

        private val symbolRe = Regex("\\b(XAU\\s?/?\\s?USD|XAG\\s?/?\\s?USD|GOLD)\\b", RegexOption.IGNORE_CASE)
        private val tfSuffixRe = Regex("^(\\d{1,3})\\s?(m|min|h|H|D|W|M)$")
        private val bareMinutes = setOf(1, 3, 5, 15, 30, 45, 60, 120, 180, 240)

        fun symbolOf(texts: List<String>): String? = texts.firstNotNullOfOrNull { t ->
            symbolRe.find(t)?.value?.uppercase()?.replace(Regex("[\\s/]"), "")?.let { if (it == "GOLD") "XAUUSD" else it }
        }

        /** Timeframe like "15m", "1h", "1D". Labels with a unit win; a bare "15"/"60" counts as minutes. */
        fun timeframeOf(texts: List<String>): String? {
            fun minutes(n: Int) = if (n >= 60 && n % 60 == 0) "${n / 60}h" else "${n}m"
            texts.forEach { raw ->
                val m = tfSuffixRe.find(raw.trim()) ?: return@forEach
                val n = m.groupValues[1].toInt()
                return when (m.groupValues[2]) {
                    "m", "min" -> minutes(n)
                    "h", "H" -> "${n}h"
                    else -> "$n${m.groupValues[2]}"
                }
            }
            return texts.map { it.trim() }.firstOrNull { it.toIntOrNull() in bareMinutes }?.let { minutes(it.toInt()) }
        }
    }
}
