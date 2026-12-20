package app.linksheet.feature.downloader.ui

import android.Manifest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle as collectFlowAsState
import app.linksheet.compose.ConnectedToggleButtonFlowRow
import app.linksheet.compose.list.item.PreferenceSwitchListItem
import app.linksheet.compose.page.SaneScaffoldSettingsPage
import app.linksheet.feature.app.core.ActivityAppInfo
import app.linksheet.feature.app.ui.AppInfoIcon
import app.linksheet.feature.downloader.R
import app.linksheet.feature.downloader.core.DownloaderMode
import app.linksheet.feature.downloader.core.decodePackageSet
import app.linksheet.feature.downloader.viewmodel.DownloaderSettingsViewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionState
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import fe.android.compose.icon.iconPainter
import fe.android.compose.text.AnnotatedStringResourceContent.Companion.annotatedStringResource
import fe.android.compose.text.DefaultContent.Companion.text
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.android.preference.helper.compose.StatePreference
import fe.composekit.component.ContentType
import fe.composekit.component.list.column.shape.ClickableShapeListItem
import fe.composekit.component.list.item.ContentPosition
import fe.composekit.component.list.item.default.DefaultTwoLineIconClickableShapeListItem
import fe.composekit.component.list.item.toEnabledContentSet
import fe.composekit.component.list.item.type.SliderListItem
import fe.composekit.component.list.item.type.SwitchListItem
import fe.composekit.core.AndroidVersion
import fe.composekit.preference.collectAsStateWithLifecycle
import fe.composekit.route.Route
import org.koin.androidx.compose.koinViewModel
import app.linksheet.compose.R as CommonR
import app.linksheet.feature.downloader.navigation.DownloaderManagerRoute

private val downloaderModes = listOf(DownloaderMode.Auto, DownloaderMode.Manual)

