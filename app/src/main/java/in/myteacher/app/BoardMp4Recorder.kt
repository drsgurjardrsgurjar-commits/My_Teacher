package `in`.myteacher.app

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.AudioPlaybackCaptureConfiguration
import android.media.projection.MediaProjection
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.Surface
import android.view.Window
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Records the board rectangle as AVC video and captures this app's USAGE_MEDIA
 * playback (including eligible TTS) as AAC in the same MP4.
 */
internal class BoardMp4Recorder(
    private val context: Context,
    private val window: Window,
    private val boardBoundsInWindow: Rect,
    private val projection: MediaProjection,
    private val onFinished: (Uri?, String?) -> Unit
) {
    private val thread = HandlerThread("board-mp4-capture").apply { start() }
    private val handler = Handler(thread.looper)
    private val width = (boardBoundsInWindow.width() and -2).coerceAtLeast(2)
    private val height = (boardBoundsInWindow.height() and -2).coerceAtLeast(2)
    private val muxLock = Any()
    private val audioStopping = AtomicBoolean(false)
    private var videoCodec: MediaCodec? = null
    private var audioCodec: MediaCodec? = null
    private var audioRecord: AudioRecord? = null
    private var audioThread: Thread? = null
    private var inputSurface: Surface? = null
    private var muxer: MediaMuxer? = null
    private var muxerStarted = false
    private var videoFormatReady = false
    private var audioFormatReady = false
    private var videoTrack = -1
    private var audioTrack = -1
    private var outputUri: Uri? = null
    private var outputDescriptor: android.os.ParcelFileDescriptor? = null
    private var bitmap: Bitmap? = null
    private var framePending = false
    @Volatile private var stopping = false
    @Volatile private var finished = false

    fun start() {
        handler.post {
            try {
                check(Build.VERSION.SDK_INT >= 29) { "इस Android version में app-audio capture समर्थित नहीं है।" }
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, "MyTeacher_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.mp4")
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/My Teacher")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                outputUri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Movies/My Teacher में MP4 फ़ाइल नहीं बन सकी")
                outputDescriptor = context.contentResolver.openFileDescriptor(outputUri!!, "rw")
                    ?: error("MP4 फ़ाइल खोलना संभव नहीं हुआ")

                val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                    setInteger(MediaFormat.KEY_BIT_RATE, (width * height * 5).coerceAtLeast(1_500_000))
                    setInteger(MediaFormat.KEY_FRAME_RATE, 30)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
                }
                videoCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).also {
                    it.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    inputSurface = it.createInputSurface()
                    it.start()
                }
                val audioFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, 48000, 1).apply {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, 128000)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
                }
                audioCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).also {
                    it.configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    it.start()
                }
                muxer = MediaMuxer(outputDescriptor!!.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                startAudioCapture()
                captureNextFrame()
            } catch (e: Exception) {
                finishWithError(e.message ?: "Recording start failed")
            }
        }
    }

    private fun startAudioCapture() {
        val playbackConfig = AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(android.media.AudioAttributes.USAGE_MEDIA)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(48000)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()
        val minBuffer = AudioRecord.getMinBufferSize(48000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        check(minBuffer > 0) { "AudioRecord buffer configuration failed: $minBuffer" }
        audioRecord = AudioRecord.Builder()
            .setAudioPlaybackCaptureConfig(playbackConfig)
            .setAudioFormat(format)
            .setBufferSizeInBytes(maxOf(minBuffer * 2, 16384))
            .build()
        check(audioRecord?.state == AudioRecord.STATE_INITIALIZED) { "App audio capture initialize नहीं हुआ।" }
        audioRecord!!.startRecording()
        audioThread = Thread({ encodeAudioLoop() }, "board-audio-encoder").also { it.start() }
    }

    private fun encodeAudioLoop() {
        val recorder = audioRecord ?: return
        val encoder = audioCodec ?: return
        val pcm = ByteArray(8192)
        var totalSamples = 0L
        try {
            while (!audioStopping.get()) {
                val read = recorder.read(pcm, 0, pcm.size, AudioRecord.READ_BLOCKING)
                if (read <= 0) continue
                var offset = 0
                while (offset < read && !audioStopping.get()) {
                    val inputIndex = encoder.dequeueInputBuffer(10000)
                    if (inputIndex < 0) continue
                    val input = encoder.getInputBuffer(inputIndex) ?: continue
                    input.clear()
                    val count = minOf(read - offset, input.remaining())
                    input.put(pcm, offset, count)
                    val samples = count / 2
                    val pts = totalSamples * 1_000_000L / 48000L
                    encoder.queueInputBuffer(inputIndex, 0, count, pts, 0)
                    totalSamples += samples
                    offset += count
                }
                drainAudio(false)
            }
            val index = encoder.dequeueInputBuffer(10000)
            if (index >= 0) encoder.queueInputBuffer(index, 0, 0, totalSamples * 1_000_000L / 48000L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            drainAudio(true)
        } catch (_: Exception) {
            // Finalization below reports encoder/muxer errors if the stream could not complete.
        }
    }

    private fun drainAudio(endOfStream: Boolean) {
        val encoder = audioCodec ?: return
        val info = MediaCodec.BufferInfo()
        var done = false
        val deadline = System.currentTimeMillis() + 5000L
        while (!done) {
            val index = encoder.dequeueOutputBuffer(info, if (endOfStream) 10000L else 0L)
            when {
                index == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream || System.currentTimeMillis() > deadline) done = true
                }
                index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    synchronized(muxLock) {
                        check(!audioFormatReady) { "AAC output format changed twice" }
                        audioTrack = muxer!!.addTrack(encoder.outputFormat)
                        audioFormatReady = true
                        startMuxerIfReady()
                    }
                }
                index >= 0 -> {
                    val buffer = encoder.getOutputBuffer(index)
                    synchronized(muxLock) {
                        if (buffer != null && info.size > 0 && muxerStarted) {
                            buffer.position(info.offset)
                            buffer.limit(info.offset + info.size)
                            muxer!!.writeSampleData(audioTrack, buffer, info)
                        }
                    }
                    val eos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    encoder.releaseOutputBuffer(index, false)
                    if (eos) done = true
                }
            }
        }
    }

    private fun captureNextFrame() {
        if (stopping || finished || framePending) return
        val target = bitmap ?: return
        framePending = true
        try {
            PixelCopy.request(window, boardBoundsInWindow, target, { result ->
                framePending = false
                if (stopping || finished) {
                    finishEncoder()
                    return@request
                }
                if (result != PixelCopy.SUCCESS) {
                    finishWithError("Board frame capture failed: PixelCopy=$result")
                    return@request
                }
                try {
                    val canvas = inputSurface!!.lockCanvas(null)
                    try {
                        canvas.drawColor(android.graphics.Color.BLACK)
                        canvas.drawBitmap(target, null, Rect(0, 0, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
                    } finally {
                        inputSurface!!.unlockCanvasAndPost(canvas)
                    }
                    drainVideo(false)
                    handler.postDelayed({ captureNextFrame() }, 33L)
                } catch (e: Exception) {
                    finishWithError(e.message ?: "Frame encode failed")
                }
            }, handler)
        } catch (e: Exception) {
            framePending = false
            finishWithError(e.message ?: "PixelCopy request failed")
        }
    }

    private fun startMuxerIfReady() {
        if (!muxerStarted && videoFormatReady && audioFormatReady) {
            muxer!!.start()
            muxerStarted = true
        }
    }

    private fun drainVideo(endOfStream: Boolean) {
        val encoder = videoCodec ?: return
        if (endOfStream) encoder.signalEndOfInputStream()
        val info = MediaCodec.BufferInfo()
        var done = false
        val deadline = System.currentTimeMillis() + 5000L
        while (!done) {
            val index = encoder.dequeueOutputBuffer(info, if (endOfStream) 10000L else 0L)
            when {
                index == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream || System.currentTimeMillis() > deadline) done = true
                }
                index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> synchronized(muxLock) {
                    check(!videoFormatReady) { "AVC output format changed twice" }
                    videoTrack = muxer!!.addTrack(encoder.outputFormat)
                    videoFormatReady = true
                    startMuxerIfReady()
                }
                index >= 0 -> {
                    val buffer = encoder.getOutputBuffer(index)
                    synchronized(muxLock) {
                        if (buffer != null && info.size > 0 && muxerStarted) {
                            buffer.position(info.offset)
                            buffer.limit(info.offset + info.size)
                            muxer!!.writeSampleData(videoTrack, buffer, info)
                        }
                    }
                    val eos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    encoder.releaseOutputBuffer(index, false)
                    if (eos) done = true
                }
            }
        }
    }

    fun stop() {
        if (stopping || finished) return
        stopping = true
        audioStopping.set(true)
        runCatching { audioRecord?.stop() }
        handler.post {
            if (!framePending) finishEncoder()
        }
    }

    private fun finishEncoder() {
        if (finished) return
        try {
            audioStopping.set(true)
            runCatching { audioRecord?.stop() }
            audioThread?.join(6000L)
            drainVideo(true)
            synchronized(muxLock) {
                check(muxerStarted) { "Video/audio encoder formats तैयार नहीं हुए; MP4 finalize नहीं हो सका।" }
            }
            closeResources()
            outputUri?.let { uri ->
                val values = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                context.contentResolver.update(uri, values, null, null)
            }
            finished = true
            onFinished(outputUri, null)
            thread.quitSafely()
        } catch (e: Exception) {
            finishWithError(e.message ?: "MP4 finalization failed")
        }
    }

    private fun finishWithError(message: String) {
        if (finished) return
        finished = true
        audioStopping.set(true)
        runCatching { audioRecord?.stop() }
        runCatching { audioThread?.join(1500L) }
        closeResources()
        outputUri?.let { context.contentResolver.delete(it, null, null) }
        onFinished(null, message)
        thread.quitSafely()
    }

    private fun closeResources() {
        runCatching { audioRecord?.release() }
        audioRecord = null
        runCatching { videoCodec?.stop() }
        runCatching { videoCodec?.release() }
        videoCodec = null
        runCatching { audioCodec?.stop() }
        runCatching { audioCodec?.release() }
        audioCodec = null
        runCatching { inputSurface?.release() }
        inputSurface = null
        runCatching { synchronized(muxLock) { if (muxerStarted) muxer?.stop() } }
        runCatching { muxer?.release() }
        muxer = null
        runCatching { outputDescriptor?.close() }
        outputDescriptor = null
        bitmap?.recycle()
        bitmap = null
        runCatching { projection.stop() }
    }
}
