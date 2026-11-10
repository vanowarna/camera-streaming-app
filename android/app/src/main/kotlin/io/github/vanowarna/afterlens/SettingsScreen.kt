package io.github.vanowarna.afterlens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensIconButton
import io.github.vanowarna.afterlens.core.designsystem.AfterlensIcons
import io.github.vanowarna.afterlens.core.designsystem.AfterlensShapes
import io.github.vanowarna.afterlens.core.designsystem.AfterlensTheme
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.designsystem.ListGroup
import io.github.vanowarna.afterlens.core.designsystem.ListRow
import io.github.vanowarna.afterlens.core.designsystem.PrimaryButton
import io.github.vanowarna.afterlens.core.designsystem.QuietTextButton
import io.github.vanowarna.afterlens.core.designsystem.SwitchRow
import io.github.vanowarna.afterlens.core.model.CameraName
import io.github.vanowarna.afterlens.core.model.NetworkEdit
import io.github.vanowarna.afterlens.core.model.NetworkField
import io.github.vanowarna.afterlens.core.model.NetworkSettings
import io.github.vanowarna.afterlens.core.model.NetworkSettingsProblem
import io.github.vanowarna.afterlens.core.model.ServerConfig
import io.github.vanowarna.afterlens.core.model.edit
import io.github.vanowarna.afterlens.core.model.text

object SettingsTags {
    const val SCREEN = "settings_screen"
    const val NAME = "settings_name"
    const val GO_LIVE = "settings_go_live"
    const val DIM = "settings_dim"
    const val RTSP_PORT = "settings_rtsp_port"
    const val HTTP_PORT = "settings_http_port"
    const val MAX_VIEWERS = "settings_max_viewers"
    const val BATTERY = "settings_battery"
    const val DIAGNOSTICS = "settings_diagnostics"
    const val ABOUT = "settings_about"
    const val EDIT_FIELD = "settings_edit_field"
    const val EDIT_SAVE = "settings_edit_save"
    const val EDIT_ERROR = "settings_edit_error"
}

/** What the Settings screen shows (P9 board 12). */
data class SettingsUiState(
    /** The name in use ("Kitchen"), never blank. */
    val cameraName: String,
    /** What the user typed; "" = the phone's name. */
    val savedCameraName: String,
    /** The phone's name: the placeholder of the Name editor. */
    val defaultCameraName: String,
    val goLiveOnOpen: Boolean,
    val dimWhenLive: Boolean,
    val network: NetworkSettings,
    /** Battery optimization is still on for Afterlens: the battery row turns amber. */
    val batteryRestricted: Boolean,
    /** Background-help steps not done yet (battery, notifications, Xiaomi autostart). */
    val backgroundStepsLeft: Int,
    val xiaomiFamily: Boolean,
    val versionName: String
)

/** Settings actions; [updateNetwork] returns the problems, empty when saved. */
interface SettingsActions {
    fun back()
    fun setCameraName(name: String)
    fun setGoLiveOnOpen(on: Boolean)
    fun setDimWhenLive(on: Boolean)
    fun updateNetwork(next: NetworkSettings): List<NetworkSettingsProblem>
    fun openBackgroundHelp()
    fun openDiagnostics()
    fun openAbout()
}

