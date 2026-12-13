package com.sebas.musicplayer.ui.nowplaying

import com.sebas.musicplayer.playback.gain.PeakCurveStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SongPeakProtectionTest {
    @get:Rule val tmp = TemporaryFolder()

    private val store by lazy { PeakCurveStore(tmp.newFolder()) }
    private val sut by lazy { SongPeakProtection(store, CoroutineScope(Dispatchers.Default)) }

    @Test fun no_curve_is_off() {
        sut.select(1)
        assertEquals(PeaksUi.Off, sut.state.value)
    }

    @Test fun stored_curve_is_on_and_recomputed_on_song_change() {
        store.save(2, floatArrayOf(-3f))
        sut.select(1)
        assertEquals(PeaksUi.Off, sut.state.value)
        sut.select(2)
        assertEquals(PeaksUi.On, sut.state.value)
    }

    @Test fun protect_goes_working_then_on_and_saves() = runBlocking {
        sut.select(1)
        val gate = CompletableDeferred<FloatArray?>()
        val job = sut.protect(1) { gate.await() }!!
        assertEquals(PeaksUi.Working, sut.state.value)
        gate.complete(floatArrayOf(-2f))
        job.join()
        assertEquals(PeaksUi.On, sut.state.value)
        assertNotNull(store.peaks(1))
    }

    @Test fun null_result_fails_without_saving() = runBlocking {
        sut.select(1)
        sut.protect(1) { null }!!.join()
        assertEquals(PeaksUi.Failed, sut.state.value)
        assertFalse(store.has(1))
    }

    @Test fun exception_fails_without_saving() = runBlocking {
        sut.select(1)
        sut.protect(1) { error("boom") }!!.join()
        assertEquals(PeaksUi.Failed, sut.state.value)
        assertFalse(store.has(1))
    }

    @Test fun cancelled_work_clears_working() = runBlocking {
        sut.select(1)
        val job = sut.protect(1) { throw kotlinx.coroutines.CancellationException("x") }!!
        job.join()
        assertFalse(sut.state.value == PeaksUi.Working)
        assertEquals(PeaksUi.Failed, sut.state.value)
    }

    @Test fun cancelling_the_job_clears_working() = runBlocking {
        sut.select(1)
        val gate = CompletableDeferred<FloatArray?>()
        val job = sut.protect(1) { gate.await() }!!
        job.cancelAndJoin()
        assertFalse(sut.state.value == PeaksUi.Working)
    }

    @Test fun unprotect_deletes_and_goes_off() = runBlocking {
        sut.select(1)
        sut.protect(1) { floatArrayOf(-2f) }!!.join()
        sut.unprotect(1)
        assertEquals(PeaksUi.Off, sut.state.value)
        assertFalse(store.has(1))
    }

    @Test fun result_belongs_to_analyzed_song_not_current() = runBlocking {
        sut.select(1)
        val gate = CompletableDeferred<FloatArray?>()
        val job = sut.protect(1) { gate.await() }!!
        sut.select(2)
        assertEquals(PeaksUi.Off, sut.state.value)
        gate.complete(floatArrayOf(-2f))
        job.join()
        assertEquals(PeaksUi.Off, sut.state.value)
        assertNotNull(store.peaks(1))
        sut.select(1)
        assertEquals(PeaksUi.On, sut.state.value)
    }

    @Test fun shared_instance_shows_working_to_second_consumer_and_rejects_double_tap() = runBlocking {
        sut.select(1)
        val gate = CompletableDeferred<FloatArray?>()
        val job = sut.protect(1) { gate.await() }!!
        // Otro consumidor (pantalla nueva) vuelve a la misma canción.
        sut.select(1)
        assertEquals(PeaksUi.Working, sut.state.value)
        assertNull(sut.protect(1) { floatArrayOf(-1f) })
        gate.complete(floatArrayOf(-2f))
        job.join()
        assertEquals(PeaksUi.On, sut.state.value)
    }
}
