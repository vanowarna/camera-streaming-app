package io.github.vanowarna.afterlens.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Button heights. [Regular] (48 dp) is the default; [Large] (52 dp) is the single
 * bottom-of-screen call to action ("Get started", "Continue"); [Small] (40 dp) sits in rows and
 * fields; [Compact] (36 dp) is for actions inside notices and list rows. Small and Compact
 * still get a 48 dp touch area.
 */
enum class ButtonSize(
    internal val height: Dp,
    internal val fontSize: Int,
    internal val radius: Dp
) {
    Large(52.dp, 16, AfterlensDimens.RadiusButton),
    Regular(48.dp, 15, AfterlensDimens.RadiusButton),
    Small(40.dp, 14, AfterlensDimens.RadiusSmallButton),
    Compact(36.dp, 13, AfterlensDimens.RadiusSmallButton)
}

/** White fill, black text: the main action of a screen or sheet. One per view. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: ButtonSize = ButtonSize.Regular,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    ButtonBase(
        text = text,
        onClick = onClick,
        modifier = modifier,
        size = size,
        enabled = enabled,
        leadingIcon = leadingIcon,
        container = if (enabled) AfterlensColors.TextPrimary else AfterlensColors.Layer1,
        content = if (enabled) AfterlensColors.OnPrimary else AfterlensColors.TextDisabled,
        border = null,
        weight = FontWeight.SemiBold
    )
}

/** Layer-2 fill, white text: other actions ("Copy log", "Torch"). */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: ButtonSize = ButtonSize.Regular,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    ButtonBase(
        text = text,
        onClick = onClick,
        modifier = modifier,
        size = size,
        enabled = enabled,
        leadingIcon = leadingIcon,
        container = if (enabled) AfterlensColors.Layer2 else AfterlensColors.Layer1,
        content = if (enabled) AfterlensColors.TextPrimary else AfterlensColors.TextDisabled,
        border = null,
        weight = FontWeight.Medium
    )
}

/** Transparent with a strong hairline: a lighter alternative ("All auto", "Disconnect"). */
@Composable
fun OutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: ButtonSize = ButtonSize.Regular,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    ButtonBase(
        text = text,
        onClick = onClick,
        modifier = modifier,
        size = size,
        enabled = enabled,
        leadingIcon = leadingIcon,
        container = Color.Transparent,
        content = if (enabled) AfterlensColors.TextPrimary else AfterlensColors.TextDisabled,
        border = if (enabled) AfterlensColors.LineStrong else AfterlensColors.Hairline,
        weight = FontWeight.Medium
    )
}

/** Text only, readable red: actions that throw something away ("New password"). */
@Composable
fun DestructiveTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: ButtonSize = ButtonSize.Regular,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    ButtonBase(
        text = text,
        onClick = onClick,
        modifier = modifier,
        size = size,
        enabled = enabled,
        leadingIcon = leadingIcon,
        container = Color.Transparent,
        content = if (enabled) AfterlensColors.SignalRedText else AfterlensColors.TextDisabled,
        border = null,
        weight = FontWeight.Medium
    )
}

/** Text only, secondary grey: dismissive actions ("Skip for now"). */
@Composable
fun QuietTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: ButtonSize = ButtonSize.Regular,
    enabled: Boolean = true
) {
    ButtonBase(
        text = text,
        onClick = onClick,
        modifier = modifier,
        size = size,
        enabled = enabled,
        leadingIcon = null,
        container = Color.Transparent,
        content = if (enabled) AfterlensColors.TextSecondary else AfterlensColors.TextDisabled,
        border = null,
        weight = FontWeight.Normal
    )
}

@Composable
private fun ButtonBase(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    size: ButtonSize,
    enabled: Boolean,
    leadingIcon: ImageVector?,
    container: Color,
    content: Color,
    border: Color?,
    weight: FontWeight
) {
    val shape: Shape = RoundedCornerShape(size.radius)
    val framed = if (border != null) {
        Modifier.border(AfterlensDimens.Hairline, border, shape)
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(size.height)
            .defaultMinSize(minWidth = size.height)
            .clip(shape)
            .background(container)
            .then(framed)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (size == ButtonSize.Compact) 12.dp else 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(
                leadingIcon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(
                    if (size == ButtonSize.Large || size == ButtonSize.Regular) 18.dp else 16.dp
                )
            )
        }
        Text(
            text = text,
            style = TextStyle(
                fontFamily = GeistFamily,
                fontWeight = weight,
                fontSize = size.fontSize.sp,
                lineHeight = (size.fontSize + 4).sp
            ),
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Preview(widthDp = 360)
@Composable
private fun ButtonsPreview() {
    AfterlensTheme {
        Column(
            modifier = Modifier.background(AfterlensColors.Base).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PrimaryButton("Get started", {}, Modifier.fillMaxWidth(), size = ButtonSize.Large)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton("Primary", {}, Modifier.weight(1f))
                SecondaryButton("Secondary", {}, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlineButton("Outline", {}, Modifier.weight(1f))
                DestructiveTextButton("Destructive", {}, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(
                    "Copy",
                    {},
                    Modifier.weight(1f),
                    size = ButtonSize.Small,
                    leadingIcon = AfterlensIcons.Copy
                )
                SecondaryButton(
                    "Disabled",
                    {},
                    Modifier.weight(1f),
                    size = ButtonSize.Small,
                    enabled = false
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton("Fix battery setting", {}, size = ButtonSize.Compact)
                QuietTextButton("Skip for now", {}, size = ButtonSize.Compact)
            }
        }
    }
}
