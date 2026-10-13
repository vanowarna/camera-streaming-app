package io.github.vanowarna.afterlens.core.server

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.SurfaceTexture
import android.graphics.Typeface
import android.view.Surface
import com.pedro.encoder.input.sources.video.VideoSource
import io.github.vanowarna.afterlens.core.common.Logger
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * A generated test pattern (D-11): SMPTE-like colour bars, a moving white bar, a frame counter and
 * the wall-clock time. It lets CI and the debug menu test the whole encode → RTSP path without a
 * camera, and the moving parts make frozen video easy to spot.
 */
class SyntheticVideoSource : VideoSource() {

    private val running = AtomicBoolean(false)
    private var thread: Thread? = null
    private var surface: Surface? = null

    override fun create(width: Int, height: Int, fps: Int, rotation: Int): Boolean =
        width > 0 && height > 0 && fps > 0

    override fun start(surfaceTexture: SurfaceTexture) {
        this.surfaceTexture = surfaceTexture
        if (!running.compareAndSet(false, true)) return
        surfaceTexture.setDefaultBufferSize(width, height)
        val target = Surface(surfaceTexture)
        surface = target
        thread = Thread({ renderLoop(target) }, "synthetic-source").apply { start() }
    }

    override fun stop() {
        running.set(false)
        thread?.join(STOP_TIMEOUT_MS)
        thread = null
        surface?.release()
        surface = null
    }

    override fun release() = Unit

    override fun isRunning(): Boolean = running.get()

    private fun renderLoop(target: Surface) {
        val frameIntervalNanos = 1_000_000_000L / fps
        val painter = PatternPainter(width, height)
        var frame = 0L
        var nextFrameAt = System.nanoTime()
        while (running.get()) {
            try {
                val canvas = target.lockCanvas(null)
                try {
                    painter.draw(canvas, frame)
                } finally {
                    target.unlockCanvasAndPost(canvas)
                }
            } catch (e: IllegalArgumentException) {
                Logger.w(TAG, "Surface no longer valid, stopping test pattern", e)
                running.set(false)
            } catch (e: Surface.OutOfResourcesException) {
                Logger.w(TAG, "Could not lock the surface", e)
            }
            frame++
            nextFrameAt += frameIntervalNanos
            val sleepNanos = nextFrameAt - System.nanoTime()
            if (sleepNanos > 0) {
                Thread.sleep(sleepNanos / 1_000_000, (sleepNanos % 1_000_000).toInt())
            } else {
                // Rendering is too slow: don't try to catch up with a burst of frames.
                nextFrameAt = System.nanoTime()
            }
        }
    }

    private class PatternPainter(private val width: Int, private val height: Int) {
        private val barColors = intArrayOf(
            Color.rgb(192, 192, 192),
            Color.rgb(192, 192, 0),
            Color.rgb(0, 192, 192),
            Color.rgb(0, 192, 0),
            Color.rgb(192, 0, 192),
            Color.rgb(192, 0, 0),
            Color.rgb(0, 0, 192)
        )
        private val fill = Paint()
        private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.MONOSPACE
            textSize = height / 14f
        }
        private val clock = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

        fun draw(canvas: Canvas, frame: Long) {
            val barWidth = width / barColors.size.toFloat()
            val barsBottom = height * 0.7f
            barColors.forEachIndexed { i, color ->
                fill.color = color
                canvas.drawRect(i * barWidth, 0f, (i + 1) * barWidth, barsBottom, fill)
            }
            fill.color = Color.rgb(11, 11, 12)
            canvas.drawRect(0f, barsBottom, width.toFloat(), height.toFloat(), fill)

            // A white bar sweeping left to right once every two seconds at 30 fps.
            val sweep = (frame % SWEEP_FRAMES) / SWEEP_FRAMES.toFloat()
            fill.color = Color.WHITE
            val x = sweep * (width - width / 20f)
            canvas.drawRect(x, barsBottom, x + width / 20f, barsBottom + height * 0.05f, fill)

            // Red tally dot, as in the app icon.
            fill.color = Color.rgb(225, 6, 0)
            canvas.drawCircle(width * 0.95f, height * 0.06f, height * 0.025f, fill)

            val left = width * 0.04f
            canvas.drawText("AFTERLENS TEST PATTERN", left, height * 0.84f, text)
            val counter = String.format(Locale.US, "FRAME %08d  %s", frame, clock.format(Date()))
            canvas.drawText(counter, left, height * 0.95f, text)
        }

        private companion object {
            const val SWEEP_FRAMES = 60L
        }
    }

    private companion object {
        const val TAG = "SyntheticSource"
        const val STOP_TIMEOUT_MS = 1_000L
    }
}
