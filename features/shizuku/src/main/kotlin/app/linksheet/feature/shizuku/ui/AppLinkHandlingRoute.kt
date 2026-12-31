package app.linksheet.feature.shizuku.ui

import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import app.linksheet.compose.extension.listHelper
import app.linksheet.compose.list.item.PreferenceSwitchListItem
import app.linksheet.compose.page.SaneScaffoldSettingsPage
import app.linksheet.compose.util.listState
import app.linksheet.feature.app.ui.AppInfoIcon
import app.linksheet.feature.shizuku.R
import app.linksheet.feature.shizuku.service.ShizukuStatus
import app.linksheet.feature.shizuku.service.allOk
import app.linksheet.feature.shizuku.viewmodel.AppLinkHandlingRow
import app.linksheet.feature.shizuku.viewmodel.AppLinkHandlingViewModel
import fe.android.compose.icon.iconPainter
import fe.android.compose.text.ComposableTextContent.Companion.content
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.composekit.component.CommonDefaults
import fe.composekit.component.ContentType
import fe.composekit.component.card.AlertCard
import fe.composekit.component.card.AlertCardDefaults
import fe.composekit.component.list.column.SaneLazyColumnDefaults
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
    val activity = LocalActivity.current
    val context = LocalContext.current

    val enabled by viewModel.enabledFlow.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle(
        minActiveState = Lifecycle.State.RESUMED
    )
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    val loadFailed by viewModel.loadFailed.collectAsStateWithLifecycle()
    val pending by viewModel.pending.collectAsStateWithLifecycle()
    val resetRunning by viewModel.resetRunning.collectAsStateWithLifecycle()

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
    val appListState = remember(rows?.size) { listState(rows) }

    if (showResetDialog) {
        ResetAppLinksConfirmationDialog(
            onDismiss = { showResetDialog = false },
            onConfirm = {
                showResetDialog = false
                viewModel.resetAppLinks()
            }
        )
    }

    SaneScaffoldSettingsPage(
        headline = stringResource(id = R.string.settings_shizuku__title_app_link_handling),
        onBackPressed = onBackPressed
    ) {
        if (!ready) {
            item(key = "app_link_handling_banner", contentType = ContentType.SingleGroupItem) {
                Box(
                    modifier = Modifier.padding(vertical = SaneLazyColumnDefaults.DividerHeight)
                ) {
                    ReadinessBanner(
                        enabled = enabled,
                        status = status,
                        openWeb = { viewModel.statusUseCase.openShizukuWeb(activity) },
                        openManager = { viewModel.statusUseCase.startManager(activity) },
                        requestPermission = viewModel.statusUseCase::requestPermission,
                        openShizuku = onBackPressed,
                    )
                }
            }
        }

        item(
            key = R.string.settings_shizuku__title_auto_disable_link_handling,
            contentType = ContentType.SingleGroupItem
        ) {
            PreferenceSwitchListItem(
                enabled = ready.toEnabledContentSet(),
                statePreference = viewModel.autoDisableLinkHandling,
                headlineContent = textContent(R.string.settings_shizuku__title_auto_disable_link_handling),
                supportingContent = textContent(R.string.settings_shizuku__text_auto_disable_link_handling),
            )
        }

        divider(id = R.string.settings_shizuku__divider_apps, key = "divider|app_link_handling_apps")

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

        if (loadFailed && rows == null) {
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
        } else {
            listHelper(
                noItems = R.string.settings_shizuku__text_no_apps,
                listState = appListState,
                list = rows,
                listKey = { it.appInfo.packageName },
            ) { row, padding, shape ->
                AppLinkRowItem(
                    row = row,
                    controlsEnabled = ready && !resetRunning,
                    padding = padding,
                    shape = shape,
                    onToggle = { allowed -> viewModel.toggle(row, allowed) },
                )
            }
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
                    enabled = ready && !resetRunning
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
}

@Composable
private fun AppLinkRowItem(
    row: AppLinkHandlingRow,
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
        checked = row.allowed,
        onCheckedChange = onToggle,
        headlineContent = content {
            Text(
                text = row.appInfo.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supportingContent = content {
            Column {
                Text(
                    text = row.appInfo.packageName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = pluralStringResource(
                        R.plurals.settings_shizuku__text_hosts,
                        row.appInfo.hostSum,
                        row.appInfo.hostSum
                    )
                )
                if (row.suspended) {
                    Text(text = stringResource(R.string.settings_shizuku__text_suspended))
                }
            }
        },
        otherContent = {
            AppInfoIcon(
                modifier = CommonDefaults.BaseContentModifier,
                appInfo = row.appInfo.appInfo
            )
        }
    )
}

@Composable
private fun ReadinessBanner(
    enabled: Boolean,
    status: ShizukuStatus,
    openWeb: () -> Unit,
    openManager: () -> Unit,
    requestPermission: () -> Unit,
    openShizuku: () -> Unit,
) {
    val headline: Int
    val subtitle: Int
    val icon: androidx.compose.ui.graphics.vector.ImageVector
    val action: () -> Unit
    when {
        !enabled -> {
            headline = R.string.settings_shizuku__title_enable_manager
            subtitle = R.string.settings_shizuku__text_turn_on_shizuku
            icon = Icons.Rounded.WarningAmber
            action = openShizuku
        }
        status is ShizukuStatus.Unknown -> {
            headline = R.string.settings_shizuku__title_not_installed
            subtitle = R.string.settings_shizuku__text_not_installed
            icon = Icons.Rounded.InstallMobile
            action = openWeb
        }
        status is ShizukuStatus.NoManagerSelected -> {
            headline = R.string.settings_shizuku__title_enable_manager
            subtitle = R.string.settings_shizuku__text_enable_manager
            icon = Icons.Rounded.WarningAmber
            action = openShizuku
        }
        status is ShizukuStatus.SelectedManagerNotInstalled -> {
            headline = R.string.settings_shizuku__title_not_installed
            subtitle = R.string.settings_shizuku__text_not_installed
            icon = Icons.Rounded.InstallMobile
            action = openWeb
        }
        status is ShizukuStatus.SelectedHasIncorrectSignature -> {
            headline = R.string.settings_shizuku__title_signature_mismatch
            subtitle = R.string.settings_shizuku__text_signature_mismatch
            icon = Icons.Rounded.WarningAmber
            action = openShizuku
        }
        status is ShizukuStatus.RuntimeStatus && !status.running -> {
            headline = R.string.settings_shizuku__title_not_running
            subtitle = R.string.settings_shizuku__text_not_running
            icon = Icons.Rounded.PowerSettingsNew
            action = openManager
        }
        status is ShizukuStatus.RuntimeStatus && status.permission != true -> {
            headline = R.string.settings_shizuku__title_missing_permission
            subtitle = R.string.settings_shizuku__text_missing_permission
            icon = Icons.Rounded.WarningAmber
            action = requestPermission
        }
        else -> return
    }

    AlertCard(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        icon = icon.iconPainter,
        iconOffset = AlertCardDefaults.IconOffset,
        iconContentDescription = stringResource(headline),
        headline = textContent(headline),
        subtitle = textContent(subtitle),
        onClick = action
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
