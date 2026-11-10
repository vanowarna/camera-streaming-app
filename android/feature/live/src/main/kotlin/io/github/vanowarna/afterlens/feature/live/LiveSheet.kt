package io.github.vanowarna.afterlens.feature.live

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.SecureFlagPolicy
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensShapes
import kotlinx.coroutines.launch

/**
 * The host of every Live sheet (P9): Material's modal bottom sheet on Layer1 with the 22 dp top
 * corners and no Material handle (the design system's `SheetScaffold`
 * inside draws the grabber). It opens fully expanded; the content decides its height (half
 * height for Viewers, so the picture stays visible).
 *
 * [content] gets `close`, which slides the sheet away and then runs the action it is given:
 * use it for Close and Done buttons so the sheet animates out instead of vanishing.
 *
 * @param secure blocks screenshots and the recent-apps preview while open (FLAG_SECURE), for
 *   sheets that show the password.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiveSheet(
    onDismiss: () -> Unit,
    secure: Boolean = false,
    content: @Composable ColumnScope.(close: (then: () -> Unit) -> Unit) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: (() -> Unit) -> Unit = { then ->
        scope.launch { sheetState.hide() }.invokeOnCompletion { then() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = AfterlensShapes.SheetTop,
        containerColor = AfterlensColors.Layer1,
        contentColor = AfterlensColors.TextPrimary,
        tonalElevation = 0.dp,
        scrimColor = AfterlensColors.VideoBlack.copy(alpha = SCRIM_ALPHA),
        dragHandle = null,
        properties = ModalBottomSheetProperties(
            securePolicy = if (secure) SecureFlagPolicy.SecureOn else SecureFlagPolicy.Inherit
        )
    ) {
        content(close)
    }
}

private const val SCRIM_ALPHA = 0.4f
