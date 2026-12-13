package com.sebas.musicplayer.playback.gain

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PeakCurveAudioProcessorTest {
    private fun processor(): PeakCurveAudioProcessor = PeakCurveAudioProcessor().also {
        it.configure(AudioProcessor.AudioFormat(1000, 1, C.ENCODING_PCM_16BIT))
        it.flush()
    }

    private fun run(p: PeakCurveAudioProcessor, samples: ShortArray): ShortArray {
        val buf = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.nativeOrder())
        samples.forEach { buf.putShort(it) }
        buf.flip()
        p.queueInput(buf)
        val out = p.output.order(ByteOrder.nativeOrder())
        return ShortArray(out.remaining() / 2) { out.getShort() }
    }

    private fun loud(n: Int) = ShortArray(n) { 10000 }

    @Test fun no_curve_passes_audio_unchanged() {
        val input = loud(50)
        assertEquals(input.toList(), run(processor(), input).toList())
    }

    @Test fun reduction_minus_6db_halves_amplitude() {
        val p = processor()
        p.curve = floatArrayOf(-6.0206f, -6.0206f)
        val out = run(p, loud(50))
        out.forEach { assertEquals(5000f, it.toFloat(), 5f) }
    }

    @Test fun position_selects_the_block() {
        val p = processor()
        p.curve = floatArrayOf(0f, -6.0206f, 0f)
        // Trozos de 100 ms: el 1 empieza en 100 ms. Un fotograma = 1 ms.
        p.positionUs = 100_000
        assertEquals(5000f, run(p, loud(1))[0].toFloat(), 5f)
        p.positionUs = 200_000
        assertEquals(10000f, run(p, loud(1))[0].toFloat(), 5f)
    }

    @Test fun silence_stays_silence() {
        val p = processor()
        p.curve = floatArrayOf(-12f)
        assertEquals(List(20) { 0.toShort() }, run(p, ShortArray(20)).toList())
    }

    @Test fun unsupported_encoding_throws() {
        assertThrows(AudioProcessor.UnhandledAudioFormatException::class.java) {
            PeakCurveAudioProcessor().configure(AudioProcessor.AudioFormat(1000, 1, C.ENCODING_PCM_24BIT))
        }
    }
}
