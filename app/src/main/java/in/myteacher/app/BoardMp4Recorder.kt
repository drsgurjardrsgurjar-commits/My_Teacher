package `in`.myteacher.app

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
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

/**
 * Captures only the supplied board rectangle from the app window.
 * Video-only first stage: system playback audio muxing is a separate consented pipeline.
 */
internal class BoardMp4Recorder(
    private val context: Context,
    private val window: Window,
    private val boardBoundsInWindow: Rect,
    private val onFinished: (Uri?, String?) -> Unit
) {
    private val thread = HandlerThread("board-mp4-capture").apply { start() }
    private val handler = Handler(thread.looper)
    private val width = (boardBoundsInWindow.width() and -2).coerceAtLeast(2)
    private val height = (boardBoundsInWindow.height() and -2).coerceAtLeast(2)
    private var codec: MediaCodec? = null
    private var inputSurface: Surface? = null
    private var muxer: MediaMuxer? = null
    private var muxerStarted = false
    private var videoTrack = -1
    private var outputUri: Uri? = null
    private var outputDescriptor: android.os.ParcelFileDescriptor? = null
    private var bitmap: Bitmap? = null
    private var framePending = false
    @Volatile private var stopping = false
    @Volatile private var finished = false

    fun start() {
        handler.post {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, "MyTeacher_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.mp4")
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/My Teacher")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                outputUri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Movies/My Teacher में MP4 फ़ाइल नहीं बन सकी")
                outputDescriptor = context.contentResolver.openFileDescriptor(outputUri!!, "rw")
                    ?: error("MP4 फ़ाइल खोलना संभव नहीं हुआ")
                val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                    setInteger(MediaFormat.KEY_BIT_RATE, (width * height * 5).coerceAtLeast(1_500_000))
                    setInteger(MediaFormat.KEY_FRAME_RATE, 30)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
                }
                codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).also {
                    it.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    inputSurface = it.createInputSurface()
                    it.start()
                }
                muxer = MediaMuxer(outputDescriptor!!.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                captureNextFrame()
            } catch (e: Exception) {
                finishWithError(e.message ?: "Recording start failed")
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
                    val canvas: Canvas = inputSurface!!.lockCanvas(null)
                    try {
                        canvas.drawColor(android.graphics.Color.BLACK)
                        canvas.drawBitmap(target, null, Rect(0, 0, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
                    } finally {
                        inputSurface!!.unlockCanvasAndPost(canvas)
                    }
                    drainEncoder(false)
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

    fun stop() {
        stopping = true
        handler.post {
            if (!framePending) finishEncoder()
        }
    }

    private fun drainEncoder(endOfStream: Boolean) {
        val encoder = codec ?: return
        if (endOfStream) encoder.signalEndOfInputStream()
        val info = MediaCodec.BufferInfo()
        var keepDraining = true
        var reachedEndOfStream = false
        val drainDeadline = System.currentTimeMillis() + 5_000L
        while (keepDraining && !reachedEndOfStream) {
            val index = encoder.dequeueOutputBuffer(info, if (endOfStream) 10_000L else 0L)
            when {
                index == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    keepDraining = endOfStream && System.currentTimeMillis() < drainDeadline
                }
                index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (muxerStarted) error("Encoder output format changed twice")
                    videoTrack = muxer!!.addTrack(encoder.outputFormat)
                    muxer!!.start()
                    muxerStarted = true
                }
                index >= 0 -> {
                    val buffer: ByteBuffer? = encoder.getOutputBuffer(index)
                    if (buffer != null && info.size > 0 && muxerStarted) {
                        buffer.position(info.offset)
                        buffer.limit(info.offset + info.size)
                        muxer!!.writeSampleData(videoTrack, buffer, info)
                    }
                    reachedEndOfStream = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    encoder.releaseOutputBuffer(index, false)
                    if (reachedEndOfStream) keepDraining = false
                }
            }
        }
    }

    private fun finishEncoder() {
        if (finished) return
        try {
            codec?.let { drainEncoder(true) }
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
        closeResources()
        outputUri?.let { context.contentResolver.delete(it, null, null) }
        onFinished(null, message)
        thread.quitSafely()
    }

    private fun closeResources() {
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        codec = null
        runCatching { inputSurface?.release() }
        inputSurface = null
        runCatching { if (muxerStarted) muxer?.stop() }
        runCatching { muxer?.release() }
        muxer = null
        runCatching { outputDescriptor?.close() }
        outputDescriptor = null
        bitmap?.recycle()
        bitmap = null
    }
}
