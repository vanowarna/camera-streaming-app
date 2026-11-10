package io.github.vanowarna.afterlens.core.designsystem

import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * True when the user turned animations off (Settings > Accessibility > Remove animations,
 * which sets the animator duration scale to 0). Components then skip movement: the record
 * button arc stops spinning, switches and dials snap, sheets should cross-fade.
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** The press animation spec (120 ms, standard easing), or a snap when motion is reduced. */
fun <T> pressSpec(reduceMotion: Boolean): AnimationSpec<T> = if (reduceMotion) {
    snap()
} else {
    tween(AfterlensMotion.PRESS_MILLIS, easing = AfterlensMotion.Standard)
}

/** The sheet animation spec (220 ms, standard easing), or a snap when motion is reduced. */
fun <T> sheetSpec(reduceMotion: Boolean): AnimationSpec<T> = if (reduceMotion) {
    snap()
} else {
    tween(AfterlensMotion.SHEET_MILLIS, easing = AfterlensMotion.Standard)
}
