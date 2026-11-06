package io.github.vanowarna.afterlens.core.server

import android.graphics.Bitmap
import android.os.SystemClock
import com.pedro.library.base.StreamBase
import com.pedro.library.view.TakePhotoCallback
import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.http.JpegSource
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt

/**
 * Snapshot and MJPEG frames (F-10, F-11) read from the stream's GL pipeline with RootEncoder's
 * photo API (`GlStreamInterface.takePhoto`), so they show exactly what the RTSP stream shows:
 * the camera or the test pattern, in the stream's orientation.
 *
 * Nothing runs until a frame is asked for: each call requests one frame from the GL thread,
 * which reads it back as a Bitmap at the encoder size. Scaling (to fit 1280 × 720, or 720 × 1280
 * for a portrait stream) and JPEG compression (quality 85) happen on the calling HTTP thread,
 * never on the GL thread. Calls within [FRESH_MS] of the last capture share its JPEG, so several
 * MJPEG viewers don't multiply the work.
 *
 * @param stream the running stream, or null when stopped.
 */
internal class GlJpegSource(private val stream: () -> StreamBase?) : JpegSource {

    private class Frame(
        val maxWidth: Int,
        val maxHeight: Int,
        val jpeg: ByteArray,
        val takenAt: Long
    )

    private val lock = Any()
    private var cached: Frame? = null

    override fun latestJpeg(maxWidth: Int, maxHeight: Int): ByteArray? = synchronized(lock) {
        val now = SystemClock.elapsedRealtime()
        cached?.let {
            if (it.maxWidth == maxWidth && it.maxHeight == maxHeight &&
                now - it.takenAt < FRESH_MS
            ) {
                return it.jpeg
            }
        }
        val target = stream()?.takeIf { it.isStreaming } ?: return null
        val bitmap = capture(target) ?: return null
        val jpeg = try {
            encode(bitmap, maxWidth, maxHeight)
        } finally {
            bitmap.recycle()
        }
        cached = Frame(maxWidth, maxHeight, jpeg, SystemClock.elapsedRealtime())
        jpeg
    }

    override fun onDemandChanged(active: Boolean) {
        Logger.i(TAG, if (active) "MJPEG viewer connected" else "No MJPEG viewers")
        if (!active) synchronized(lock) { cached = null }
    }

    /** One frame from the GL thread, or null if none arrives within [CAPTURE_TIMEOUT_MS]. */
    private fun capture(target: StreamBase): Bitmap? {
        val done = CountDownLatch(1)
        val result = AtomicReference<Bitmap?>()
        val abandoned = AtomicBoolean(false)
        val glInterface = target.getGlInterface()
        glInterface.takePhoto(
            TakePhotoCallback { bitmap ->
                // GL thread: only hand the frame over.
                if (abandoned.get()) {
                    bitmap.recycle()
                } else {
                    result.set(bitmap)
                    done.countDown()
                }
            }
        )
        val arrived = try {
            done.await(CAPTURE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            false
        }
        if (!arrived) {
            abandoned.set(true)
            glInterface.takePhoto(null)
            // The frame may have arrived just after the timeout.
            result.getAndSet(null)?.recycle()
            Logger.w(TAG, "No frame from the GL pipeline within $CAPTURE_TIMEOUT_MS ms")
            return null
        }
        return result.get()
    }

    private fun encode(bitmap: Bitmap, maxWidth: Int, maxHeight: Int): ByteArray {
        // Fit the long side to the long side of the box, so a portrait stream stays 720 × 1280.
        val portrait = bitmap.height > bitmap.width
        val boxWidth = if (portrait) minOf(maxWidth, maxHeight) else maxOf(maxWidth, maxHeight)
        val boxHeight = if (portrait) maxOf(maxWidth, maxHeight) else minOf(maxWidth, maxHeight)
        val scale =
            minOf(1f, boxWidth.toFloat() / bitmap.width, boxHeight.toFloat() / bitmap.height)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).roundToInt().coerceAtLeast(1),
                (bitmap.height * scale).roundToInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        try {
            val out = ByteArrayOutputStream(JPEG_BUFFER_BYTES)
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            return out.toByteArray()
        } finally {
            if (scaled !== bitmap) scaled.recycle()
        }
    }

    private companion object {
        const val TAG = "JpegSource"
        const val JPEG_QUALITY = 85
        const val JPEG_BUFFER_BYTES = 128 * 1024
        const val CAPTURE_TIMEOUT_MS = 1_000L

        /** Just under one frame at the highest MJPEG rate (15 fps). */
        const val FRESH_MS = 60L
    }
}
