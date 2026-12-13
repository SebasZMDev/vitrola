package com.sebas.musicplayer.playback.gain

import kotlin.math.abs
import kotlin.math.log10

/** Protección de picos: cuentas puras (sin Android) para poder probarlas. */
object PeakMath {
    /** Techo al que se bajan los picos (dBFS). */
    const val CEILING_DB = -12f

    /** Duración de cada trozo medido. */
    const val BLOCK_MS = 100

    /** Trozos de anticipación: la bajada empieza ~200 ms antes del pico. */
    private const val LOOKAHEAD = 2

    /**
     * dB a restar (<= 0) en cada trozo para que, con [gainDb] aplicado, ningún pico pase de [ceilingDb].
     * Cada trozo toma el mínimo de sí mismo, los [LOOKAHEAD] siguientes y el anterior (soltado).
     */
    fun reduction(peaksDb: FloatArray, gainDb: Float, ceilingDb: Float = CEILING_DB): FloatArray {
        val raw = FloatArray(peaksDb.size) { minOf(0f, ceilingDb - (peaksDb[it] + gainDb)) }
        return FloatArray(raw.size) { i ->
            var m = raw[i]
            for (j in maxOf(0, i - 1)..minOf(raw.size - 1, i + LOOKAHEAD)) m = minOf(m, raw[j])
            m
        }
    }

    /** Reducción en [positionUs], interpolando entre trozos; fuera de rango usa el extremo. */
    fun reductionAt(curve: FloatArray, positionUs: Long): Float {
        if (curve.isEmpty()) return 0f
        val pos = positionUs / (BLOCK_MS * 1000.0)
        if (pos <= 0.0) return curve[0]
        val i = pos.toInt()
        if (i >= curve.size - 1) return curve[curve.size - 1]
        val frac = (pos - i).toFloat()
        return curve[i] + (curve[i + 1] - curve[i]) * frac
    }
}

/** Mide el pico (dBFS) de cada trozo de [PeakMath.BLOCK_MS]. Recibe muestras -1..1 intercaladas. */
class PeakMeter(sampleRate: Int, private val channels: Int) {
    private val blockSize = (sampleRate * PeakMath.BLOCK_MS / 1000).coerceAtLeast(1) * channels
    private val peaks = ArrayList<Float>()
    private var peak = 0f
    private var count = 0

    fun add(samples: FloatArray, count: Int) {
        for (i in 0 until count) {
            val a = abs(samples[i])
            if (a > peak) peak = a
            if (++this.count == blockSize) flush()
        }
    }

    private fun flush() {
        peaks += if (peak > 0f) 20f * log10(peak) else Float.NEGATIVE_INFINITY
        peak = 0f
        count = 0
    }

    /** Un pico por trozo; el último puede ser parcial. Silencio = -infinito. */
    fun result(): FloatArray {
        val out = peaks.toMutableList()
        if (count > 0) out += if (peak > 0f) 20f * log10(peak) else Float.NEGATIVE_INFINITY
        return out.toFloatArray()
    }
}
