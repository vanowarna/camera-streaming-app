package io.github.vanowarna.afterlens

import androidx.compose.runtime.Composable
import io.github.vanowarna.afterlens.feature.live.LiveScreen

/** Root composable. Navigation between screens is added as screens appear (Phase 2+). */
@Composable
fun AfterlensApp() {
    LiveScreen()
}
