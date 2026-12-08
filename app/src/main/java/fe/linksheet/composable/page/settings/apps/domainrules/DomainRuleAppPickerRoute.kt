package fe.linksheet.composable.page.settings.apps.domainrules

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.ViewModelStoreOwner
import app.linksheet.feature.app.ui.AppListPage
import fe.android.compose.text.ComposableTextContent.Companion.content
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.composekit.component.list.item.ContentPosition
import fe.composekit.component.list.item.type.RadioButtonListItem
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fe.linksheet.R
import fe.linksheet.module.viewmodel.DomainRuleDraft
import fe.linksheet.module.viewmodel.DomainRulesSettingsViewModel
import org.koin.androidx.compose.koinViewModel

@Composable
fun DomainRuleAppPickerRoute(
    onBackPressed: () -> Unit,
    viewModelStoreOwner: ViewModelStoreOwner,
    viewModel: DomainRulesSettingsViewModel = koinViewModel(viewModelStoreOwner = viewModelStoreOwner),
) {
    val draft = viewModel.draft.collectAsStateWithLifecycle().value

    // Every visit starts with a clean search so a previous filter never hides the apps.
    LaunchedEffect(Unit) {
        viewModel.appListModel.search(null)
    }

    AppListPage(
        titleContent = textContent(R.string.domain_rules_choose_app),
        appListModel = viewModel.appListModel,
        onBackPressed = onBackPressed,
    ) { item, padding, shape ->
        RadioButtonListItem(
            shape = shape,
            padding = padding,
            selected = (draft as? DomainRuleDraft.Editing)?.packageName == item.packageName,
            onSelect = {
                viewModel.selectApp(item.packageName)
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
