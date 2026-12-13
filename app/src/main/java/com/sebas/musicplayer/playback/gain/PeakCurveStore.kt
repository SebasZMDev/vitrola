package com.sebas.musicplayer.playback.gain

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

/** Guarda los picos por trozo de cada canción (`<id>.peaks`) y memoiza la reducción de la última ganancia usada. */
class PeakCurveStore(private val dir: File) {
    private class Reduction(val gainDb: Float, val curve: FloatArray)

    private val cache = HashMap<Long, FloatArray>()
    private val reductions = HashMap<Long, Reduction>()
    private val missing = HashSet<Long>()

    private fun file(songId: Long) = File(dir, "$songId.peaks")

    @Synchronized
    fun save(songId: Long, peaksDb: FloatArray) {
        dir.mkdirs()
        val tmp = File(dir, "$songId.peaks.tmp")
        DataOutputStream(tmp.outputStream().buffered()).use { out ->
            out.writeInt(peaksDb.size)
            peaksDb.forEach { out.writeFloat(it) }
        }
        val target = file(songId)
        if (!tmp.renameTo(target)) {
            target.delete()
            check(tmp.renameTo(target)) { "No se pudo guardar ${target.name}" }
        }
        cache[songId] = peaksDb.copyOf()
        reductions.remove(songId)
        missing.remove(songId)
    }

    @Synchronized
    fun peaks(songId: Long): FloatArray? {
        cache[songId]?.let { return it }
        if (songId in missing) return null
        val f = file(songId)
        if (!f.isFile) {
            missing.add(songId)
            return null
        }
        val read = runCatching {
            DataInputStream(f.inputStream().buffered()).use { input ->
                val n = input.readInt()
                require(n >= 0 && f.length() == 4L + 4L * n)
                FloatArray(n) { input.readFloat() }
            }
        }.getOrNull() ?: return null
        cache[songId] = read
        return read
    }

    @Synchronized
    fun has(songId: Long): Boolean = file(songId).isFile

    @Synchronized
    fun delete(songId: Long) {
        file(songId).delete()
        cache.remove(songId)
        reductions.remove(songId)
        missing.add(songId)
    }

    @Synchronized
    fun reductionFor(songId: Long, gainDb: Float): FloatArray? {
        reductions[songId]?.takeIf { it.gainDb == gainDb }?.let { return it.curve }
        val p = peaks(songId) ?: return null
        val curve = PeakMath.reduction(p, gainDb)
        reductions[songId] = Reduction(gainDb, curve)
        return curve
    }
}
