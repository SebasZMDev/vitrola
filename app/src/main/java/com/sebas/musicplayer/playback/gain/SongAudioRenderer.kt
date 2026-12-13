package com.sebas.musicplayer.playback.gain

import android.content.Context
import android.os.Handler
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.MediaSource
import java.nio.ByteBuffer

/** De qué canción es cada tramo de audio, identificado por su desplazamiento en la línea de tiempo. */
class StreamSongs {
    private val songs = LinkedHashMap<Long, Long>()

    fun put(offsetUs: Long, songId: Long) {
        songs[offsetUs] = songId
        // El reproductor solo lee un par de canciones por adelantado.
        while (songs.size > 8) songs.remove(songs.keys.first())
    }

    fun songAt(offsetUs: Long): Long? = songs[offsetUs]
}

/**
 * Pone el volumen propio según el audio que se está procesando, no según lo que ya suena: el audio va
 * por delante, y esperar el aviso de "cambió la canción" dejaba el comienzo con el volumen anterior.
 */
@OptIn(UnstableApi::class)
class SongAudioRenderer(
    context: Context,
    codecAdapterFactory: MediaCodecAdapter.Factory,
    selector: MediaCodecSelector,
    enableDecoderFallback: Boolean,
    handler: Handler,
    listener: AudioRendererEventListener,
    sink: AudioSink,
    private val processor: GainAudioProcessor,
    private val gainOf: (Long) -> Float,
    private val peakProcessor: PeakCurveAudioProcessor,
    private val curveOf: (songId: Long, gainDb: Float) -> FloatArray?,
) : MediaCodecAudioRenderer(context, codecAdapterFactory, selector, enableDecoderFallback, handler, listener, sink) {

    private val streams = StreamSongs()
    private var playingId: Long? = null

    override fun onStreamChanged(formats: Array<Format>, startPositionUs: Long, offsetUs: Long, mediaPeriodId: MediaSource.MediaPeriodId) {
        val index = timeline.getIndexOfPeriod(mediaPeriodId.periodUid)
        if (index >= 0) {
            val window = timeline.getPeriod(index, Timeline.Period()).windowIndex
            timeline.getWindow(window, Timeline.Window()).mediaItem.mediaId.toLongOrNull()?.let { streams.put(offsetUs, it) }
        }
        super.onStreamChanged(formats, startPositionUs, offsetUs, mediaPeriodId)
    }

    override fun processOutputBuffer(
        positionUs: Long,
        elapsedRealtimeUs: Long,
        codec: MediaCodecAdapter?,
        buffer: ByteBuffer?,
        bufferIndex: Int,
        bufferFlags: Int,
        sampleCount: Int,
        bufferPresentationTimeUs: Long,
        isDecodeOnlyBuffer: Boolean,
        isLastBuffer: Boolean,
        format: Format,
    ): Boolean {
        val id = streams.songAt(outputStreamOffsetUs)
        val gain = id?.let(gainOf) ?: 0f
        if (id != playingId) {
            playingId = id
            Log.d("ZmGain", "audio de la canción $id con $gain dB")
        }
        // En cada trozo: así un cambio desde el control de volumen también se oye al momento.
        processor.gainDb = gain
        peakProcessor.curve = id?.let { curveOf(it, gain) }
        // bufferPresentationTimeUs ya incluye outputStreamOffsetUs (BaseRenderer.readSource lo suma, Media3 1.8.0).
        peakProcessor.positionUs = bufferPresentationTimeUs - outputStreamOffsetUs
        return super.processOutputBuffer(
            positionUs, elapsedRealtimeUs, codec, buffer, bufferIndex, bufferFlags, sampleCount,
            bufferPresentationTimeUs, isDecodeOnlyBuffer, isLastBuffer, format,
        )
    }
}
