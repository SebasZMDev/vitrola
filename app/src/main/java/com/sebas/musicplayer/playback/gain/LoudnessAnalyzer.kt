package com.sebas.musicplayer.playback.gain

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext

/** Decodifica una canción entera (sin reproducirla) y mide su volumen. Tarda unos segundos. */
class LoudnessAnalyzer(private val context: Context) {

    /** null si el archivo no se pudo leer, es silencio o el decodificador se atascó. */
    suspend fun measure(uri: Uri): Loudness? = withContext(Dispatchers.Default) {
        var meter: LoudnessMeter? = null
        var meterRate = 0
        var meterChannels = 0
        val done = decode(uri) { buf, count, rate, channels ->
            val m = meter
            if (m == null || rate != meterRate || channels != meterChannels) {
                meter = LoudnessMeter(rate, channels)
                meterRate = rate
                meterChannels = channels
            }
            meter!!.add(buf, count)
        }
        if (done) meter?.result() else null
    }

    /** Pico (dBFS) de cada trozo de [PeakMath.BLOCK_MS]; null si no se pudo leer o el decodificador se atascó. */
    suspend fun peaks(uri: Uri): FloatArray? = withContext(Dispatchers.Default) {
        var meter: PeakMeter? = null
        var meterRate = 0
        var meterChannels = 0
        val done = decode(uri) { buf, count, rate, channels ->
            val m = meter
            if (m == null || rate != meterRate || channels != meterChannels) {
                meter = PeakMeter(rate, channels)
                meterRate = rate
                meterChannels = channels
            }
            meter!!.add(buf, count)
        }
        if (done) meter?.result() else null
    }

    /**
     * Decodifica [uri] y entrega las muestras (-1..1 intercaladas) a [onSamples] junto con el formato real.
     * true si llegó al final; false si no se pudo leer o el decodificador se atascó.
     */
    private suspend fun decode(
        uri: Uri,
        onSamples: (FloatArray, Int, Int, Int) -> Unit,
    ): Boolean {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return false
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            val dec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            codec = dec
            dec.configure(format, null, null, 0)
            dec.start()

            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var isFloat = false
            var buf = FloatArray(16384)
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            val durationUs =
                if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
            val guard = DecodeGuard(durationUs / 1000, nowMs = { System.nanoTime() / 1_000_000 })
            while (true) {
                coroutineContext.ensureActive()
                if (guard.timedOut()) return false
                if (!inputDone) {
                    val inIdx = dec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val n = extractor.readSampleData(dec.getInputBuffer(inIdx)!!, 0)
                        if (n < 0) {
                            dec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            dec.queueInputBuffer(inIdx, 0, n, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                        guard.progress()
                    }
                }
                val outIdx = dec.dequeueOutputBuffer(info, 10_000)
                if (outIdx >= 0 && (info.size > 0 || info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0)) {
                    guard.progress()
                } else if (outIdx != MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    guard.emptyOutput(inputDone)
                }
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val f = dec.outputFormat
                        isFloat = f.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                            f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                        rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    outIdx >= 0 -> {
                        val out = dec.getOutputBuffer(outIdx)!!.order(ByteOrder.nativeOrder())
                        out.position(info.offset)
                        out.limit(info.offset + info.size)
                        val count = if (isFloat) info.size / 4 else info.size / 2
                        if (buf.size < count) buf = FloatArray(count)
                        if (isFloat) out.asFloatBuffer().get(buf, 0, count)
                        else { val sb = out.asShortBuffer(); for (i in 0 until count) buf[i] = sb.get(i) / 32768f }
                        onSamples(buf, count, rate, channels)
                        dec.releaseOutputBuffer(outIdx, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                    }
                }
            }
            return true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            return false
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            extractor.release()
        }
    }
}