@OptIn(ExperimentalPermissionsApi::class)
@Composable
internal fun DownloaderSettings(
    onBackPressed: () -> Unit,
    navigate: (Route) -> Unit,
    viewModel: DownloaderSettingsViewModel = koinViewModel(),
) {
    val writeExternalStoragePermissionState = downloaderPermissionState()
    val enableDownloader by viewModel.enableDownloader.collectAsStateWithLifecycle()
    val contentSet = remember(enableDownloader) { enableDownloader.toEnabledContentSet() }

    val twoStagePicker by viewModel.twoStagePicker.collectAsStateWithLifecycle()
    val chosenDownloaders by viewModel.chosenDownloaders.collectAsStateWithLifecycle()
    val managers by viewModel.downloadManagers.collectFlowAsState()
    val chosenSet = remember(chosenDownloaders) { decodePackageSet(chosenDownloaders) }

    SaneScaffoldSettingsPage(
        headline = stringResource(id = R.string.settings_links_downloader__title_downloader),
        onBackPressed = onBackPressed
    ) {
        item(key = R.string.enable_downloader, contentType = ContentType.SingleGroupItem) {
            SwitchListItem(
                checked = enableDownloader,
                onCheckedChange = { value ->
                    requestDownloadPermission(
                        writeExternalStoragePermissionState,
                        { viewModel.enableDownloader(it) },
                        value
                    )
                },
                position = ContentPosition.Trailing,
                headlineContent = textContent(R.string.enable_downloader),
                supportingContent = annotatedStringResource(R.string.enable_downloader_explainer),
            )
        }

        divider(id = CommonR.string.generic__text_mode, key = "divider|generic__text_mode")
        item(key = -CommonR.string.generic__text_mode, contentType = ContentType.SingleGroupItem) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val downloaderMode by viewModel.mode.collectAsStateWithLifecycle()
                ConnectedToggleButtonFlowRow(
                    current = downloaderMode,
                    items = downloaderModes,
                    onChange = { viewModel.mode(it) },
                    itemContent = {
                        Text(
                            text = stringResource(
                                id = when (it) {
                                    DownloaderMode.Auto -> R.string.settings_downloader__title_mode_auto
                                    DownloaderMode.Manual -> R.string.settings_downloader__title_mode_manual
                                }
                            )
                        )
                    }
                )

                Text(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    text = stringResource(
                        id = when (downloaderMode) {
                            DownloaderMode.Auto -> R.string.settings_downloader__subtitle_mode_auto
                            DownloaderMode.Manual -> R.string.settings_downloader__subtitle_mode_manual
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        divider(id = CommonR.string.options, key = "divider|options")
        group(size = 6) {
            item(key = R.string.downloader_preferred_manager) { padding, shape ->
                DefaultTwoLineIconClickableShapeListItem(
                    enabled = enableDownloader,
                    shape = shape,
                    padding = padding,
                    headlineContent = textContent(R.string.downloader_preferred_manager),
                    supportingContent = textContent(R.string.downloader_preferred_manager_explainer),
                    icon = Icons.Outlined.DownloadForOffline.iconPainter,
                    onClick = { navigate(DownloaderManagerRoute) }
                )
            }

            item(key = R.string.downloader_two_stage_picker) { padding, shape ->
                PreferenceSwitchListItem(
                    enabled = contentSet,
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.twoStagePicker,
                    headlineContent = textContent(R.string.downloader_two_stage_picker),
                    supportingContent = textContent(R.string.downloader_two_stage_picker_explainer),
                )
            }

            item(key = R.string.downloader_chosen_apps_title) { padding, shape ->
                ChosenAppsItem(
                    visible = twoStagePicker && enableDownloader,
                    enabled = enableDownloader,
                    shape = shape,
                    padding = padding,
                    managers = managers,
                    chosenSet = chosenSet,
                    onChosenChange = viewModel::setChosenDownloader,
                )
            }

            item(key = R.string.downloader_url_mime_type) { padding, shape ->
                PreferenceSwitchListItem(
                    enabled = contentSet,
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.downloaderCheckUrlMimeType,
                    headlineContent = textContent(R.string.downloader_url_mime_type),
                    supportingContent = textContent(R.string.downloader_url_mime_type_explainer),
                )
            }

            item(key = CommonR.string.request_timeout) { padding, shape ->
                val requestTimeout by viewModel.requestTimeout.collectAsStateWithLifecycle()

                SliderListItem(
                    enabled = contentSet,
                    shape = shape,
                    padding = padding,
                    valueRange = 0f..30f,
                    value = requestTimeout.toFloat(),
                    onValueChange = { viewModel.requestTimeout(it.toInt()) },
                    valueFormatter = { it.toInt().toString() },
                    headlineContent = textContent(CommonR.string.request_timeout),
                    supportingContent = annotatedStringResource(CommonR.string.request_timeout_explainer),
                )
            }

            item(key = R.string.downloader_hide_after_downloading) { padding, shape ->
                PreferenceSwitchListItem(
                    enabled = contentSet,
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.hideAfterDownloading,
                    headlineContent = textContent(R.string.downloader_hide_after_downloading),
                )
            }
        }
    }
}

@Composable
private fun ChosenAppsItem(
    visible: Boolean,
    enabled: Boolean,
    shape: Shape,
    padding: PaddingValues,
    managers: List<ActivityAppInfo>,
    chosenSet: Set<String>,
    onChosenChange: (String, Boolean) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    // The list folds away when the downloader is turned off
    LaunchedEffect(enabled) {
        if (!enabled) expanded = false
    }

    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "ChosenAppsArrow",
    )

    AnimatedVisibility(
        visible = visible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ClickableShapeListItem(
                enabled = enabled,
                shape = shape,
                padding = padding,
                onClick = { if (enabled) expanded = !expanded },
                role = Role.Button,
                headlineContent = textContent(R.string.downloader_chosen_apps_title),
                supportingContent = text(
                    if (chosenSet.isEmpty()) {
                        stringResource(R.string.downloader_chosen_apps_none)
                    } else {
                        pluralStringResource(
                            id = R.plurals.downloader_chosen_apps_selected,
                            count = chosenSet.size,
                            chosenSet.size,
                        )
                    }
                ),
                trailingContent = {
                    Icon(
                        modifier = Modifier.rotate(rotation),
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                    )
                },
            )

            AnimatedVisibility(
                visible = expanded && enabled,
                enter = expandVertically(
                    animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
                    expandFrom = Alignment.Top,
                ) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(220), shrinkTowards = Alignment.Top) + fadeOut(tween(120)),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 12.dp),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (managers.isEmpty()) {
                            Text(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                text = stringResource(R.string.downloader_chosen_apps_none_found),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            managers.forEach { manager ->
                                val checked = manager.packageName in chosenSet
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable {
                                            onChosenChange(manager.packageName, !checked)
                                        }
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AppInfoIcon(size = 28.dp, appInfo = manager)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = manager.label,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    CompositionLocalProvider(
                                        LocalMinimumInteractiveComponentSize provides 0.dp,
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = null,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun downloaderPermissionState() = rememberPermissionState(
    Manifest.permission.WRITE_EXTERNAL_STORAGE
)

@OptIn(ExperimentalPermissionsApi::class)
fun requestDownloadPermission(
    permissionState: PermissionState,
    state: StatePreference<Boolean>,
    newState: Boolean,
) {
    if (!AndroidVersion.isAtLeastApi29Q() && !permissionState.status.isGranted) {
        permissionState.launchPermissionRequest()
    } else state(newState)
}

@OptIn(ExperimentalPermissionsApi::class)
fun requestDownloadPermission(
    permissionState: PermissionState,
    state: (Boolean) -> Unit,
    newState: Boolean,
) {
    if (!AndroidVersion.isAtLeastApi29Q() && !permissionState.status.isGranted) {
        permissionState.launchPermissionRequest()
    } else state(newState)
}
