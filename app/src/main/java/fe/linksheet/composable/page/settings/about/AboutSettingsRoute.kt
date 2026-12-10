package fe.linksheet.composable.page.settings.about

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Security
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import android.text.format.DateFormat as AndroidDateFormat
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.app.ActivityCompat
import app.linksheet.compose.page.SaneScaffoldSettingsPage
import fe.android.compose.dialog.helper.confirm.ConfirmActionDialog
import fe.android.compose.dialog.helper.confirm.rememberConfirmActionDialog
import fe.android.compose.feedback.FeedbackType
import fe.android.compose.feedback.LocalHapticFeedbackInteraction
import fe.android.compose.icon.iconPainter
import fe.android.compose.text.AnnotatedStringContent.Companion.buildAnnotatedTextContent
import fe.android.compose.text.AnnotatedStringResourceContent.Companion.annotatedStringResource
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.android.span.helper.composable.fromStringRes
import fe.composekit.component.ContentType
import fe.composekit.component.list.column.group.ListItemData
import fe.composekit.component.list.item.ContentPosition
import fe.composekit.component.list.item.EnabledContent
import fe.composekit.component.list.item.default.DefaultTwoLineIconClickableShapeListItem
import fe.composekit.component.list.item.type.SwitchListItem
import fe.composekit.layout.column.group
import fe.composekit.preference.collectAsStateWithLifecycle
import fe.fastforwardkt.FastForwardRules
import fe.libredirectkt.LibRedirectMetadata
import fe.linksheet.R
import fe.linksheet.module.update.LastChecked
import fe.linksheet.module.update.formatLastChecked
import fe.linksheet.module.viewmodel.AboutSettingsViewModel
import fe.linksheet.navigation.creditsSettingsRoute
import fe.linksheet.util.LinkSheet
import fe.std.javatime.extension.unixMillisUtc
import fe.std.javatime.time.ISO8601DateTimeFormatter
import org.koin.androidx.compose.koinViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


object AboutSettingsRouteData {
    val externalVersions = arrayOf(
//        ListItemData(
//            Icons.Outlined.ClearAll.iconPainter,
//            textContent(R.string.clear_urls_version),
//            additional = ClearURLsMetadata.FETCHED_AT
//        ),
        ListItemData(
            Icons.Outlined.Bolt.iconPainter,
            textContent(R.string.fastforward_version),
            additional = FastForwardRules.fetchedAt
        ),
        ListItemData(
            Icons.Outlined.Security.iconPainter,
            textContent(R.string.libredirect_version),
            additional = LibRedirectMetadata.FETCHED_AT
        )
    )
}

