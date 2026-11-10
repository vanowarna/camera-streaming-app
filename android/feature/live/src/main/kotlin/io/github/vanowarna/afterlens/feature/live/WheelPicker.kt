package io.github.vanowarna.afterlens.feature.live

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensShapes
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import kotlin.math.abs
import kotlinx.coroutines.launch

private val ItemHeight = 28.dp
private const val VISIBLE_ITEMS = 5

/**
 * The wheel box of the Video sheet (P9 Video board): columns side by side on Base, radius 12,
 * with hairlines between them. Put one [WheelPicker] per column, each with `Modifier.weight`;
 * give every wheel after the first [wheelDividerStart].
 */
@Composable
fun WheelGroup(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(AfterlensShapes.Group)
            .background(AfterlensColors.Base),
        content = content
    )
}

/** Draws the 1 dp line at the start of a wheel that follows another in a [WheelGroup]. */
fun Modifier.wheelDividerStart(): Modifier = drawWithContent {
    drawContent()
    drawRect(
        AfterlensColors.Hairline,
        Offset.Zero,
        Size(AfterlensDimens.Hairline.toPx(), size.height)
    )
}

/**
 * A scroll wheel like the system time pickers (owner feedback, P6; restyled in P9): an
 * upper-case title, then mono values; flick or tap an item, the one in the Layer2 band is
 * selected. [items] must not be empty. TalkBack reads "title, value".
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
        Text(
            title.uppercase(),
            style = AfterlensType.Label,
            color = AfterlensColors.TextSecondary,
            maxLines = 1,
            modifier = Modifier.padding(top = AfterlensDimens.Space12, bottom = 4.dp)
        )
        // A new list (for example fewer frame rates at 4K) starts a fresh wheel.
        key(items) {
            Wheel(title, items, selected, label, onSelected, testTag)
        }
    }
}

@Composable
private fun <T> Wheel(
    title: String,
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
    val spoken = "$title, ${label(selected)}"
    Box(
        modifier = Modifier
            .height(ItemHeight * VISIBLE_ITEMS)
            .fillMaxWidth()
            .semantics { contentDescription = spoken }
            .testTag(testTag)
            // The selection band, with strong hairlines above and below it.
            .drawBehind {
                val band = ItemHeight.toPx()
                val top = (size.height - band) / 2f
                val line = AfterlensDimens.Hairline.toPx()
                drawRect(AfterlensColors.Layer2, Offset(0f, top), Size(size.width, band))
                drawRect(AfterlensColors.LineStrong, Offset(0f, top), Size(size.width, line))
                drawRect(
                    AfterlensColors.LineStrong,
                    Offset(0f, top + band - line),
                    Size(size.width, line)
                )
            },
        contentAlignment = Alignment.Center
    ) {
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
                        style = when (distance) {
                            0 -> AfterlensType.Data.copy(
                                fontSize = 17.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.Medium
                            )

                            1 -> AfterlensType.Data

                            else -> AfterlensType.Data.copy(fontSize = 12.sp)
                        },
                        color = if (distance == 0) {
                            AfterlensColors.TextPrimary
                        } else {
                            AfterlensColors.TextTertiary
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.alpha(if (distance > 1) FAR_ALPHA else 1f)
                    )
                }
            }
        }
    }
}

private const val FAR_ALPHA = 0.6f
