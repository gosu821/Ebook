package com.gosu821.ebook.trade

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PositionPlannerTest {
    @Test
    fun buy_onePercentOfThousand() {
        val p = PositionPlanner.plan(Side.BUY, entry = 4200.0, stop = 4195.0, target = 4210.0, balance = 1000.0)
        assertTrue(p.ok)
        assertEquals(2.0, p.ounces, 0.0)
        assertEquals(0.02, p.lots, 1e-9)
        assertEquals(10.0, p.riskUsd, 1e-9)
        assertEquals(20.0, p.rewardUsd!!, 1e-9)
        assertEquals(2.0, p.rr!!, 1e-9)
        assertTrue(p.warnings.isEmpty())
    }

    @Test
    fun roundsDownNeverAboveRisk() {
        val p = PositionPlanner.plan(Side.SELL, 4200.0, 4203.0, 4190.0, 1000.0)
        assertEquals(3.0, p.ounces, 0.0)
        assertTrue(p.riskUsd <= 10.0)
    }

    @Test
    fun wrongSideStopIsProblem() {
        val buy = PositionPlanner.plan(Side.BUY, 4200.0, 4205.0, 4210.0, 1000.0)
        assertFalse(buy.ok)
        assertTrue(buy.problems.any { "THẤP" in it })
        val sell = PositionPlanner.plan(Side.SELL, 4200.0, 4195.0, null, 1000.0)
        assertTrue(sell.problems.any { "CAO" in it })
        assertFalse(PositionPlanner.plan(Side.BUY, 4200.0, 4190.0, 4199.0, 1000.0).ok)
        assertFalse(PositionPlanner.plan(Side.BUY, 4200.0, 4200.0, null, 1000.0).ok)
    }

    @Test
    fun farStopWarnsMinimumSize() {
        val p = PositionPlanner.plan(Side.BUY, 4200.0, 4180.0, 4260.0, 1000.0)
        assertEquals(1.0, p.ounces, 0.0)
        assertEquals(20.0, p.riskUsd, 1e-9)
        assertTrue(p.warnings.any { "quá xa" in it })
    }

    @Test
    fun lowRrAndMissingTargetWarn() {
        assertTrue(PositionPlanner.plan(Side.BUY, 4200.0, 4195.0, 4205.0, 1000.0).warnings.any { "R:R" in it })
        assertTrue(PositionPlanner.plan(Side.BUY, 4200.0, 4195.0, null, 1000.0).warnings.any { "TP" in it })
    }

    @Test
    fun fmt() {
        assertEquals("2", PositionPlanner.fmt(2.0))
        assertEquals("1.5", PositionPlanner.fmt(1.5))
        assertEquals("0.33", PositionPlanner.fmt(1.0 / 3))
    }
}
