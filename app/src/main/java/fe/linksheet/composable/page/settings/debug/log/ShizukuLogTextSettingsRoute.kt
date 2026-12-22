package fe.linksheet.composable.page.settings.debug.log

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import fe.linksheet.R
import app.linksheet.compose.extension.collectOnIO
import app.linksheet.compose.extension.listHelper
import app.linksheet.compose.util.ListState
import app.linksheet.compose.util.listState
import app.linksheet.feature.shizuku.log.ShizukuLogEntry
import fe.linksheet.module.viewmodel.ShizukuLogTextSettingsViewModel
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import app.linksheet.compose.R as CommonR

@Composable
fun ShizukuLogTextSettingsRoute(
    onBackPressed: () -> Unit,
    sessionId: String?,
    sessionName: String,
    viewModel: ShizukuLogTextSettingsViewModel = koinViewModel(parameters = { parametersOf(sessionId) }),
) {
    val context = LocalContext.current
    val logEntries by viewModel.logEntries.collectOnIO(null)
    val listState = remember(logEntries?.size) {
        listState(logEntries)
    }

    var showShareDialog by remember { mutableStateOf(false) }

    val text = stringResource(id = R.string.settings_debug_log_viewer__title_log_captured_at, sessionName)

    if (showShareDialog) {
        val plainText = remember(logEntries) {
            viewModel.buildPlainText(logEntries.orEmpty())
        }
        AlertDialog(
            onDismissRequest = { showShareDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = null
                )
            },
            title = { Text(text = stringResource(R.string.shizuku_logs_share_dialog_title)) },
            text = { Text(text = stringResource(R.string.shizuku_logs_share_dialog_text)) },
            dismissButton = {
                TextButton(onClick = { showShareDialog = false }) {
                    Text(text = stringResource(id = CommonR.string.generic__button_text_cancel))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showShareDialog = false
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText(sessionName, plainText))
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, sessionName)
                        putExtra(Intent.EXTRA_TEXT, plainText)
                    }
                    context.startActivity(Intent.createChooser(intent, sessionName))
                }) {
                    Text(text = stringResource(R.string.shizuku_logs_share))
                }
            }
        )
    }

    LogTextPageScaffold(
        headline = stringResource(id = R.string.shizuku_logs),
        onBackPressed = onBackPressed,
        floatingActionButton = {
            if (listState == ListState.Items) {
                FloatingActionButton(
                    modifier = Modifier.padding(paddingValues = WindowInsets.navigationBars.asPaddingValues()),
                    onClick = { showShareDialog = true }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null
                    )
                }
            }
        }
    ) {
        divider(
            key = R.string.settings_debug_log_viewer__title_log_captured_at,
            text = text
        )

        listHelper(
            noItems = R.string.shizuku_logs_no_entries,
            listState = listState,
            list = logEntries?.let { entries -> toCards(entries) },
            listKey = { it.hashCode() }
        ) { card, _, _ -> LogCard(card) }
    }
}

private fun toCards(entries: List<ShizukuLogEntry>): List<PrefixMessageCardContent> {
    val cards = mutableListOf<PrefixMessageCardContent>()
    for (entry in entries) {
        val last = cards.lastOrNull()
        val card = if (last != null && last.prefix == entry.category) {
            last
        } else {
            PrefixMessageCardContent(
                type = entry.level,
                prefix = entry.category,
                start = entry.time
            ).also { cards.add(it) }
        }
        val diff = entry.time - card.start
        val seconds = diff / 1000
        val millis = (diff % 1000).toInt()
        val line = String.format("%02d.%03dS", seconds, millis)
        card.messages.add("${entry.level}+$line: ${entry.message}")
        entry.detail?.takeIf { it.isNotBlank() }?.let { detail ->
            card.messages.add(detail)
        }
    }
    return cards
}
