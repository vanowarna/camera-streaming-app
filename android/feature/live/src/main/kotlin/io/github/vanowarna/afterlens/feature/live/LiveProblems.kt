package io.github.vanowarna.afterlens.feature.live

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.Notice
import io.github.vanowarna.afterlens.core.designsystem.NoticeActionStyle
import io.github.vanowarna.afterlens.core.designsystem.NoticeKind
import io.github.vanowarna.afterlens.core.stream.StreamErrorCode
import io.github.vanowarna.afterlens.core.stream.StreamState
import io.github.vanowarna.afterlens.core.stream.ThermalAction
import io.github.vanowarna.afterlens.core.stream.ThermalLadder

/**
 * Everything that can go wrong on the Live screen, each shown as one [Notice] card with its one
 * fix (P9 "Problems and fixes" board). Only states the app can actually detect are listed.
 */
internal enum class LiveProblem {
    /** No usable camera on this phone (nothing to fix). */
    NO_CAMERA,

    /** Camera permission not granted yet: "Allow camera". */
    CAMERA_PERMISSION,

    /** Camera permission denied for good: "Open app settings". */
    CAMERA_BLOCKED,

    /** The system killed the last stream (P4-T05): "Fix battery setting". */
    STOPPED_BY_ANDROID,

    /** START failed because another app holds the camera: "Try again". */
    CAMERA_BUSY,

    /** No Wi-Fi, hotspot or Ethernet address: "Wi-Fi settings". */
    NO_WIFI,

    /** The RTSP or HTTP port is taken: "Open settings". */
    PORT_IN_USE,

    /** The encoder refused this size or frame rate: "Change quality". */
    QUALITY_UNSUPPORTED,

    /** Sound is on but the microphone is taken: "Try again". */
    MIC_BUSY,

    /** Any other failure: "Try again". */
    STREAM_FAILED,

    /** Hot enough that the stream was lowered to 15 fps (thermal REDUCE or worse). */
    PHONE_HOT,

    /** Getting warm (thermal WARN): no action, just advice. */
    PHONE_WARM
}

/** The problems to show for [state], most important first, without duplicates. */
internal fun liveProblems(state: LiveUiState): List<LiveProblem> {
    if (!state.hasCamera) return listOf(LiveProblem.NO_CAMERA)
    val stream = state.stream
    return buildList {
        when (state.cameraAccess) {
            CameraAccess.GRANTED -> Unit
            CameraAccess.ASK -> add(LiveProblem.CAMERA_PERMISSION)
            CameraAccess.BLOCKED -> add(LiveProblem.CAMERA_BLOCKED)
        }
        if (stream is StreamState.Error) add(stream.error.code.toProblem())
        val canStream = stream is StreamState.Idle || stream is StreamState.Error
        if (state.unexpectedStop != null && canStream) add(LiveProblem.STOPPED_BY_ANDROID)
        val liveWithoutLink = stream is StreamState.Live && stream.endpoints.isEmpty()
        if ((canStream && !state.onLocalNetwork) || liveWithoutLink) add(LiveProblem.NO_WIFI)
        if (stream is StreamState.Live) {
            when (state.thermal?.let(ThermalLadder::actionFor)) {
                ThermalAction.REDUCE, ThermalAction.STOP -> add(LiveProblem.PHONE_HOT)
                ThermalAction.WARN -> add(LiveProblem.PHONE_WARM)
                ThermalAction.NOTHING, null -> Unit
            }
        }
    }.distinct()
}

private fun StreamErrorCode.toProblem(): LiveProblem = when (this) {
    StreamErrorCode.CAM_UNAVAILABLE -> LiveProblem.CAMERA_BUSY

    StreamErrorCode.NET_NO_INTERFACE -> LiveProblem.NO_WIFI

    StreamErrorCode.NET_PORT_IN_USE -> LiveProblem.PORT_IN_USE

    StreamErrorCode.ENC_UNSUPPORTED_CONFIG -> LiveProblem.QUALITY_UNSUPPORTED

    StreamErrorCode.MIC_UNAVAILABLE -> LiveProblem.MIC_BUSY

    StreamErrorCode.ENC_STALLED,
    StreamErrorCode.CONFIG_INVALID,
    StreamErrorCode.SERVER_FAILED,
    StreamErrorCode.UNKNOWN -> LiveProblem.STREAM_FAILED
}

/** The problem cards, stacked 8 dp apart. Draws nothing when there is no problem. */
@Composable
internal fun ProblemNotices(
    problems: List<LiveProblem>,
    state: LiveUiState,
    actions: LiveActions,
    onChangeQuality: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (problems.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AfterlensDimens.Space8)) {
        problems.forEach { problem ->
            ProblemNotice(problem, state, actions, onChangeQuality)
        }
    }
}

