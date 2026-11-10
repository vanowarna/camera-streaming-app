package io.github.vanowarna.afterlens

import android.view.Window
import android.view.WindowManager

/**
 * Lowers this window's brightness while the Live screen is dimmed (P9 "Dim after 30 s while
 * live"). Only our window changes; the system brightness setting is untouched, and leaving the
 * app restores the user's brightness by itself. Not a fake screen-off (AGENTS.md H7): the dimmed
 * screen still shows LIVE, the timer and the viewer count.
 */
object ScreenBrightness {
    /** Low but not zero: some phones turn the panel fully off at 0. */
    const val DIMMED = 0.02f

    fun apply(window: Window, dimmed: Boolean) {
        val target = if (dimmed) DIMMED else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        val params = window.attributes
        if (params.screenBrightness == target) return
        params.screenBrightness = target
        window.attributes = params
    }
}
