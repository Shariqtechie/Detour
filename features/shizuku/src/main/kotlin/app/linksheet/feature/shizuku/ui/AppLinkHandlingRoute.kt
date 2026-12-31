package app.linksheet.feature.shizuku.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.linksheet.compose.list.item.PreferenceSwitchListItem
import app.linksheet.feature.app.core.DomainVerificationAppInfo
import app.linksheet.feature.app.core.LinkHandling
import app.linksheet.feature.app.ui.AppInfoIcon
import app.linksheet.feature.app.ui.AppListPage
import app.linksheet.feature.shizuku.R
import app.linksheet.feature.shizuku.service.allOk
import app.linksheet.feature.shizuku.viewmodel.AppLinkHandlingViewModel
import fe.android.compose.text.ComposableTextContent.Companion.content
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.composekit.component.CommonDefaults
import fe.composekit.component.ContentType
import fe.composekit.component.list.column.group.horizontalDividerItem
import fe.composekit.component.list.column.group.spacerItem
import fe.composekit.component.list.item.ContentPosition
import fe.composekit.component.list.item.toEnabledContentSet
import fe.composekit.component.list.item.type.SwitchListItem
import fe.composekit.core.AndroidVersion
import org.koin.androidx.compose.koinViewModel
import app.linksheet.compose.R as CommonR

@Composable
fun AppLinkHandlingRoute(
    onBackPressed: () -> Unit,
    viewModel: AppLinkHandlingViewModel = koinViewModel(),
) {
    val context = LocalContext.current

    val enabled by viewModel.enabledFlow.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle(
        minActiveState = Lifecycle.State.RESUMED
    )
    val rowsByPackage by viewModel.rowsByPackage.collectAsStateWithLifecycle()
    val loadFailed by viewModel.loadFailed.collectAsStateWithLifecycle()
    val resetRunning by viewModel.resetRunning.collectAsStateWithLifecycle()
    val batchRunning by viewModel.batchRunning.collectAsStateWithLifecycle()
    val appListState by viewModel.appListModel.appsFiltered.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    var showResetDialog by remember { mutableStateOf(false) }
    val ready = AndroidVersion.isAtLeastApi31S() && enabled && status.allOk
    val controlsEnabled = ready && !resetRunning && !batchRunning
    val shownApps = appListState?.apps.orEmpty()
    val canAllOn = controlsEnabled && shownApps.any { info ->
        val allowed = rowsByPackage[info.packageName]?.allowed
            ?: (info.linkHandling == LinkHandling.Allowed)
        !allowed
    }
    val canAllOff = controlsEnabled && shownApps.any { info ->
        val allowed = rowsByPackage[info.packageName]?.allowed
            ?: (info.linkHandling == LinkHandling.Allowed)
        allowed
    }

    if (showResetDialog) {
        ResetAppLinksConfirmationDialog(
            onDismiss = { showResetDialog = false },
            onConfirm = {
                showResetDialog = false
                viewModel.resetAppLinks()
            }
        )
    }

    AppListPage(
        titleContent = textContent(R.string.settings_shizuku__title_app_link_handling),
        appListModel = viewModel.appListModel,
        onBackPressed = onBackPressed,
        noItems = if (loadFailed) null else R.string.settings_shizuku__text_no_apps,
        notFound = if (loadFailed) null else R.string.settings_shizuku__text_no_matching_apps,
        hideContentWhileLoading = true,
        header = {
            item(key = "app_link_handling_actions", contentType = ContentType.SingleGroupItem) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.setAll(true) },
                        enabled = canAllOn,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = stringResource(R.string.settings_shizuku__button_all_on))
                    }
                    OutlinedButton(
                        onClick = { viewModel.setAll(false) },
                        enabled = canAllOff,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = stringResource(R.string.settings_shizuku__button_all_off))
                    }
                }
            }

            item(key = "app_link_handling_info", contentType = ContentType.SingleGroupItem) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_shizuku__text_app_link_handling_info),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (loadFailed && shownApps.isEmpty()) {
                item(key = "app_link_handling_load_error") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.settings_shizuku__text_could_not_load_apps),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        TextButton(onClick = { viewModel.refresh() }) {
                            Text(text = stringResource(R.string.settings_shizuku__button_retry))
                        }
                    }
                }
            }
        },
        footer = {
            horizontalDividerItem()

            divider(
                id = R.string.settings_shizuku__divider_options,
                key = "divider|app_link_handling_options"
            )

            item(
                key = R.string.settings_shizuku__title_auto_disable_link_handling,
                contentType = ContentType.SingleGroupItem
            ) {
                PreferenceSwitchListItem(
                    enabled = (ready && !resetRunning).toEnabledContentSet(),
                    statePreference = viewModel.autoDisableLinkHandling,
                    headlineContent = textContent(R.string.settings_shizuku__title_auto_disable_link_handling),
                    supportingContent = textContent(R.string.settings_shizuku__text_auto_disable_link_handling),
                )
            }

            horizontalDividerItem()

            item(key = "app_link_handling_reset", contentType = ContentType.SingleGroupItem) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_shizuku__title_reset_app_link_verification),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.settings_shizuku__text_reset_app_link_verification),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { showResetDialog = true },
                        enabled = controlsEnabled
                    ) {
                        if (resetRunning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.size(8.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.size(8.dp))
                        }
                        Text(
                            text = if (resetRunning) {
                                stringResource(R.string.settings_shizuku__text_updating)
                            } else {
                                stringResource(id = CommonR.string.generic__button_text_reset)
                            }
                        )
                    }
                }
            }

            spacerItem(height = 24.dp)
        }
    ) { appInfo, padding, shape ->
        val row = rowsByPackage[appInfo.packageName]
        val allowed = row?.allowed ?: (appInfo.linkHandling == LinkHandling.Allowed)
        val suspended = row?.suspended ?: false
        AppLinkRowItem(
            appInfo = appInfo,
            allowed = allowed,
            suspended = suspended,
            controlsEnabled = controlsEnabled,
            padding = padding,
            shape = shape,
            onToggle = { allowedValue -> viewModel.toggle(appInfo.packageName, allowedValue) }
        )
    }
}