@Composable
private fun ProblemNotice(
    problem: LiveProblem,
    state: LiveUiState,
    actions: LiveActions,
    onChangeQuality: () -> Unit
) {
    val permission =
        problem == LiveProblem.CAMERA_PERMISSION || problem == LiveProblem.CAMERA_BLOCKED
    val tag = if (permission) LiveScreenTags.PERMISSION else LiveScreenTags.NOTICE
    val modifier = Modifier.testTag(tag)
    when (problem) {
        LiveProblem.NO_CAMERA -> Notice(
            kind = NoticeKind.CRITICAL,
            title = stringResource(R.string.live_problem_no_camera_title),
            body = stringResource(R.string.live_problem_no_camera_body),
            modifier = modifier
        )

        LiveProblem.CAMERA_PERMISSION -> Notice(
            kind = NoticeKind.INFO,
            title = stringResource(R.string.live_problem_camera_title),
            body = stringResource(R.string.live_problem_camera_body),
            modifier = modifier,
            actionLabel = stringResource(R.string.live_problem_camera_action),
            onAction = actions::requestCameraAccess
        )

        LiveProblem.CAMERA_BLOCKED -> Notice(
            kind = NoticeKind.INFO,
            title = stringResource(R.string.live_problem_camera_title),
            body = stringResource(R.string.live_problem_camera_blocked_body),
            modifier = modifier,
            actionLabel = stringResource(R.string.live_problem_camera_blocked_action),
            onAction = actions::openAppSettings
        )

        LiveProblem.STOPPED_BY_ANDROID -> Notice(
            kind = NoticeKind.CRITICAL,
            title = stringResource(R.string.live_problem_killed_title),
            body = stringResource(
                R.string.live_problem_killed_body,
                state.unexpectedStop.orEmpty()
            ),
            modifier = modifier,
            actionLabel = stringResource(R.string.live_problem_killed_action),
            onAction = actions::openBatteryHelp
        )

        LiveProblem.CAMERA_BUSY -> Notice(
            kind = NoticeKind.INFO,
            title = stringResource(R.string.live_problem_busy_title),
            body = stringResource(R.string.live_problem_busy_body),
            modifier = modifier,
            actionLabel = stringResource(R.string.live_problem_try_again),
            onAction = actions::start,
            actionStyle = NoticeActionStyle.OUTLINE
        )

        LiveProblem.NO_WIFI -> Notice(
            kind = NoticeKind.INFO,
            title = stringResource(R.string.live_problem_wifi_title),
            body = stringResource(R.string.live_problem_wifi_body),
            modifier = modifier,
            actionLabel = stringResource(R.string.live_problem_wifi_action),
            onAction = actions::openWifiSettings
        )

        LiveProblem.PORT_IN_USE -> Notice(
            kind = NoticeKind.CRITICAL,
            title = stringResource(R.string.live_problem_port_title),
            body = stringResource(R.string.live_problem_port_body),
            modifier = modifier,
            actionLabel = stringResource(R.string.live_problem_port_action),
            onAction = actions::openSettings,
            actionStyle = NoticeActionStyle.OUTLINE
        )

        LiveProblem.QUALITY_UNSUPPORTED -> Notice(
            kind = NoticeKind.CRITICAL,
            title = stringResource(R.string.live_problem_quality_title),
            body = stringResource(R.string.live_problem_quality_body),
            modifier = modifier,
            actionLabel = stringResource(R.string.live_problem_quality_action),
            onAction = onChangeQuality
        )

        LiveProblem.MIC_BUSY -> Notice(
            kind = NoticeKind.CRITICAL,
            title = stringResource(R.string.live_problem_mic_title),
            body = stringResource(R.string.live_problem_mic_body),
            modifier = modifier,
            actionLabel = stringResource(R.string.live_problem_try_again),
            onAction = actions::start,
            actionStyle = NoticeActionStyle.OUTLINE
        )

        LiveProblem.STREAM_FAILED -> Notice(
            kind = NoticeKind.CRITICAL,
            title = stringResource(R.string.live_problem_failed_title),
            body = stringResource(R.string.live_problem_failed_body),
            modifier = modifier,
            actionLabel = stringResource(R.string.live_problem_try_again),
            onAction = actions::start,
            actionStyle = NoticeActionStyle.OUTLINE
        )

        LiveProblem.PHONE_HOT -> Notice(
            kind = NoticeKind.WARNING,
            title = stringResource(R.string.live_problem_warm_title),
            body = stringResource(
                R.string.live_problem_hot_body,
                (state.stream as? StreamState.Live)?.config?.video?.fps ?: REDUCED_FPS
            ),
            modifier = modifier
        )

        LiveProblem.PHONE_WARM -> Notice(
            kind = NoticeKind.WARNING,
            title = stringResource(R.string.live_problem_warm_title),
            body = stringResource(R.string.live_problem_warm_body),
            modifier = modifier
        )
    }
}

/** What ThermalLadder.reduce lowers the frame rate to; only a fallback for the text. */
private const val REDUCED_FPS = 15