/** Which editor dialog is open (saved across rotation by name). */
private enum class Editor { NAME, RTSP_PORT, HTTP_PORT, MAX_VIEWERS }

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    actions: SettingsActions,
    modifier: Modifier = Modifier
) {
    var editor by rememberSaveable { mutableStateOf<Editor?>(null) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AfterlensColors.Base)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AfterlensDimens.ScreenMargin)
            .padding(bottom = AfterlensDimens.Space24)
            .testTag(SettingsTags.SCREEN),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        ScreenHeader(
            title = stringResource(R.string.settings_title),
            backLabel = stringResource(R.string.settings_back),
            onBack = actions::back
        )

        ListGroup(label = stringResource(R.string.settings_group_camera)) {
            item {
                ListRow(
                    title = stringResource(R.string.settings_name),
                    value = state.cameraName,
                    showChevron = true,
                    onClick = { editor = Editor.NAME },
                    modifier = Modifier.testTag(SettingsTags.NAME)
                )
            }
            item {
                SwitchRow(
                    title = stringResource(R.string.settings_go_live_on_open),
                    checked = state.goLiveOnOpen,
                    onCheckedChange = actions::setGoLiveOnOpen,
                    modifier = Modifier.testTag(SettingsTags.GO_LIVE)
                )
            }
            item {
                SwitchRow(
                    title = stringResource(R.string.settings_dim_when_live),
                    checked = state.dimWhenLive,
                    onCheckedChange = actions::setDimWhenLive,
                    modifier = Modifier.testTag(SettingsTags.DIM)
                )
            }
        }

        ListGroup(label = stringResource(R.string.settings_group_network)) {
            item {
                ListRow(
                    title = stringResource(R.string.settings_rtsp_port),
                    value = state.network.text(NetworkField.RTSP_PORT),
                    valueMono = true,
                    showChevron = true,
                    onClick = { editor = Editor.RTSP_PORT },
                    modifier = Modifier.testTag(SettingsTags.RTSP_PORT)
                )
            }
            item {
                ListRow(
                    title = stringResource(R.string.settings_http_port),
                    value = state.network.text(NetworkField.HTTP_PORT),
                    valueMono = true,
                    showChevron = true,
                    onClick = { editor = Editor.HTTP_PORT },
                    modifier = Modifier.testTag(SettingsTags.HTTP_PORT)
                )
            }
            item {
                ListRow(
                    title = stringResource(R.string.settings_max_viewers),
                    value = state.network.text(NetworkField.MAX_VIEWERS),
                    valueMono = true,
                    showChevron = true,
                    onClick = { editor = Editor.MAX_VIEWERS },
                    modifier = Modifier.testTag(SettingsTags.MAX_VIEWERS)
                )
            }
        }

        ListGroup(label = stringResource(R.string.settings_group_keep_running)) {
            item {
                ListRow(
                    title = stringResource(R.string.settings_battery),
                    subtitle = batterySubtitle(state),
                    subtitleColor = if (state.batteryRestricted) {
                        AfterlensColors.Amber
                    } else {
                        AfterlensColors.TextSecondary
                    },
                    showChevron = true,
                    onClick = actions::openBackgroundHelp,
                    modifier = Modifier.testTag(SettingsTags.BATTERY)
                )
            }
        }

        ListGroup(label = stringResource(R.string.settings_group_help)) {
            item {
                ListRow(
                    title = stringResource(R.string.settings_diagnostics),
                    showChevron = true,
                    onClick = actions::openDiagnostics,
                    modifier = Modifier.testTag(SettingsTags.DIAGNOSTICS)
                )
            }
            item {
                ListRow(
                    title = stringResource(R.string.settings_about),
                    value = state.versionName,
                    valueMono = true,
                    showChevron = true,
                    onClick = actions::openAbout,
                    modifier = Modifier.testTag(SettingsTags.ABOUT)
                )
            }
        }

        Text(
            stringResource(R.string.settings_footer),
            style = AfterlensType.Caption,
            color = AfterlensColors.TextTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = AfterlensDimens.Space8)
        )
    }

    val close = { editor = null }
    when (editor) {
        null -> Unit

        Editor.NAME -> NameEditor(state, actions, onClose = close)

        Editor.RTSP_PORT -> NetworkEditor(NetworkField.RTSP_PORT, state.network, actions, close)

        Editor.HTTP_PORT -> NetworkEditor(NetworkField.HTTP_PORT, state.network, actions, close)

        Editor.MAX_VIEWERS ->
            NetworkEditor(NetworkField.MAX_VIEWERS, state.network, actions, close)
    }
}

