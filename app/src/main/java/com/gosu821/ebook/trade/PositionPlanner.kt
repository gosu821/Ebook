package com.gosu821.ebook.trade

import kotlin.math.abs
import kotlin.math.floor

enum class Side { BUY, SELL }

/**
 * A planned XAUUSD trade. 1 ounce moves 1 USD per 1 USD of price; 1 MT5 lot = 100 ounces.
 * Sizes round down so risk never goes above the chosen percent.
 */
data class TradePlan(
    val ounces: Double,
    val lots: Double,
    val riskUsd: Double,
    val rewardUsd: Double?,
    val rr: Double?,
    val stopDistance: Double,
    val problems: List<String>,
    val warnings: List<String>,
) {
    val ok get() = problems.isEmpty()
}

object PositionPlanner {
    const val OUNCES_PER_LOT = 100.0
    const val MIN_OUNCES = 1.0
    const val MIN_LOTS = 0.01
    const val MIN_RR = 1.5

    fun plan(side: Side, entry: Double, stop: Double, target: Double?, balance: Double, riskPct: Double = 1.0): TradePlan {
        val problems = mutableListOf<String>()
        if (entry <= 0 || stop <= 0) problems += "Nhập giá vào lệnh và giá cắt lỗ."
        if (balance <= 0) problems += "Số dư tài khoản phải lớn hơn 0."
        if (side == Side.BUY && stop >= entry) problems += "Lệnh Mua: cắt lỗ phải THẤP hơn giá vào."
        if (side == Side.SELL && stop <= entry) problems += "Lệnh Bán: cắt lỗ phải CAO hơn giá vào."
        if (target != null) {
            if (side == Side.BUY && target <= entry) problems += "Lệnh Mua: chốt lời phải CAO hơn giá vào."
            if (side == Side.SELL && target >= entry) problems += "Lệnh Bán: chốt lời phải THẤP hơn giá vào."
        }
        val dist = abs(entry - stop)
        if (problems.isNotEmpty() || dist == 0.0) {
            return TradePlan(0.0, 0.0, 0.0, null, null, dist, problems.ifEmpty { listOf("Cắt lỗ trùng giá vào.") }, emptyList())
        }
        val riskBudget = balance * riskPct / 100
        val rawOunces = riskBudget / dist
        val ounces = floor(rawOunces)
        val lots = floor(rawOunces / OUNCES_PER_LOT * 100) / 100
        val warnings = mutableListOf<String>()
        val usedOunces = if (ounces < MIN_OUNCES) {
            warnings += "Cắt lỗ quá xa: kể cả 1 ounce cũng rủi ro ${fmt(dist)} USD, hơn $riskPct% (${fmt(riskBudget)} USD). Kéo SL gần hơn hoặc bỏ lệnh."
            MIN_OUNCES
        } else ounces
        if (lots < MIN_LOTS) warnings += "Trên MT5 lot nhỏ nhất 0.01 (= 1 ounce)."
        val rr = target?.let { abs(it - entry) / dist }
        if (rr != null && rr < MIN_RR) warnings += "R:R 1:${fmt(rr)} thấp hơn 1:1,5 – theo quy tắc nên bỏ lệnh."
        if (target == null) warnings += "Chưa có chốt lời: nhập TP để biết R:R."
        return TradePlan(
            ounces = usedOunces,
            lots = maxOf(lots, 0.0),
            riskUsd = usedOunces * dist,
            rewardUsd = target?.let { usedOunces * abs(it - entry) },
            rr = rr,
            stopDistance = dist,
            problems = emptyList(),
            warnings = warnings,
        )
    }

    fun fmt(v: Double): String =
        if (v == floor(v)) v.toLong().toString() else String.format(java.util.Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
}
