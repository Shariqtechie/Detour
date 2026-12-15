package fe.linksheet.composable.page.settings.apps.domainrules

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import app.linksheet.compose.page.SaneScaffoldSettingsPage
import app.linksheet.feature.app.applist.AppListModel
import app.linksheet.feature.app.core.IAppInfo
import app.linksheet.feature.app.ui.AppListPage
import app.linksheet.feature.app.usecase.BrowsersUseCase
import fe.android.compose.text.ComposableTextContent.Companion.content
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.composekit.component.list.item.ContentPosition
import fe.composekit.component.list.item.type.RadioButtonListItem
import fe.linksheet.BuildConfig
import fe.linksheet.R
import fe.linksheet.module.viewmodel.DomainRuleDraft
import fe.linksheet.module.viewmodel.DomainRulesSettingsViewModel
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun DomainRuleAppPickerRoute(
    onBackPressed: () -> Unit,
    viewModelStoreOwner: ViewModelStoreOwner,
    navEntry: NavBackStackEntry,
    viewModel: DomainRulesSettingsViewModel = koinViewModel(viewModelStoreOwner = viewModelStoreOwner),
) {
    // The mode comes from the navigation route: the picker never depends on the add rule draft.
    val mode = remember(navEntry) {
        DomainRulesSettingsViewModel.PickerMode.fromArgument(navEntry.arguments?.getString("mode"))
    }
    val isFallbackBrowser = mode == DomainRulesSettingsViewModel.PickerMode.FallbackBrowser
    val isTargetList = mode == DomainRulesSettingsViewModel.PickerMode.ExistingTarget

    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val fallbackBrowser by viewModel.fallbackBrowser.collectAsStateWithLifecycle()
    val targets by viewModel.targets.collectAsStateWithLifecycle()
    val creatingTargetPackageName by viewModel.creatingTargetPackageName.collectAsStateWithLifecycle()
    val awaitingTargetApp by viewModel.awaitingTargetApp.collectAsStateWithLifecycle()

    // The fallback is a browser, so it is picked from the browsers only and not from every app.
    val browsersUseCase: BrowsersUseCase = koinInject()
    val browserScope = rememberCoroutineScope()
    val browserAppListModel = remember {
        AppListModel<IAppInfo>(queryApps = browsersUseCase::queryBrowsers, scope = browserScope)
    }

    val appListModel = if (isFallbackBrowser) browserAppListModel else viewModel.appListModel

    // Every app-list visit starts with a clean search so a previous filter never hides the apps.
    LaunchedEffect(mode) {
        if (!isTargetList) {
            appListModel.search(null)
        }
    }

    if (isTargetList) {
        SaneScaffoldSettingsPage(
            headline = stringResource(id = R.string.domain_rules_choose_named_target),
            onBackPressed = onBackPressed,
        ) {
            group(size = if (targets.isEmpty()) 1 else targets.size) {
                if (targets.isEmpty()) {
                    item(key = "no_targets") { padding, _ ->
                        Text(
                            modifier = Modifier.padding(padding),
                            text = stringResource(id = R.string.domain_rules_target_none),
                        )
                    }
                } else {
                    targets.forEach { (target, appLabel) ->
                        item(key = target.id) { padding, shape ->
                            RadioButtonListItem(
                                shape = shape,
                                padding = padding,
                                selected = (draft as? DomainRuleDraft.Editing)?.targetId == target.id,
                                onSelect = {
                                    viewModel.selectExistingTarget(target.id)
                                    onBackPressed()
                                },
                                position = ContentPosition.Trailing,
                                headlineContent = content {
                                    Text(text = target.label, overflow = TextOverflow.Ellipsis, maxLines = 1)
                                },
                                supportingContent = content {
                                    Text(
                                        text = appLabel ?: target.packageName,
                                        overflow = TextOverflow.Ellipsis,
                                        maxLines = 1,
                                    )
                                },
                                otherContent = null,
                            )
                        }
                    }
                }
            }
        }
        return
    }

    // Detour itself must never be a rule target or source: that would be a self-target loop.
    val appItemsTransform: (List<IAppInfo>) -> List<IAppInfo> = { apps ->
        if (isFallbackBrowser) {
            apps
        } else {
            apps.filter { it.packageName != BuildConfig.APPLICATION_ID }
        }
    }

    val title = when {
        isFallbackBrowser -> R.string.domain_rules_fallback_browser
        awaitingTargetApp -> R.string.domain_rules_target_dialog_title
        mode == DomainRulesSettingsViewModel.PickerMode.Source -> R.string.domain_rules_source_app
        else -> R.string.domain_rules_choose_app
    }

    AppListPage(
        titleContent = textContent(title),
        appListModel = appListModel,
        onBackPressed = onBackPressed,
        itemsTransform = appItemsTransform,
    ) { item, padding, shape ->
        RadioButtonListItem(
            shape = shape,
            padding = padding,
            selected = when (mode) {
                DomainRulesSettingsViewModel.PickerMode.FallbackBrowser -> fallbackBrowser == item.packageName
                DomainRulesSettingsViewModel.PickerMode.Source ->
                    (draft as? DomainRuleDraft.Editing)?.sourcePackage == item.packageName
                DomainRulesSettingsViewModel.PickerMode.TargetApp -> if (awaitingTargetApp) {
                    creatingTargetPackageName == item.packageName
                } else {
                    (draft as? DomainRuleDraft.Editing)?.packageName == item.packageName
                }
                DomainRulesSettingsViewModel.PickerMode.ExistingTarget -> false
            },
            onSelect = {
                viewModel.select(mode, item.packageName)
                onBackPressed()
            },
            position = ContentPosition.Trailing,
            headlineContent = content {
                Text(text = item.label, overflow = TextOverflow.Ellipsis, maxLines = 1)
            },
            supportingContent = content {
                Text(text = item.packageName, overflow = TextOverflow.Ellipsis, maxLines = 1)
            },
            otherContent = null,
        )
    }
}
