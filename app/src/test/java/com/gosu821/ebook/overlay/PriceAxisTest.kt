package com.gosu821.ebook.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PriceAxisTest {
    @Test
    fun parsePrice_formats() {
        assertEquals(4215.3, PriceAxis.parsePrice("4,215.30")!!, 1e-9)
        assertEquals(4215.3, PriceAxis.parsePrice("4.215,30")!!, 1e-9)
        assertEquals(4215.3, PriceAxis.parsePrice("4 215.3")!!, 1e-9)
        assertEquals(4215.0, PriceAxis.parsePrice("4,215")!!, 1e-9)
        assertEquals(4215.5, PriceAxis.parsePrice("4215,5")!!, 1e-9)
        assertEquals(4215.0, PriceAxis.parsePrice("4215")!!, 1e-9)
        assertNull(PriceAxis.parsePrice("15m"))
        assertNull(PriceAxis.parsePrice("Buy"))
        assertNull(PriceAxis.parsePrice("4215."))
    }

    // Axis: 4220 at y=100, 10 px per USD downwards.
    private fun label(price: Double, x: Float = 1000f) = AxisLabel(PriceAxis_fmt(price), x, (100 + (4220 - price) * 10).toFloat())
    private fun PriceAxis_fmt(p: Double) = String.format(java.util.Locale.US, "%,.2f", p)

    @Test
    fun fit_linearAxis() {
        val m = PriceAxis.fit(listOf(4220.0, 4215.0, 4210.0, 4205.0).map { label(it) }, screenWidth = 1080)
        assertNotNull(m)
        assertEquals(150f, m!!.y(4215.0), 0.5f)
        assertEquals(4212.5, m.price(175f), 0.05)
    }

    @Test
    fun fit_dropsOutlierAndIgnoresLeftSide() {
        val labels = listOf(4220.0, 4215.0, 4210.0, 4205.0).map { label(it) } +
            AxisLabel("4,300.00", 1000f, 160f) + // misread
            AxisLabel("4,100.00", 200f, 500f) // our own overlay label on the left
        val m = PriceAxis.fit(labels, 1080)!!
        assertEquals(150f, m.y(4215.0), 0.5f)
    }

    @Test
    fun fit_needsThreeAndDescendingAxis() {
        assertNull(PriceAxis.fit(listOf(4220.0, 4215.0).map { label(it) }, 1080))
        val upsideDown = listOf(4220.0, 4215.0, 4210.0).map { AxisLabel(it.toString(), 1000f, (it - 4200).toFloat() * 10) }
        assertNull(PriceAxis.fit(upsideDown, 1080))
    }
}