@Composable
private fun batterySubtitle(state: SettingsUiState): String = when {
    !state.batteryRestricted -> stringResource(R.string.settings_battery_ok)

    state.xiaomiFamily -> pluralStringResource(
        R.plurals.settings_battery_xiaomi,
        state.backgroundStepsLeft,
        state.backgroundStepsLeft
    )

    else -> pluralStringResource(
        R.plurals.settings_battery_restricted,
        state.backgroundStepsLeft,
        state.backgroundStepsLeft
    )
}

/** Back button and a large title, as on the Settings and About boards. */
@Composable
internal fun ScreenHeader(title: String, backLabel: String, onBack: () -> Unit) {
    Column {
        Row(Modifier.height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            AfterlensIconButton(
                icon = AfterlensIcons.Back,
                contentDescription = backLabel,
                onClick = onBack
            )
        }
        Text(
            title,
            style = AfterlensType.Display,
            color = AfterlensColors.TextPrimary,
            modifier = Modifier.semantics { heading() }
        )
    }
}

@Composable
private fun NameEditor(state: SettingsUiState, actions: SettingsActions, onClose: () -> Unit) {
    EditDialog(
        title = stringResource(R.string.settings_name),
        initial = state.savedCameraName,
        placeholder = state.defaultCameraName,
        hint = stringResource(R.string.settings_name_hint),
        numeric = false,
        maxLength = CameraName.MAX_LENGTH,
        onDismiss = onClose,
        onSave = { text ->
            // Blank goes back to the phone's name (AppSettings.setCameraName).
            actions.setCameraName(text)
            onClose()
            null
        }
    )
}

@Composable
private fun NetworkEditor(
    field: NetworkField,
    current: NetworkSettings,
    actions: SettingsActions,
    onClose: () -> Unit
) {
    val portRange = stringResource(
        R.string.settings_problem_port_range,
        NetworkSettings.MIN_PORT,
        NetworkSettings.MAX_PORT
    )
    val portsEqual = stringResource(R.string.settings_problem_ports_equal)
    val viewersRange =
        stringResource(R.string.settings_problem_viewers_range, NetworkSettings.MAX_VIEWERS)
    val hint = when (field) {
        NetworkField.RTSP_PORT -> stringResource(
            R.string.settings_port_hint,
            NetworkSettings.MIN_PORT,
            NetworkSettings.MAX_PORT,
            ServerConfig.DEFAULT_RTSP_PORT
        )

        NetworkField.HTTP_PORT -> stringResource(
            R.string.settings_port_hint,
            NetworkSettings.MIN_PORT,
            NetworkSettings.MAX_PORT,
            ServerConfig.DEFAULT_HTTP_PORT
        )

        NetworkField.MAX_VIEWERS ->
            stringResource(R.string.settings_viewers_hint, NetworkSettings.MAX_VIEWERS)
    }
    val title = stringResource(
        when (field) {
            NetworkField.RTSP_PORT -> R.string.settings_rtsp_port
            NetworkField.HTTP_PORT -> R.string.settings_http_port
            NetworkField.MAX_VIEWERS -> R.string.settings_max_viewers
        }
    )
    EditDialog(
        title = title,
        initial = current.text(field),
        placeholder = null,
        hint = hint,
        numeric = true,
        maxLength = if (field == NetworkField.MAX_VIEWERS) 2 else MAX_PORT_DIGITS,
        onDismiss = onClose,
        onSave = { text ->
            val problems = when (val edit = current.edit(field, text)) {
                is NetworkEdit.Valid -> actions.updateNetwork(edit.settings)
                is NetworkEdit.Invalid -> edit.problems
            }
            if (problems.isEmpty()) onClose()
            problems.takeIf { it.isNotEmpty() }?.joinToString("\n") { problem ->
                when (problem) {
                    NetworkSettingsProblem.RTSP_PORT_OUT_OF_RANGE,
                    NetworkSettingsProblem.HTTP_PORT_OUT_OF_RANGE -> portRange

                    NetworkSettingsProblem.PORTS_EQUAL -> portsEqual

                    NetworkSettingsProblem.VIEWERS_OUT_OF_RANGE -> viewersRange
                }
            }
        }
    )
}

