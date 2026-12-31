package fe.linksheet.composable.page.settings.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fe.linksheet.R
import fe.linksheet.module.update.InstallPhase
import fe.linksheet.module.update.UpdateCandidate
import fe.linksheet.module.update.UpdateManager
import fe.linksheet.module.update.UpdateState
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateSheetHost() {
    val manager: UpdateManager = koinInject()
    val pending by manager.pendingOpenSheet.collectAsStateWithLifecycle()

    if (pending) {
        UpdateSheet(
            manager = manager,
            onDismiss = manager::consumeOpenSheet,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateSheet(
    manager: UpdateManager,
    onDismiss: () -> Unit,
) {
    val state by manager.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current

    DisposableEffect(manager) {
        manager.setSheetVisible(true)
        onDispose { manager.setSheetVisible(false) }
    }

    LaunchedEffect(manager) {
        if (state is UpdateState.Idle || state is UpdateState.UpToDate || state is UpdateState.Done) {
            manager.check(manual = true)
        }
    }

    LaunchedEffect(Unit) {
        manager.retryInstallAfterPermission()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.update_check_title),
                style = MaterialTheme.typography.headlineSmall,
            )

            when (val current = state) {
                UpdateState.Idle -> ProgressRow(stringResource(R.string.update_checking))

                UpdateState.Checking -> ProgressRow(stringResource(R.string.update_checking))

                UpdateState.UpToDate -> UpToDateContent(installedVersion = manager.installedVersionName)

                is UpdateState.Available -> AvailableContent(
                    candidate = current.candidate,
                    onDownload = manager::download,
                    onIgnore = manager::ignoreVersion,
                    onOpenUrl = uriHandler::openUri,
                )

                is UpdateState.Downloading -> DownloadingContent(
                    progress = current.progress,
                    onCancel = manager::cancelDownload,
                )

                is UpdateState.Verifying -> ProgressRow(stringResource(R.string.update_verifying))

                is UpdateState.ReadyToInstall -> ReadyContent(
                    candidate = current.candidate,
                    onInstall = manager::install,
                )

                is UpdateState.NeedsPermission -> PermissionContent(
                    onOpenSettings = manager::openInstallPermissionSettings,
                )

                is UpdateState.Installing -> InstallingContent(current)

                UpdateState.Done -> Text(stringResource(R.string.update_install_done))

                is UpdateState.Failed -> FailedContent(
                    message = current.message,
                    onRetry = manager::retryFailed,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.update_close))
                }
            }
        }
    }
}

@Composable
private fun ProgressRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(12.dp))
        Text(text)
    }
}

@Composable
private fun UpToDateContent(installedVersion: String) {
    Text(stringResource(R.string.update_up_to_date, installedVersion))
}

@Composable
private fun AvailableContent(
    candidate: UpdateCandidate,
    onDownload: () -> Unit,
    onIgnore: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    Text(
        text = stringResource(R.string.update_available, candidate.versionName),
        style = MaterialTheme.typography.titleMedium,
    )

    candidate.publishedAt?.let { publishedAt ->
        Text(stringResource(R.string.update_published, publishedAt.take(10)))
    }

    if (candidate.channel == fe.linksheet.module.update.UpdateChannel.BETA) {
        Text(
            text = stringResource(R.string.update_beta_build),
            style = MaterialTheme.typography.labelMedium,
        )
    }

    val notes = candidate.body?.takeIf { it.isNotBlank() }
    if (notes != null) {
        Text(
            text = stringResource(R.string.update_release_notes),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(formatReleaseNotes(notes), style = MaterialTheme.typography.bodyMedium)
    } else {
        Text(stringResource(R.string.update_no_release_notes))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TextButton(onClick = onDownload) {
            Text(stringResource(R.string.update_download_and_install))
        }
        TextButton(onClick = onIgnore) {
            Text(stringResource(R.string.update_ignore_version))
        }
        TextButton(onClick = { onOpenUrl(candidate.htmlUrl) }) {
            Text(stringResource(R.string.update_view_on_github))
        }
    }
}

@Composable
private fun DownloadingContent(progress: Float, onCancel: () -> Unit) {
    Text(
        text = stringResource(
            R.string.update_downloading_progress,
            (progress.coerceIn(0f, 1f) * 100).toInt(),
        ),
    )
    LinearProgressIndicator(
        modifier = Modifier.fillMaxWidth(),
        progress = { progress.coerceIn(0f, 1f) },
    )
    TextButton(onClick = onCancel) {
        Text(stringResource(R.string.update_cancel_download))
    }
}

@Composable
private fun ReadyContent(candidate: UpdateCandidate, onInstall: () -> Unit) {
    Text(stringResource(R.string.update_ready_version, candidate.versionName))
    TextButton(onClick = onInstall) {
        Text(stringResource(R.string.update_install))
    }
}

@Composable
private fun InstallingContent(state: UpdateState.Installing) {
    val progress = state.progress
    val text = when (state.phase) {
        InstallPhase.Preparing -> stringResource(R.string.update_install_preparing)
        InstallPhase.WaitingForConfirmation -> stringResource(R.string.update_install_waiting)
        InstallPhase.Updating -> if (progress != null) {
            stringResource(R.string.update_install_updating_progress, (progress * 100).toInt())
        } else {
            stringResource(R.string.update_install_updating)
        }
    }
    ProgressRow(text)
    if (state.phase == InstallPhase.Updating && progress != null) {
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth(),
            progress = { progress.coerceIn(0f, 1f) },
        )
    }
}

@Composable
private fun PermissionContent(onOpenSettings: () -> Unit) {    Text(stringResource(R.string.update_permission_hint))
    TextButton(onClick = onOpenSettings) {
        Text(stringResource(R.string.update_open_settings))
    }
}

@Composable
private fun FailedContent(message: String, onRetry: () -> Unit) {
    Text(message)
    TextButton(onClick = onRetry) {
        Text(stringResource(R.string.update_retry))
    }
}

private fun formatReleaseNotes(markdown: String): String {
    return markdown.lineSequence()
        .map { it.trimEnd() }
        .filterNot { it.startsWith("<!--") && it.endsWith("-->") }
        .map { trimmed ->
            when {
                trimmed.startsWith("### ") -> trimmed.removePrefix("### ").trim()
                trimmed.startsWith("## ") -> trimmed.removePrefix("## ").trim()
                trimmed.startsWith("# ") -> trimmed.removePrefix("# ").trim()
                trimmed.startsWith("- ") -> "• " + trimmed.removePrefix("- ").trim()
                trimmed.startsWith("* ") -> "• " + trimmed.removePrefix("* ").trim()
                else -> trimmed
            }
        }
        .joinToString("\n")
        .trim()
}
