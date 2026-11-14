package io.github.vanowarna.afterlens

import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.vanowarna.afterlens.core.designsystem.AfterlensColors
import io.github.vanowarna.afterlens.core.designsystem.AfterlensDimens
import io.github.vanowarna.afterlens.core.designsystem.AfterlensType
import io.github.vanowarna.afterlens.core.designsystem.ListGroup
import io.github.vanowarna.afterlens.core.designsystem.ListRow

/**
 * About and licences (P9, Settings → Help): version, developer, the app's licence, the source,
 * privacy policy and issue links (P10) and a summary of the third-party notices in the NOTICE
 * file. The full texts live in the repository.
 */
@Composable
fun AboutScreen(versionName: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val repoUrl = stringResource(R.string.about_repo_url)
    val privacyUrl = stringResource(R.string.about_privacy_url)
    val issuesUrl = stringResource(R.string.about_issues_url)
    val apache = stringResource(R.string.about_apache)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AfterlensColors.Base)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AfterlensDimens.ScreenMargin)
            .padding(bottom = AfterlensDimens.Space24)
            .testTag("about_screen"),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        ScreenHeader(
            title = stringResource(R.string.about_title),
            backLabel = stringResource(R.string.settings_back),
            onBack = onBack
        )
        Text(
            stringResource(R.string.about_tagline),
            style = AfterlensType.Body,
            color = AfterlensColors.TextSecondary
        )

        ListGroup(label = stringResource(R.string.app_name)) {
            item {
                ListRow(
                    title = stringResource(R.string.about_version),
                    value = versionName,
                    valueMono = true
                )
            }
            item {
                ListRow(
                    title = stringResource(R.string.about_developer),
                    value = stringResource(R.string.about_developer_name)
                )
            }
            item { ListRow(title = stringResource(R.string.about_licence), value = apache) }
            item {
                ListRow(
                    title = stringResource(R.string.about_source),
                    subtitle = repoUrl,
                    subtitleMono = true,
                    showChevron = true,
                    onClick = { openUrl(context, repoUrl) },
                    modifier = Modifier.testTag("about_source")
                )
            }
            item {
                ListRow(
                    title = stringResource(R.string.about_privacy),
                    subtitle = stringResource(R.string.about_privacy_summary),
                    showChevron = true,
                    onClick = { openUrl(context, privacyUrl) },
                    modifier = Modifier.testTag("about_privacy")
                )
            }
            item {
                ListRow(
                    title = stringResource(R.string.about_report_problem),
                    subtitle = stringResource(R.string.about_report_problem_summary),
                    showChevron = true,
                    onClick = { openUrl(context, issuesUrl) },
                    modifier = Modifier.testTag("about_issues")
                )
            }
        }

        ListGroup(label = stringResource(R.string.about_group_third_party)) {
            item { ThirdPartyRow(R.string.about_rootencoder, apache) }
            item {
                ThirdPartyRow(
                    R.string.about_rtsp_server,
                    stringResource(R.string.about_rtsp_server_note)
                )
            }
            item { ThirdPartyRow(R.string.about_zxing, apache) }
            item { ThirdPartyRow(R.string.about_androidx, apache) }
            item { ThirdPartyRow(R.string.about_geist, stringResource(R.string.about_ofl)) }
        }

        Text(
            stringResource(R.string.about_full_texts),
            style = AfterlensType.Caption,
            color = AfterlensColors.TextTertiary
        )
        Text(
            stringResource(R.string.about_copyright),
            style = AfterlensType.Caption,
            color = AfterlensColors.TextTertiary
        )
    }
}

/** One third-party notice: the project's name and its licence. */
@Composable
private fun ThirdPartyRow(@StringRes name: Int, licence: String) {
    ListRow(title = stringResource(name), subtitle = licence)
}

/** Opens [url] in the browser; does nothing if the phone has none. */
private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: RuntimeException) {
        // ActivityNotFoundException: no browser installed.
    }
}