@Composable
private fun AppLinkRowItem(
    appInfo: DomainVerificationAppInfo,
    allowed: Boolean,
    suspended: Boolean,
    controlsEnabled: Boolean,
    padding: PaddingValues,
    shape: Shape,
    onToggle: (Boolean) -> Unit,
) {
    SwitchListItem(
        enabled = controlsEnabled.toEnabledContentSet(),
        shape = shape,
        padding = padding,
        position = ContentPosition.Trailing,
        checked = allowed,
        onCheckedChange = onToggle,
        headlineContent = content {
            Text(
                text = appInfo.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supportingContent = content {
            Column {
                Text(
                    text = appInfo.packageName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = pluralStringResource(
                        R.plurals.settings_shizuku__text_hosts,
                        appInfo.hostSum,
                        appInfo.hostSum
                    )
                )
                if (suspended) {
                    Text(text = stringResource(R.string.settings_shizuku__text_suspended))
                }
            }
        },
        otherContent = {
            AppInfoIcon(
                modifier = CommonDefaults.BaseContentModifier,
                appInfo = appInfo.appInfo
            )
        }
    )
}

@Composable
private fun ResetAppLinksConfirmationDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = null
            )
        },
        title = {
            Text(text = stringResource(R.string.settings_shizuku__dialog_reset_title))
        },
        text = {
            Column {
                Text(text = stringResource(R.string.settings_shizuku__dialog_reset_text))
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.settings_shizuku__dialog_reset_extra),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(id = CommonR.string.generic__button_text_cancel))
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = stringResource(R.string.settings_shizuku__dialog_reset_confirm))
            }
        }
    )
}
