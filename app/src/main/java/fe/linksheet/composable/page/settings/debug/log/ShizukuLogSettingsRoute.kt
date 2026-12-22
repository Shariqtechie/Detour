package fe.linksheet.composable.page.settings.debug.log

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import fe.android.compose.content.OptionalContent
import fe.android.compose.dialog.helper.confirm.ConfirmActionDialog
import fe.android.compose.dialog.helper.confirm.rememberConfirmActionDialog
import fe.android.compose.feedback.FeedbackType
import fe.android.compose.feedback.LocalHapticFeedbackInteraction
import fe.android.compose.feedback.wrap
import fe.android.compose.icon.iconPainter
import fe.android.compose.text.DefaultContent.Companion.text
import fe.android.compose.text.OptionalTextContent
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.android.compose.text.TextContent
import fe.composekit.component.CommonDefaults
import fe.composekit.component.ContentType
import fe.composekit.component.list.column.group.horizontalDividerItem
import fe.composekit.component.list.column.shape.ClickableShapeListItem
import fe.composekit.component.list.item.default.DefaultTwoLineIconClickableShapeListItem
import fe.composekit.component.shape.CustomShapeDefaults
import fe.composekit.route.Route
import fe.linksheet.R
import fe.linksheet.navigation.ShizukuLogTextViewerRoute
import app.linksheet.compose.extension.collectOnIO
import app.linksheet.compose.extension.listHelper
import app.linksheet.compose.page.SaneScaffoldSettingsPage
import app.linksheet.compose.util.listState
import fe.linksheet.module.viewmodel.ShizukuLogSettingsViewModel
import org.koin.androidx.compose.koinViewModel
import app.linksheet.compose.R as CommonR

@Composable
fun ShizukuLogSettingsRoute(
    onBackPressed: () -> Unit,
    navigate: (Route) -> Unit,
    viewModel: ShizukuLogSettingsViewModel = koinViewModel(),
) {
    val interaction = LocalHapticFeedbackInteraction.current

    val files by viewModel.files.collectOnIO()
    val mapState = remember(files) {
        listState(files)
    }

    val confirmDeleteDialog = rememberConfirmActionDialog<String>()
    var showDeleteAllDialog by remember { mutableStateOf(false) }

    ConfirmActionDialog(
        state = confirmDeleteDialog,
        onConfirm = { sessionId -> viewModel.deleteFileAsync(sessionId) },
        onDismiss = { _ -> }
    ) {
        DeleteLogDialog(
            dismiss = interaction.wrap(FeedbackType.Decline, confirmDeleteDialog::dismiss),
            confirm = interaction.wrap(FeedbackType.Confirm, confirmDeleteDialog::confirm),
        )
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteForever,
                    contentDescription = null
                )
            },
            title = { Text(text = stringResource(R.string.shizuku_logs_delete_all_title)) },
            text = { Text(text = stringResource(R.string.shizuku_logs_delete_all_text)) },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) {
                    Text(text = stringResource(id = CommonR.string.generic__button_text_cancel))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteAllDialog = false
                    viewModel.deleteAllAsync()
                }) {
                    Text(text = stringResource(id = CommonR.string.generic__button_text_delete))
                }
            }
        )
    }

    SaneScaffoldSettingsPage(
        headline = stringResource(id = R.string.shizuku_logs),
        onBackPressed = onBackPressed
    ) {
        item(key = R.string.current_session) {
            ShizukuLogSessionListItem(
                logRoute = ShizukuLogTextViewerRoute(null, viewModel.startupTime),
                navigate = navigate,
                headline = text(viewModel.startupTime),
                subtitle = textContent(id = R.string.current_session)
            )
        }

        divider(id = R.string.log_files, key = "divider|shizuku_log_files")
        listHelper(
            noItems = R.string.shizuku_logs_no_sessions,
            listState = mapState,
            list = files,
            listKey = { it.id },
        ) { session, padding, shape ->
            val route = remember(session) {
                ShizukuLogTextViewerRoute(session.id, session.info)
            }

            ShizukuLogSessionListItem(
                logRoute = route,
                navigate = navigate,
                shape = shape,
                padding = padding,
                headline = text(session.info),
                subtitle = text(
                    pluralStringResource(
                        R.plurals.shizuku_logs_entries,
                        session.entryCount,
                        session.entryCount
                    )
                ),
                trailingContent = {
                    FilledTonalIconButton(onClick = { confirmDeleteDialog.open(session.id) }) {
                        Icon(imageVector = Icons.Rounded.DeleteOutline, contentDescription = null)
                    }
                }
            )
        }

        if (files.isNotEmpty()) {
            horizontalDividerItem()

            item(key = "delete_all_shizuku_logs", contentType = ContentType.SingleGroupItem) {
                DefaultTwoLineIconClickableShapeListItem(
                    headlineContent = textContent(R.string.shizuku_logs_delete_all),
                    icon = Icons.Rounded.DeleteForever.iconPainter,
                    onClick = { showDeleteAllDialog = true }
                )
            }
        }
    }
}

@Composable
private fun ShizukuLogSessionListItem(
    logRoute: ShizukuLogTextViewerRoute,
    navigate: (Route) -> Unit,
    shape: Shape = CustomShapeDefaults.SingleShape,
    padding: PaddingValues = CommonDefaults.EmptyPadding,
    headline: TextContent,
    subtitle: OptionalTextContent,
    trailingContent: OptionalContent = null,
) {
    ClickableShapeListItem(
        shape = shape,
        padding = padding,
        role = Role.Button,
        onClick = { navigate(logRoute) },
        headlineContent = headline,
        supportingContent = subtitle,
        trailingContent = trailingContent
    )
}
