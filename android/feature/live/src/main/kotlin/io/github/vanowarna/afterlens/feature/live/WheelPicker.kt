package io.github.vanowarna.afterlens.feature.live

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import kotlin.math.abs
import kotlinx.coroutines.launch

private val ItemHeight = 40.dp
private const val VISIBLE_ITEMS = 5

/**
 * A scroll wheel like the iOS/Android time pickers (owner feedback, P6): flick or tap an item;
 * the one in the middle band is selected. [items] must not be empty.
 */
@Composable
fun <T> WheelPicker(
    title: String,
    items: List<T>,
    selected: T,
    label: (T) -> String,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = AfterlensType.Caption, color = AfterlensColors.TextTertiary)
        // A new list (for example fewer frame rates at 4K) starts a fresh wheel.
        key(items) {
            Wheel(items, selected, label, onSelected, testTag)
        }
    }
}

@Composable
private fun <T> Wheel(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    onSelected: (T) -> Unit,
    testTag: String
) {
    val initial = items.indexOf(selected).coerceAtLeast(0)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = initial)
    val fling = rememberSnapFlingBehavior(state, SnapPosition.Center)
    val scope = rememberCoroutineScope()
    val centerIndex by remember {
        derivedStateOf {
            val info = state.layoutInfo
            val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - middle) }?.index
                ?: initial
        }
    }
    LaunchedEffect(centerIndex, state.isScrollInProgress) {
        if (!state.isScrollInProgress && items.getOrNull(centerIndex) != selected) {
            items.getOrNull(centerIndex)?.let(onSelected)
        }
    }
    Box(
        modifier = Modifier
            .height(ItemHeight * VISIBLE_ITEMS)
            .fillMaxWidth()
            .semantics { contentDescription = label(selected) }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        // The selection band.
        Box(
            Modifier
                .fillMaxWidth()
                .height(ItemHeight)
                .background(
                    AfterlensColors.BgSurfaceRaised,
                    RoundedCornerShape(AfterlensDimens.RadiusSmall)
                )
        )
        LazyColumn(
            state = state,
            flingBehavior = fling,
            contentPadding = PaddingValues(vertical = ItemHeight * (VISIBLE_ITEMS / 2)),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(items) { index, item ->
                val distance = abs(index - centerIndex)
                Box(
                    modifier = Modifier
                        .height(ItemHeight)
                        .fillMaxWidth()
                        .clickable { scope.launch { state.animateScrollToItem(index) } },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label(item),
                        style = if (distance == 0) AfterlensType.Label else AfterlensType.Body,
                        color = if (distance == 0) {
                            AfterlensColors.TextPrimary
                        } else {
                            AfterlensColors.TextSecondary
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.alpha(if (distance > 1) 0.45f else 1f)
                    )
                }
            }
        }
    }
}
