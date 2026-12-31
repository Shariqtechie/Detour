package fe.linksheet.composable.page.settings.debug

import androidx.activity.compose.LocalActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.JoinLeft
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.linksheet.compose.page.SaneScaffoldSettingsPage
import fe.android.compose.feedback.FeedbackType
import fe.android.compose.feedback.LocalHapticFeedbackInteraction
import fe.android.compose.icon.iconPainter
import fe.android.compose.text.DefaultContent.Companion.text
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.composekit.component.list.item.default.DefaultTwoLineIconClickableShapeListItem
import fe.linksheet.R
import fe.linksheet.extension.android.showToast
import fe.linksheet.module.viewmodel.DevSettingsViewModel
import fe.linksheet.navigation.logViewerSettingsRoute
import fe.linksheet.navigation.shizukuLogViewerSettingsRoute
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
fun DebugSettingsRoute(
    onBackPressed: () -> Unit,
    navigate: (String) -> Unit,
    viewModel: DevSettingsViewModel = koinViewModel(),
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val coroutineScope = rememberCoroutineScope()
    val feedback = LocalHapticFeedbackInteraction.current
    val shizukuLogsEnabled by viewModel.shizukuLogsEnabled.collectAsStateWithLifecycle(initialValue = false)

    SaneScaffoldSettingsPage(
        headline = stringResource(id = R.string.debug),
        onBackPressed = onBackPressed
    ) {
        group(
            base = 3 + if (shizukuLogsEnabled) 1 else 0,
            viewModel.miuiCompatRequired,
        ) {
            item(key = R.string.logs) { padding, shape ->
                DefaultTwoLineIconClickableShapeListItem(
                    headlineContent = textContent(R.string.logs),
                    supportingContent = textContent(R.string.logs_explainer),
                    icon = Icons.AutoMirrored.Outlined.List.iconPainter,
                    shape = shape,
                    padding = padding,
                    onClick = { navigate(logViewerSettingsRoute) }
                )
            }

            if (shizukuLogsEnabled) {
                item(key = R.string.shizuku_logs) { padding, shape ->
                    DefaultTwoLineIconClickableShapeListItem(
                        headlineContent = textContent(R.string.shizuku_logs),
                        supportingContent = textContent(R.string.shizuku_logs_explainer),
                        icon = Icons.AutoMirrored.Outlined.List.iconPainter,
                        shape = shape,
                        padding = padding,
                        onClick = { navigate(shizukuLogViewerSettingsRoute) }
                    )
                }
            }

            if (viewModel.miuiCompatRequired) {
                item(key = "Audit MIUI environment") { padding, shape ->
                    DefaultTwoLineIconClickableShapeListItem(
                        headlineContent = text("Audit MIUI environment"),
                        icon = Icons.Rounded.BugReport.iconPainter,
                        shape = shape,
                        padding = padding,
                        onClick = {
                            feedback.copy(viewModel.auditMiuiEnvironment(), FeedbackType.Confirm)
                        }
                    )
                }
            }

            item(key = "Delete all stored logs") { padding, shape ->
                DefaultTwoLineIconClickableShapeListItem(
                    headlineContent = text("Delete all stored logs"),
                    icon = Icons.Rounded.DeleteForever.iconPainter,
                    shape = shape,
                    padding = padding,
                    onClick = {
                        coroutineScope.launch {
                            val counter = viewModel.deleteAllLogs()
                            activity?.showToast("Deleted $counter log sessions")
                        }
                    }
                )
            }

            item(key = "test") { padding, shape ->
                DefaultTwoLineIconClickableShapeListItem(
                    enabled = false,
                    headlineContent = text("Database"),
                    icon = Icons.Rounded.JoinLeft.iconPainter,
                    shape = shape,
                    padding = padding,
                    onClick = {

                    }
                )
            }
        }
    }
}