@Composable
fun AboutSettingsRoute(
    onBackPressed: () -> Unit,
    navigate: (String) -> Unit,
    viewModel: AboutSettingsViewModel = koinViewModel(),
) {
    val uriHandler = LocalUriHandler.current
//    val buildType = AppSignature.checkSignature(activity)

    var devClicks by remember { mutableIntStateOf(0) }

//    LaunchedEffect(Unit) {
//        while (true) {
//            delay(5000)
//            devClicks = 0
//        }
//    }

    val interaction = LocalHapticFeedbackInteraction.current

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val state = rememberConfirmActionDialog<String>()

    val autoCheck by viewModel.updateAutoCheck.collectAsStateWithLifecycle()
    val betaChannel by viewModel.updateBetaChannel.collectAsStateWithLifecycle()
    val lastChecked by viewModel.lastChecked.collectAsState()

    var lastCheckedNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                lastCheckedNow = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            lastCheckedNow = System.currentTimeMillis()
        }
    }

    val notificationPermissionRequest = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            (context as? Activity)?.let { activity ->
                ActivityCompat.requestPermissions(
                    activity,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    NOTIFICATION_PERMISSION_REQUEST,
                )
            }
        }
    }

    ConfirmActionDialog(
        state = state,
        onConfirm = { input -> },
        onDismiss = { input -> }
    ) { input ->
        VersionDialog(dismiss = state::dismiss, confirm = state::confirm)
    }

    SaneScaffoldSettingsPage(headline = stringResource(id = R.string.about), onBackPressed = onBackPressed) {

        divider(id = R.string.links)

        group(size = 2) {
            item(key = R.string.credits) { padding, shape ->
                DefaultTwoLineIconClickableShapeListItem(
                    shape = shape,
                    padding = padding,
                    headlineContent = textContent(R.string.credits),
                    supportingContent = textContent(R.string.credits_explainer),
                    icon = Icons.Outlined.Link.iconPainter,
                    onClick = { navigate(creditsSettingsRoute) }
                )
            }

            item(key = R.string.github) { padding, shape ->
                DefaultTwoLineIconClickableShapeListItem(
                    shape = shape,
                    padding = padding,
                    headlineContent = textContent(R.string.github),
                    supportingContent = textContent(R.string.github_explainer),
                    icon = Icons.Outlined.Code.iconPainter,
                    onClick = { uriHandler.openUri(LinkSheet.Repo) }
                )
            }
        }

        if (viewModel.updaterActive) {
            divider(id = R.string.settings_about__divider_updates)

            group(size = 4) {
                item(key = R.string.update_check_now) { padding, shape ->
                    DefaultTwoLineIconClickableShapeListItem(
                        shape = shape,
                        padding = padding,
                        headlineContent = textContent(R.string.update_check_now),
                        supportingContent = textContent(R.string.update_check_now_explainer),
                        icon = Icons.Outlined.Refresh.iconPainter,
                        onClick = viewModel::checkForUpdates
                    )
                }

                item(key = R.string.update_auto_check) { padding, shape ->
                    SwitchListItem(
                        enabled = EnabledContent.all,
                        shape = shape,
                        padding = padding,
                        position = ContentPosition.Trailing,
                        checked = autoCheck,
                        onCheckedChange = { enabled ->
                            viewModel.setUpdateAutoCheck(enabled)
                            if (enabled) notificationPermissionRequest()
                        },
                        headlineContent = textContent(R.string.update_auto_check),
                        supportingContent = textContent(R.string.update_auto_check_explainer),
                    )
                }

                item(key = R.string.update_beta_channel) { padding, shape ->
                    AnimatedVisibility(
                        visible = autoCheck,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        SwitchListItem(
                            enabled = EnabledContent.all,
                            shape = shape,
                            padding = padding,
                            position = ContentPosition.Trailing,
                            checked = betaChannel,
                            onCheckedChange = viewModel::setUpdateBetaChannel,
                            headlineContent = textContent(R.string.update_beta_channel),
                            supportingContent = textContent(R.string.update_beta_channel_explainer),
                        )
                    }
                }

                item(key = R.string.update_last_checked) { padding, shape ->
                    val formatted = remember(lastChecked, lastCheckedNow) {
                        if (lastChecked <= 0L) {
                            null
                        } else {
                            formatLastCheckedText(context, lastChecked, lastCheckedNow)
                        }
                    }

                    DefaultTwoLineIconClickableShapeListItem(
                        shape = shape,
                        padding = padding,
                        headlineContent = textContent(R.string.update_last_checked),
                        supportingContent = if (formatted != null) {
                            textContent(R.string.update_last_checked_value, formatted)
                        } else {
                            textContent(R.string.update_last_checked_never)
                        },
                        icon = Icons.Outlined.Schedule.iconPainter,
                        onClick = { }
                    )
                }
            }
        }

        divider(id = R.string.build_info)

        item(key = R.string.app_name, contentType = ContentType.SingleGroupItem) {
            DefaultTwoLineIconClickableShapeListItem(
                headlineContent = textContent(R.string.version),
                supportingContent = buildAnnotatedTextContent {
                    appendBuildInfo(R.string.built_at, viewModel.infoService.buildInfo.builtAt)
                    appendBuildInfo(R.string.version_name, viewModel.infoService.buildInfo.versionName)
                    appendBuildInfo(
                        R.string.flavor,
                        viewModel.infoService.buildInfo.flavor,
                        viewModel.infoService.buildInfo.workflowId != null
                    )

                    if (viewModel.infoService.buildInfo.workflowId != null) {
                        appendBuildInfo(id = R.string.github_workflow_run_id,
                            viewModel.infoService.buildInfo.workflowId!!, false)
                    }
                },
                icon = Icons.Outlined.Build.iconPainter,
                onClick = {
//                    state.open("")

                    if (devClicks == 0) {
                        interaction.copy(viewModel.getBuildInfo(), FeedbackType.LongPress)
                    }

//                    if (devClicks == 7 && !viewModel.devModeEnabled()) {
//                        viewModel.devModeEnabled(true)
//                        coroutineScope.launch {
//                            context.showToast(R.string.dev_mode_enabled, Toast.LENGTH_SHORT)
//                        }
//                    }

                    devClicks++
                }
            )
        }

        divider(id = R.string.settings_about__divider_external_versions)

        group(array = AboutSettingsRouteData.externalVersions) { data, padding, shape ->
            ExternalVersionListItem(
                shape = shape,
                padding = padding,
                data = data,
                timestamp = data.additional ?: 0L
            )
        }
    }
}

@Composable
private fun AnnotatedString.Builder.appendBuildInfo(
    @StringRes id: Int,
    parameter: String,
    newLine: Boolean = true,
): AnnotatedString.Builder {
    val info = buildAnnotatedString {
        fromStringRes(id, parameter)
        if (newLine) appendLine()
    }

    append(info)
    return this
}

private const val NOTIFICATION_PERMISSION_REQUEST = 7100

private fun formatLastCheckedText(
    context: android.content.Context,
    lastChecked: Long,
    now: Long,
): String {
    val timeFormat = AndroidDateFormat.getTimeFormat(context)
    val dateFormat = AndroidDateFormat.getMediumDateFormat(context)
    return when (val bucket = formatLastChecked(now, lastChecked)) {
        LastChecked.Never -> context.getString(R.string.update_last_checked_never)
        LastChecked.JustNow -> context.getString(R.string.update_last_checked_just_now)
        is LastChecked.MinutesAgo -> context.resources.getQuantityString(
            R.plurals.update_last_checked_minutes,
            bucket.minutes,
            bucket.minutes,
        )
        is LastChecked.Today -> context.getString(
            R.string.update_last_checked_today,
            timeFormat.format(Date(bucket.millis)),
        )
        is LastChecked.Yesterday -> context.getString(
            R.string.update_last_checked_yesterday,
            timeFormat.format(Date(bucket.millis)),
        )
        is LastChecked.Older -> context.getString(
            R.string.update_last_checked_older,
            dateFormat.format(Date(bucket.millis)),
            timeFormat.format(Date(bucket.millis)),
        )
    }
}

@Composable
private fun ExternalVersionListItem(shape: Shape, padding: PaddingValues, data: ListItemData<Long>, timestamp: Long) {
    val interaction = LocalHapticFeedbackInteraction.current

    val formatted = remember(timestamp) {
        timestamp.unixMillisUtc.format(ISO8601DateTimeFormatter.FriendlyFormat)
    }

    DefaultTwoLineIconClickableShapeListItem(
        shape = shape,
        padding = padding,
        headlineContent = data.headlineContent,
        supportingContent = annotatedStringResource(R.string.last_updated, formatted),
        icon = data.icon,
        onClick = {
            interaction.copy(formatted, FeedbackType.LongPress)
        }
    )
}
