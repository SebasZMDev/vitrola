package com.sebas.musicplayer.playback.gain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PeakMathTest {
    @Test
    fun meter_one_block_peak() {
        val m = PeakMeter(1000, 1)
        val s = FloatArray(100) { 0.5f }
        s[50] = -1f
        m.add(s, s.size)
        val r = m.result()
        assertEquals(1, r.size)
        assertEquals(0f, r[0], 0.01f)
    }

    @Test
    fun meter_stereo_takes_max_of_channels() {
        val m = PeakMeter(1000, 2)
        val s = FloatArray(200) { if (it % 2 == 0) 0.1f else 0.5f }
        m.add(s, s.size)
        val r = m.result()
        assertEquals(1, r.size)
        assertEquals(-6.02f, r[0], 0.01f)
    }

    @Test
    fun meter_silence_is_negative_infinity() {
        val m = PeakMeter(1000, 1)
        m.add(FloatArray(100), 100)
        val r = m.result()
        assertEquals(1, r.size)
        assertEquals(Float.NEGATIVE_INFINITY, r[0], 0f)
    }

    @Test
    fun meter_partial_last_block_is_included() {
        val m = PeakMeter(1000, 1)
        val s = FloatArray(150) { 0.5f }
        m.add(s, 100)
        m.add(s, 50)
        val r = m.result()
        assertEquals(2, r.size)
        assertEquals(-6.02f, r[1], 0.01f)
    }

    @Test
    fun reduction_is_zero_under_ceiling() {
        val r = PeakMath.reduction(floatArrayOf(-20f, -20f, -20f), 0f)
        assertTrue(r.all { it == 0f })
    }

    @Test
    fun reduction_pulls_peak_down_to_ceiling() {
        val r = PeakMath.reduction(floatArrayOf(-30f, -30f, -30f, -2f, -30f), 0f)
        assertEquals(-10f, r[3], 0.01f)
    }

    @Test
    fun reduction_counts_song_gain() {
        val r = PeakMath.reduction(floatArrayOf(-14f), 6f)
        assertEquals(-4f, r[0], 0.01f)
    }

    @Test
    fun reduction_starts_before_the_peak() {
        val r = PeakMath.reduction(floatArrayOf(-30f, -30f, -30f, -2f), 0f)
        assertTrue(r[1] < 0f)
        assertTrue(r[2] < 0f)
    }

    @Test
    fun reduction_at_interpolates() {
        val curve = floatArrayOf(0f, -10f)
        // los trozos están a 100 ms: 50 ms es la mitad del camino entre ambos
        assertEquals(-5f, PeakMath.reductionAt(curve, 50_000L), 0.01f)
    }

    @Test
    fun reduction_at_empty_curve_is_zero() {
        assertEquals(0f, PeakMath.reductionAt(FloatArray(0), 1_000L), 0f)
    }

    @Test
    fun reduction_at_negative_position_uses_first() {
        assertEquals(-3f, PeakMath.reductionAt(floatArrayOf(-3f, -8f), -500L), 0f)
    }

    @Test
    fun reduction_of_negative_infinity_peak_is_zero() {
        val r = PeakMath.reduction(floatArrayOf(Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY), 0f)
        assertEquals(0f, r[0], 0f)
        assertEquals(0f, r[1], 0f)
    }

    @Test
    fun reduction_at_past_end_uses_last_value() {
        val c = floatArrayOf(0f, -3f, -9f)
        assertEquals(-9f, PeakMath.reductionAt(c, 10_000_000L), 0f)
    }

    @Test
    fun reduction_of_empty_is_empty() {
        assertEquals(0, PeakMath.reduction(FloatArray(0), 3f).size)
    }
}