private const val MAX_PORT_DIGITS = 5

/**
 * A small dialog with one text field, Save and Cancel. [onSave] returns an error message to show
 * under the field, or null when the value was saved (it closes the dialog itself).
 */
@Composable
private fun EditDialog(
    title: String,
    initial: String,
    placeholder: String?,
    hint: String,
    numeric: Boolean,
    maxLength: Int,
    onDismiss: () -> Unit,
    onSave: (String) -> String?
) {
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial, TextRange(initial.length)))
    }
    var errorText by rememberSaveable { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val save = { errorText = onSave(value.text) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AfterlensColors.Layer1, AfterlensShapes.Group)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(AfterlensDimens.Space12)
        ) {
            Text(
                title,
                style = AfterlensType.Title,
                color = AfterlensColors.TextPrimary,
                modifier = Modifier.semantics { heading() }
            )
            BasicTextField(
                value = value,
                onValueChange = {
                    if (it.text.length <= maxLength) {
                        value = it
                        errorText = null
                    }
                },
                singleLine = true,
                textStyle = if (numeric) {
                    AfterlensType.Data.copy(color = AfterlensColors.TextPrimary)
                } else {
                    AfterlensType.Body.copy(color = AfterlensColors.TextPrimary)
                },
                cursorBrush = SolidColor(AfterlensColors.TextPrimary),
                keyboardOptions = KeyboardOptions(
                    capitalization = if (numeric) {
                        KeyboardCapitalization.None
                    } else {
                        KeyboardCapitalization.Words
                    },
                    keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .semantics {
                        contentDescription = title
                        errorText?.let { this.error(it) }
                    }
                    .testTag(SettingsTags.EDIT_FIELD),
                decorationBox = { field ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AfterlensColors.Layer2, AfterlensShapes.Button)
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (value.text.isEmpty() && placeholder != null) {
                            Text(
                                placeholder,
                                style = AfterlensType.Body,
                                color = AfterlensColors.TextTertiary
                            )
                        }
                        field()
                    }
                }
            )
            val shownError = errorText
            if (shownError != null) {
                Text(
                    shownError,
                    style = AfterlensType.Callout,
                    color = AfterlensColors.Amber,
                    modifier = Modifier
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .testTag(SettingsTags.EDIT_ERROR)
                )
            }
            Text(hint, style = AfterlensType.Callout, color = AfterlensColors.TextSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(
                    AfterlensDimens.Space8,
                    Alignment.End
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuietTextButton(
                    text = stringResource(R.string.settings_cancel),
                    onClick = onDismiss
                )
                PrimaryButton(
                    text = stringResource(R.string.settings_save),
                    onClick = save,
                    modifier = Modifier.testTag(SettingsTags.EDIT_SAVE)
                )
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun SettingsPreview() {
    AfterlensTheme {
        SettingsScreen(
            state = SettingsUiState(
                cameraName = "Kitchen",
                savedCameraName = "Kitchen",
                defaultCameraName = "Pixel 8",
                goLiveOnOpen = false,
                dimWhenLive = true,
                network = NetworkSettings(),
                batteryRestricted = true,
                backgroundStepsLeft = 2,
                xiaomiFamily = true,
                versionName = "1.0.0"
            ),
            actions = object : SettingsActions {
                override fun back() = Unit
                override fun setCameraName(name: String) = Unit
                override fun setGoLiveOnOpen(on: Boolean) = Unit
                override fun setDimWhenLive(on: Boolean) = Unit
                override fun updateNetwork(next: NetworkSettings) =
                    emptyList<NetworkSettingsProblem>()

                override fun openBackgroundHelp() = Unit
                override fun openDiagnostics() = Unit
                override fun openAbout() = Unit
            }
        )
    }
}
