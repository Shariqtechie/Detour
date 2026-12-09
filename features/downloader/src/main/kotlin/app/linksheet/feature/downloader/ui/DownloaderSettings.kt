package app.linksheet.feature.downloader.ui

import android.Manifest
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle as collectFlowAsState
import app.linksheet.compose.ConnectedToggleButtonFlowRow
import app.linksheet.compose.list.item.PreferenceSwitchListItem
import app.linksheet.compose.page.SaneScaffoldSettingsPage
import app.linksheet.feature.app.ui.AppInfoIcon
import app.linksheet.feature.downloader.R
import app.linksheet.feature.downloader.core.DownloaderMode
import app.linksheet.feature.downloader.core.DownloaderPickerMode
import app.linksheet.feature.downloader.core.decodePackageSet
import app.linksheet.feature.downloader.viewmodel.DownloaderSettingsViewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionState
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import fe.android.compose.icon.iconPainter
import fe.android.compose.text.AnnotatedStringResourceContent.Companion.annotatedStringResource
import fe.android.compose.text.ComposableTextContent.Companion.content
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.android.preference.helper.compose.StatePreference
import fe.composekit.component.ContentType
import fe.composekit.component.list.item.ContentPosition
import fe.composekit.component.list.item.default.DefaultTwoLineIconClickableShapeListItem
import fe.composekit.component.list.item.toEnabledContentSet
import fe.composekit.component.list.item.type.CheckboxListItem
import fe.composekit.component.list.item.type.RadioButtonListItem
import fe.composekit.component.list.item.type.SliderListItem
import fe.composekit.component.list.item.type.SwitchListItem
import fe.composekit.core.AndroidVersion
import fe.composekit.layout.column.group
import fe.composekit.preference.collectAsStateWithLifecycle
import fe.composekit.route.Route
import org.koin.androidx.compose.koinViewModel
import app.linksheet.compose.R as CommonR
import app.linksheet.feature.downloader.navigation.DownloaderManagerRoute

private val downloaderModes = listOf(DownloaderMode.Auto, DownloaderMode.Manual)
private val downloaderPickerModes = listOf(
    DownloaderPickerMode.AskAll,
    DownloaderPickerMode.ChosenOnly,
    DownloaderPickerMode.AlwaysOne,
)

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

    val pickerMode by viewModel.pickerMode.collectAsStateWithLifecycle()
    val chosenDownloaders by viewModel.chosenDownloaders.collectAsStateWithLifecycle()
    val defaultDownloaderPackage by viewModel.defaultDownloaderPackage.collectAsStateWithLifecycle()
    val managers by viewModel.downloadManagers.collectFlowAsState()

    val managerQuery = rememberSaveable { mutableStateOf("") }
    val chosenSet = remember(chosenDownloaders) { decodePackageSet(chosenDownloaders) }
    val filteredManagers = remember(managers, managerQuery.value) {
        val query = managerQuery.value.trim()
        if (query.isEmpty()) {
            managers
        } else {
            managers.filter {
                it.label.contains(query, ignoreCase = true) ||
                    it.packageName.contains(query, ignoreCase = true)
            }
        }
    }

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

        divider(id = R.string.downloader_picker_mode_title)

        item(
            key = -R.string.downloader_picker_mode_title,
            contentType = ContentType.SingleGroupItem
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ConnectedToggleButtonFlowRow(
                    current = pickerMode,
                    items = downloaderPickerModes,
                    onChange = viewModel::selectPickerMode,
                    itemContent = {
                        Text(
                            text = stringResource(
                                id = when (it) {
                                    DownloaderPickerMode.AskAll -> R.string.downloader_picker_mode_ask_all
                                    DownloaderPickerMode.ChosenOnly -> R.string.downloader_picker_mode_chosen_only
                                    DownloaderPickerMode.AlwaysOne -> R.string.downloader_picker_mode_always_one
                                }
                            )
                        )
                    }
                )

                Text(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    text = stringResource(
                        id = when (pickerMode) {
                            DownloaderPickerMode.AskAll -> R.string.downloader_picker_mode_ask_all_explainer
                            DownloaderPickerMode.ChosenOnly -> R.string.downloader_picker_mode_chosen_only_explainer
                            DownloaderPickerMode.AlwaysOne -> R.string.downloader_picker_mode_always_one_explainer
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        if (pickerMode != DownloaderPickerMode.AskAll) {
            divider(id = R.string.downloader_picker_apps_title)

            item(key = "downloader_manager_search") {
                OutlinedTextField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    value = managerQuery.value,
                    onValueChange = { managerQuery.value = it },
                    singleLine = true,
                    placeholder = { Text(text = stringResource(R.string.downloader_picker_search_hint)) },
                )
            }

            if (filteredManagers.isEmpty()) {
                item(key = "downloader_manager_empty") {
                    Text(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        text = stringResource(R.string.downloader_picker_no_managers),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                group(
                    list = filteredManagers,
                    key = { it.flatComponentName },
                ) { manager, padding, shape ->
                    if (pickerMode == DownloaderPickerMode.ChosenOnly) {
                        CheckboxListItem(
                            checked = manager.packageName in chosenSet,
                            onCheckedChange = { checked ->
                                viewModel.setChosenDownloader(manager.packageName, checked)
                            },
                            shape = shape,
                            padding = padding,
                            position = ContentPosition.Leading,
                            headlineContent = content {
                                Text(
                                    text = manager.label,
                                    overflow = TextOverflow.Ellipsis,
                                    maxLines = 1,
                                )
                            },
                            supportingContent = content {
                                Text(
                                    text = manager.packageName,
                                    overflow = TextOverflow.Ellipsis,
                                    maxLines = 1,
                                )
                            },
                            otherContent = { AppInfoIcon(appInfo = manager) },
                        )
                    } else {
                        RadioButtonListItem(
                            selected = manager.packageName == defaultDownloaderPackage ||
                                manager.flatComponentName == defaultDownloaderPackage,
                            onSelect = { viewModel.selectDefaultDownloader(manager.packageName) },
                            shape = shape,
                            padding = padding,
                            position = ContentPosition.Trailing,
                            headlineContent = content {
                                Text(
                                    text = manager.label,
                                    overflow = TextOverflow.Ellipsis,
                                    maxLines = 1,
                                )
                            },
                            supportingContent = content {
                                Text(
                                    text = manager.packageName,
                                    overflow = TextOverflow.Ellipsis,
                                    maxLines = 1,
                                )
                            },
                            otherContent = { AppInfoIcon(appInfo = manager) },
                        )
                    }
                }
            }
        }

        divider(id = CommonR.string.generic__text_mode)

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

        divider(id = CommonR.string.options)

        group(size = 5) {
            item(key = R.string.downloader_preferred_manager) { padding, shape ->
                DefaultTwoLineIconClickableShapeListItem(
                    shape = shape,
                    padding = padding,
                    headlineContent = textContent(R.string.downloader_preferred_manager),
                    supportingContent = textContent(R.string.downloader_preferred_manager_explainer),
                    icon = Icons.Outlined.DownloadForOffline.iconPainter,
                    onClick = { navigate(DownloaderManagerRoute) }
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
