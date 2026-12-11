package com.gosu821.ebook.overlay

import kotlin.math.abs

/** A number read from the screen (OCR) and the vertical centre of where it was. */
data class AxisLabel(val text: String, val centerX: Float, val centerY: Float)

/** Maps price to screen y on a linear price axis. */
data class PriceMapper(val slope: Double, val intercept: Double) {
    fun y(price: Double): Float = (slope * price + intercept).toFloat()
    fun price(y: Float): Double = (y - intercept) / slope
}

object PriceAxis {
    private val numberRe = Regex("^\\d[\\d,. ]*$")

    /** Parses "4,215.30", "4 215.3", "4.215,30", "4215" → price; null if not a number. */
    fun parsePrice(raw: String): Double? {
        val t = raw.trim().replace("\u00A0", "").replace(" ", "")
        if (t.isEmpty() || !numberRe.matches(t) || !t.last().isDigit()) return null
        val hasDot = '.' in t
        val hasComma = ',' in t
        val normalized = when {
            hasDot && hasComma -> {
                val dec = if (t.lastIndexOf('.') > t.lastIndexOf(',')) '.' else ','
                t.filter { it.isDigit() || it == dec }.replace(dec, '.')
            }
            hasDot || hasComma -> {
                val sep = if (hasDot) '.' else ','
                val count = t.count { it == sep }
                val after = t.length - t.lastIndexOf(sep) - 1
                if (count == 1 && after != 3) t.replace(sep, '.') else t.filter { it.isDigit() }
            }
            else -> t
        }
        return normalized.toDoubleOrNull()
    }

    /**
     * Fits price→y from labels in the right-hand price column ([axisFraction] of [screenWidth]).
     * Tries the line through every pair of labels and keeps the one most labels agree with, so a
     * misread number cannot pull it off. Needs 3+ agreeing labels and price rising as y goes up.
     */
    fun fit(labels: List<AxisLabel>, screenWidth: Int, axisFraction: Float = 0.2f): PriceMapper? {
        val minX = screenWidth * (1 - axisFraction)
        val pts = labels.filter { it.centerX >= minX }
            .mapNotNull { l -> parsePrice(l.text)?.takeIf { it > 0 }?.let { it to l.centerY.toDouble() } }
            .distinctBy { it.first }
        if (pts.size < 3) return null
        val ys = pts.map { it.second }.sorted()
        val gaps = ys.zipWithNext { a, b -> b - a }.filter { it > 1 }.sorted()
        val tol = maxOf(4.0, (gaps.getOrNull(gaps.size / 2) ?: return null) * 0.25)
        var best: List<Pair<Double, Double>> = emptyList()
        for (i in pts.indices) for (j in i + 1 until pts.size) {
            val (p1, y1) = pts[i]
            val (p2, y2) = pts[j]
            if (p1 == p2) continue
            val slope = (y2 - y1) / (p2 - p1)
            if (slope >= 0) continue
            val inliers = pts.filter { abs(slope * (it.first - p1) + y1 - it.second) <= tol }
            if (inliers.size > best.size) best = inliers
        }
        if (best.size < 3) return null
        return regress(best)?.takeIf { it.slope < 0 }
    }

    private fun regress(pts: List<Pair<Double, Double>>): PriceMapper? {
        val n = pts.size.toDouble()
        val mx = pts.sumOf { it.first } / n
        val my = pts.sumOf { it.second } / n
        val sxx = pts.sumOf { (it.first - mx) * (it.first - mx) }
        if (sxx == 0.0) return null
        val slope = pts.sumOf { (it.first - mx) * (it.second - my) } / sxx
        return PriceMapper(slope, my - slope * mx)
    }
}
