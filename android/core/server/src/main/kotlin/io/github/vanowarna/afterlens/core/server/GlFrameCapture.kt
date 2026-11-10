package io.github.vanowarna.afterlens.core.server

import android.graphics.Bitmap
import com.pedro.library.base.StreamBase
import com.pedro.library.view.TakePhotoCallback
import io.github.vanowarna.afterlens.core.common.Logger
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Reads one frame of the stream back from RootEncoder's GL pipeline (`takePhoto`), at the
 * encoder size and with the stream's orientation. Used by snapshots/MJPEG ([GlJpegSource]) and
 * the Pro panel histogram ([RtspStreamEngine.sampleHistogram]).
 *
 * RootEncoder keeps a single photo callback, so captures are serialized here: two callers never
 * overwrite each other's request. Blocks the calling thread (never call it on the main thread)
 * for at most [timeoutMillis].
 */
internal object GlFrameCapture {
    private const val TAG = "GlFrameCapture"
    const val DEFAULT_TIMEOUT_MS = 1_000L

    private val lock = Any()

    /** One frame (the caller recycles it), or null if none arrives in time. */
    fun capture(target: StreamBase, timeoutMillis: Long = DEFAULT_TIMEOUT_MS): Bitmap? =
        synchronized(lock) { captureLocked(target, timeoutMillis) }

    private fun captureLocked(target: StreamBase, timeoutMillis: Long): Bitmap? {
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
            done.await(timeoutMillis, TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            false
        }
        if (!arrived) {
            abandoned.set(true)
            glInterface.takePhoto(null)
            // The frame may have arrived just after the timeout.
            result.getAndSet(null)?.recycle()
            Logger.w(TAG, "No frame from the GL pipeline within $timeoutMillis ms")
            return null
        }
        return result.get()
    }
}
