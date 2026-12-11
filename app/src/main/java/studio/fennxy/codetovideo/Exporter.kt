package studio.fennxy.codetovideo

import android.graphics.Color
import android.media.*

object Exporter {
    val RES = listOf(
        "1K" to (1920 to 1080), "2K" to (2560 to 1440), "3K" to (3200 to 1800), "4K" to (3840 to 2160),
        "5K" to (5120 to 2880), "6K" to (6144 to 3456), "7K" to (7168 to 4032), "8K" to (7680 to 4320)
    )

    /** Cari encoder HW/SW di device ini yang sanggup ukuran w x h. */
    fun pickMime(w: Int, h: Int): String? = listOf(MediaFormat.MIMETYPE_VIDEO_AVC, MediaFormat.MIMETYPE_VIDEO_HEVC).firstOrNull { mime ->
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { i ->
            i.isEncoder && mime in i.supportedTypes &&
                i.getCapabilitiesForType(mime).videoCapabilities?.isSizeSupported(w, h) == true
        }
    }

    fun export(code: String, w: Int, h: Int, fps: Int, seconds: Int, out: java.io.File, onProgress: (Float) -> Unit) {
        val runner = ScriptRunner(code)
        val mime = pickMime(w, h) ?: error("Device tidak support encode ${w}x$h")
        val fmt = MediaFormat.createVideoFormat(mime, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, (w.toLong() * h * fps / 10).coerceAtMost(200_000_000L).toInt())
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val codec = MediaCodec.createEncoderByType(mime)
        codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val surface = codec.createInputSurface()
        codec.start()
        val muxer = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var track = -1; var started = false; var written = 0L
        val info = MediaCodec.BufferInfo()

        fun drain(eos: Boolean) {
            while (true) {
                val i = codec.dequeueOutputBuffer(info, if (eos) 10_000 else 0)
                when {
                    i == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!eos) return
                    i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> { track = muxer.addTrack(codec.outputFormat); muxer.start(); started = true }
                    i >= 0 -> {
                        if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                        if (info.size > 0 && started) {
                            info.presentationTimeUs = written * 1_000_000L / fps  // timestamp deterministik
                            muxer.writeSampleData(track, codec.getOutputBuffer(i)!!, info); written++
                        }
                        codec.releaseOutputBuffer(i, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                    }
                }
            }
        }

        try {
            val total = seconds * fps
            for (f in 0 until total) {
                val c = surface.lockHardwareCanvas()
                try { c.drawColor(Color.BLACK); runner.render(c, f / fps.toFloat(), w, h) } finally { surface.unlockCanvasAndPost(c) }
                runner.error?.let { error("Error di script: $it") }
                drain(false); onProgress(f / total.toFloat())
            }
            codec.signalEndOfInputStream(); drain(true); onProgress(1f)
        } finally {
            runCatching { codec.stop() }; codec.release(); surface.release()
            runCatching { if (started) muxer.stop() }; muxer.release()
        }
    }
}
