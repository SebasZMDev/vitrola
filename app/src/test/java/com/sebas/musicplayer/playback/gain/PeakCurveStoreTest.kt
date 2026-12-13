package com.sebas.musicplayer.playback.gain

import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PeakCurveStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private val dir by lazy { tmp.newFolder() }
    private fun store() = PeakCurveStore(dir)

    @Test fun save_then_peaks_roundtrips() {
        val s = store()
        val p = floatArrayOf(-3f, Float.NEGATIVE_INFINITY, -20.5f)
        s.save(1, p)
        assertArrayEquals(p, s.peaks(1), 0f)
        assertArrayEquals(p, PeakCurveStore(dir).peaks(1), 0f)
    }

    @Test fun peaks_missing_is_null() = assertNull(store().peaks(9))

    @Test fun corrupt_file_is_null_not_crash() {
        val dir = tmp.newFolder()
        File(dir, "5.peaks").writeBytes(byteArrayOf(1, 2, 3))
        assertNull(PeakCurveStore(dir).peaks(5))
    }

    @Test fun delete_removes_file_and_cache() {
        val s = store()
        s.save(2, floatArrayOf(-1f))
        s.peaks(2)
        s.delete(2)
        assertNull(s.peaks(2))
        assertFalse(s.has(2))
    }

    @Test fun reduction_for_recomputes_when_gain_changes() {
        val s = store()
        s.save(3, floatArrayOf(-6f, -6f))
        val a = s.reductionFor(3, 0f)!!
        val b = s.reductionFor(3, 10f)!!
        assertArrayEquals(PeakMath.reduction(floatArrayOf(-6f, -6f), 0f), a, 0f)
        assertArrayEquals(PeakMath.reduction(floatArrayOf(-6f, -6f), 10f), b, 0f)
        assertTrue(b[0] < a[0])
        assertNull(s.reductionFor(99, 0f))
    }

    @Test fun save_after_a_miss_is_visible() {
        val s = store()
        assertNull(s.peaks(7))
        s.save(7, floatArrayOf(-4f))
        assertArrayEquals(floatArrayOf(-4f), s.peaks(7), 0f)
    }

    @Test fun delete_invalidates_memoized_reduction() {
        val s = store()
        s.save(8, floatArrayOf(-6f))
        assertNotNull(s.reductionFor(8, 0f))
        s.delete(8)
        assertNull(s.reductionFor(8, 0f))
    }

    @Test fun save_again_invalidates_memoized_reduction() {
        val s = store()
        s.save(10, floatArrayOf(-20f))
        val a = s.reductionFor(10, 0f)!!
        s.save(10, floatArrayOf(-6f))
        val b = s.reductionFor(10, 0f)!!
        assertTrue(b[0] < a[0])
    }

    @Test fun has_reflects_state() {
        val s = store()
        assertFalse(s.has(4))
        s.save(4, floatArrayOf(0f))
        assertTrue(s.has(4))
    }
}
