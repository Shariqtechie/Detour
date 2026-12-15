package fe.linksheet.composable.page.settings.apps.domainrules

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation.NavBackStackEntry
import app.linksheet.feature.app.applist.AppListModel
import app.linksheet.feature.app.core.IAppInfo
import app.linksheet.feature.app.ui.AppListPage
import app.linksheet.feature.app.usecase.BrowsersUseCase
import fe.android.compose.text.ComposableTextContent.Companion.content
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.composekit.component.list.item.ContentPosition
import fe.composekit.component.list.item.type.RadioButtonListItem
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
    // The mode comes from the navigation route: the fallback picker never depends on the add rule draft.
    val mode = remember(navEntry) {
        DomainRulesSettingsViewModel.PickerMode.fromArgument(navEntry.arguments?.getString("mode"))
    }
    val isFallbackBrowser = mode == DomainRulesSettingsViewModel.PickerMode.FallbackBrowser

    val draft = viewModel.draft.collectAsStateWithLifecycle().value
    val fallbackBrowser = viewModel.fallbackBrowser.collectAsStateWithLifecycle().value

    // The fallback is a browser, so it is picked from the browsers only and not from every app.
    val browsersUseCase: BrowsersUseCase = koinInject()
    val browserScope = rememberCoroutineScope()
    val browserAppListModel = remember {
        AppListModel<IAppInfo>(queryApps = browsersUseCase::queryBrowsers, scope = browserScope)
    }

    val appListModel = if (isFallbackBrowser) browserAppListModel else viewModel.appListModel

    // Every visit starts with a clean search so a previous filter never hides the apps.
    LaunchedEffect(mode) {
        appListModel.search(null)
    }

    AppListPage(
        titleContent = textContent(
            if (isFallbackBrowser) R.string.domain_rules_fallback_browser else R.string.domain_rules_choose_app
        ),
        appListModel = appListModel,
        onBackPressed = onBackPressed,
    ) { item, padding, shape ->
        RadioButtonListItem(
            shape = shape,
            padding = padding,
            selected = if (isFallbackBrowser) {
                fallbackBrowser == item.packageName
            } else {
                (draft as? DomainRuleDraft.Editing)?.packageName == item.packageName
            },
            onSelect = {
                if (isFallbackBrowser) {
                    viewModel.selectFallbackBrowser(item.packageName)
                } else {
                    viewModel.selectApp(item.packageName)
                }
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
