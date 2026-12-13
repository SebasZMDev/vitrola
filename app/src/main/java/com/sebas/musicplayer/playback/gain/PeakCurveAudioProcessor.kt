package com.sebas.musicplayer.playback.gain

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Baja los picos de la canción con la curva guardada (dB a restar por trozo, ver [PeakMath]).
 * Va después de [GainAudioProcessor]. El renderer fija [curve] y [positionUs] antes de cada trozo.
 */
@OptIn(UnstableApi::class)
class PeakCurveAudioProcessor : BaseAudioProcessor() {

    /** Reducción por trozo de la canción que suena; null = no tocar el audio. */
    @Volatile var curve: FloatArray? = null

    /** Posición dentro de la canción del primer fotograma del trozo que entra. */
    @Volatile var positionUs: Long = 0

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val enc = inputAudioFormat.encoding
        if (enc != C.ENCODING_PCM_16BIT && enc != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size)
        val curve = curve
        val input = inputBuffer.order(ByteOrder.nativeOrder())
        if (curve == null || curve.isEmpty()) {
            out.put(input)
        } else {
            val channels = inputAudioFormat.channelCount
            val usPerFrame = 1_000_000.0 / inputAudioFormat.sampleRate
            val isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
            val start = positionUs
            var frame = 0L
            while (input.hasRemaining()) {
                val pos = start + (frame * usPerFrame).toLong()
                val f = GainMath.factor(PeakMath.reductionAt(curve, pos))
                for (c in 0 until channels) {
                    if (f == 1f) {
                        if (isFloat) out.putFloat(input.getFloat()) else out.putShort(input.getShort())
                    } else if (isFloat) {
                        out.putFloat(GainMath.apply(input.getFloat(), f))
                    } else {
                        val s = GainMath.apply(input.getShort() / 32768f, f)
                        out.putShort((s * 32767f).toInt().coerceIn(-32768, 32767).toShort())
                    }
                }
                frame++
            }
        }
        out.flip()
    }
}
