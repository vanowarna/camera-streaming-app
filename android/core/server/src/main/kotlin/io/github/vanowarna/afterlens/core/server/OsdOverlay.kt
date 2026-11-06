package io.github.vanowarna.afterlens.core.server

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.pedro.encoder.input.gl.render.filters.`object`.ImageFilterRender
import com.pedro.library.view.GlStreamInterface
import io.github.vanowarna.afterlens.core.common.Logger
import io.github.vanowarna.afterlens.core.model.OsdBox
import io.github.vanowarna.afterlens.core.model.OsdLayout
import io.github.vanowarna.afterlens.core.model.OsdSettings
import io.github.vanowarna.afterlens.core.model.OsdText
import java.time.ZoneId
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

/**
 * The date-time / camera-name text burned into the stream (F-13), drawn on the GPU by a
 * RootEncoder image filter. The filter works in stream pixels ([frameWidth] x [frameHeight], the
 * encoder's size after rotation), so the text is upright and unstretched in portrait and
 * landscape. It also shows in the local preview, which draws the same filtered frame.
 *
 * Once a second a small thread rebuilds the text and, only when it changed, draws a new bitmap
 * (white text with a dark shadow on a translucent dark box) for the filter to upload. One
 * overlay belongs to one stream; [release] it when the stream stops.
 */
internal class OsdOverlay(
    private val gl: GlStreamInterface,
    private val frameWidth: Int,
    private val frameHeight: Int,
    /** Replaces a blank camera name: the phone's name. */
    private val defaultName: String
) {
    private val lock = Any()
    private var ticker: Ticker? = null

    /** Shows, updates or hides the text. Never blocks: drawing happens on the ticker thread. */
    fun apply(settings: OsdSettings) {
        synchronized(lock) {
            if (!settings.enabled) {
                hide()
                return
            }
            val current = ticker ?: Ticker().also {
                gl.addFilter(it.filter)
                ticker = it
            }
            current.update(settings)
        }
    }

    fun release() {
        synchronized(lock) { hide() }
    }

    private fun hide() {
        val current = ticker ?: return
        ticker = null
        current.stop()
        runCatching { gl.removeFilter(current.filter) }
    }

    /** The filter plus the thread that refreshes it every second. */
    private inner class Ticker {
        val filter = ImageFilterRender().apply { alpha = 0f }
        private val executor: ScheduledExecutorService =
            Executors.newSingleThreadScheduledExecutor { task ->
                Thread(task, "osd-ticker").apply { isDaemon = true }
            }

        @Volatile
        private var settings = OsdSettings()

        // Ticker thread only.
        private var shownText: String? = null
        private var shownBox: OsdBox? = null
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BOX_COLOR }

        init {
            scheduleNextTick()
        }

        fun update(next: OsdSettings) {
            settings = next
            // Redraw at once: the name or corner may have changed while the time did not.
            schedule(0L) { draw(force = true) }
        }

        fun stop() {
            executor.shutdownNow()
        }

        private fun tick() {
            try {
                draw(force = false)
            } finally {
                scheduleNextTick()
            }
        }

        /** Just after the next full second, so the clock never skips or repeats a second. */
        private fun scheduleNextTick() {
            val untilNextSecond = MILLIS_PER_SECOND - System.currentTimeMillis() % MILLIS_PER_SECOND
            schedule(untilNextSecond + TICK_SLACK_MS) { tick() }
        }

        private fun schedule(delayMs: Long, task: () -> Unit) {
            try {
                executor.schedule(
                    Runnable {
                        runCatching(task).onFailure { Logger.w(TAG, "OSD update failed", it) }
                    },
                    delayMs,
                    TimeUnit.MILLISECONDS
                )
            } catch (_: RejectedExecutionException) {
                // Stopped: nothing left to draw.
            }
        }

        private fun draw(force: Boolean) {
            val current = settings
            val text = OsdText.format(
                current,
                System.currentTimeMillis(),
                ZoneId.systemDefault(),
                defaultName
            )
            if (!force && text == shownText) return
            shownText = text
            if (text.isEmpty()) {
                filter.alpha = 0f
                return
            }
            val bitmap = render(text)
            val box = OsdLayout.place(
                current.position,
                frameWidth,
                frameHeight,
                bitmap.width,
                bitmap.height
            )
            filter.setImage(bitmap)
            if (box != shownBox) {
                // Sprite units are percent of the frame per axis, so this keeps the pixel shape.
                filter.setScale(box.widthPercent, box.heightPercent)
                filter.setPosition(box.xPercent, box.yPercent)
                shownBox = box
            }
            filter.alpha = 1f
        }

        /** The text in a translucent dark box, at stream pixel size (no scaling on the GPU). */
        private fun render(text: String): Bitmap {
            val size = OsdLayout.textSizePx(frameWidth, frameHeight).toFloat()
            textPaint.textSize = size
            val padding = size * PADDING_FRACTION
            // Too long for the frame (a long name in portrait): shrink to fit.
            val room = frameWidth - 2 * OsdLayout.marginPx(frameWidth, frameHeight) - 2 * padding
            val measured = textPaint.measureText(text)
            if (measured > room && room > 0) textPaint.textSize = size * room / measured
            textPaint.setShadowLayer(
                textPaint.textSize * SHADOW_FRACTION,
                0f,
                textPaint.textSize * SHADOW_FRACTION,
                Color.BLACK
            )
            val metrics = textPaint.fontMetrics
            val width = ceil(textPaint.measureText(text) + 2 * padding).toInt().coerceAtLeast(1)
            val height = ceil(metrics.descent - metrics.ascent + 2 * padding).toInt()
                .coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawRoundRect(
                0f,
                0f,
                width.toFloat(),
                height.toFloat(),
                padding,
                padding,
                boxPaint
            )
            canvas.drawText(text, padding, padding - metrics.ascent, textPaint)
            return bitmap
        }
    }

    private companion object {
        const val TAG = "Osd"
        const val MILLIS_PER_SECOND = 1_000L
        const val TICK_SLACK_MS = 5L
        const val PADDING_FRACTION = 0.3f
        const val SHADOW_FRACTION = 0.08f

        /** Black at about 55 % opacity: readable on bright and dark scenes. */
        val BOX_COLOR = Color.argb(140, 0, 0, 0)
    }
}
