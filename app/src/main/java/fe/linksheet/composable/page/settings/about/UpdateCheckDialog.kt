package fe.linksheet.composable.page.settings.about

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fe.linksheet.R
import fe.linksheet.module.update.UpdateErrorKind
import fe.linksheet.module.update.UpdateRelease
import fe.linksheet.module.viewmodel.UpdateCheckState
import fe.linksheet.module.viewmodel.UpdateCheckViewModel
import org.koin.androidx.compose.koinViewModel
import java.io.File

@Composable
fun UpdateCheckDialog(
    onDismiss: () -> Unit,
    viewModel: UpdateCheckViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var permissionHint by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.check()
    }

    LaunchedEffect(state) {
        val current = state
        if (current is UpdateCheckState.ReadyToInstall) {
            runCatching { installUpdate(context, current.file) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.update_check_title)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (val current = state) {
                    UpdateCheckState.Checking -> ProgressRow(R.string.update_checking)
                    UpdateCheckState.UpToDate -> Text(
                        stringResource(R.string.update_up_to_date, viewModel.installedVersion)
                    )
                    is UpdateCheckState.UpdateAvailable -> UpdateAvailableContent(
                        release = current.release,
                        onOpenUrl = uriHandler::openUri,
                    )
                    is UpdateCheckState.Downloading -> ProgressRow(R.string.update_downloading)
                    is UpdateCheckState.ReadyToInstall -> Text(stringResource(R.string.update_ready))
                    is UpdateCheckState.Error -> Text(stringResource(current.kind.messageRes()))
                }

                if (permissionHint) {
                    Text(stringResource(R.string.update_permission_hint))
                }
            }
        },
        confirmButton = {
            when (val current = state) {
                is UpdateCheckState.UpdateAvailable -> {
                    TextButton(onClick = {
                        if (canInstall(context)) {
                            permissionHint = false
                            viewModel.download()
                        } else {
                            permissionHint = true
                            openUnknownAppSourcesSettings(context)
                        }
                    }) {
                        Text(stringResource(R.string.update_download_and_install))
                    }
                }
                is UpdateCheckState.ReadyToInstall -> {
                    TextButton(onClick = { installUpdate(context, current.file) }) {
                        Text(stringResource(R.string.update_install))
                    }
                }
                is UpdateCheckState.Error -> {
                    TextButton(onClick = {
                        permissionHint = false
                        viewModel.check()
                    }) {
                        Text(stringResource(R.string.update_retry))
                    }
                }
                else -> Unit
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.update_close))
            }
        },
    )
}

@Composable
private fun ProgressRow(@StringRes text: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(12.dp))
        Text(stringResource(text))
    }
}

@Composable
private fun UpdateAvailableContent(release: UpdateRelease, onOpenUrl: (String) -> Unit) {
    Text(
        text = stringResource(R.string.update_available, release.tagName),
        style = MaterialTheme.typography.titleSmall,
    )

    release.publishedAt?.let { publishedAt ->
        Text(stringResource(R.string.update_published, publishedAt.take(10)))
    }

    val notes = release.body?.takeIf { it.isNotBlank() }
    if (notes != null) {
        Text(
            text = stringResource(R.string.update_release_notes),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(formatReleaseNotes(notes), style = MaterialTheme.typography.bodyMedium)
    } else {
        Text(stringResource(R.string.update_no_release_notes))
    }

    TextButton(onClick = { onOpenUrl(release.htmlUrl) }) {
        Text(stringResource(R.string.update_view_on_github))
    }
}

private fun formatReleaseNotes(markdown: String): String {
    return markdown.lineSequence().joinToString("\n") { line ->
        val trimmed = line.trimEnd()
        when {
            trimmed.startsWith("### ") -> trimmed.removePrefix("### ").trim()
            trimmed.startsWith("## ") -> trimmed.removePrefix("## ").trim()
            trimmed.startsWith("# ") -> trimmed.removePrefix("# ").trim()
            trimmed.startsWith("- ") -> "• " + trimmed.removePrefix("- ").trim()
            trimmed.startsWith("* ") -> "• " + trimmed.removePrefix("* ").trim()
            else -> trimmed
        }
    }.trim()
}

@StringRes
private fun UpdateErrorKind.messageRes(): Int = when (this) {
    UpdateErrorKind.NETWORK -> R.string.update_error_network
    UpdateErrorKind.INVALID_RELEASE -> R.string.update_error_invalid_release
    UpdateErrorKind.INVALID_VERSION -> R.string.update_error_invalid_version
    UpdateErrorKind.NO_APK -> R.string.update_error_no_apk
    UpdateErrorKind.DOWNLOAD_FAILED -> R.string.update_error_download
    UpdateErrorKind.SIZE_MISMATCH -> R.string.update_error_size
    UpdateErrorKind.DIGEST_MISMATCH -> R.string.update_error_digest
}

private fun canInstall(context: Context): Boolean {
    return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
        context.packageManager.canRequestPackageInstalls()
}

private fun openUnknownAppSourcesSettings(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

    val intent = Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${context.packageName}"),
    )
    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

private fun installUpdate(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}
