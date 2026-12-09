package fe.linksheet.composable.page.settings.browser

import android.content.ComponentName
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.text.style.TextOverflow
import app.linksheet.feature.app.ui.AppInfoIcon
import app.linksheet.feature.app.ui.AppListPage
import fe.android.compose.text.ComposableTextContent.Companion.content
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.composekit.component.list.item.ContentPosition
import fe.composekit.component.list.item.type.RadioButtonListItem
import fe.composekit.preference.collectAsStateWithLifecycle
import fe.linksheet.R
import fe.linksheet.module.viewmodel.BrowserSettingsViewModel
import org.koin.androidx.compose.koinViewModel

@Composable
fun DefaultBrowserSettingsRoute(
    onBackPressed: () -> Unit,
    viewModel: BrowserSettingsViewModel = koinViewModel(),
) {
    val selectedBrowser by viewModel.unruledDefaultBrowserPackage.collectAsStateWithLifecycle()
    val selectedCmp = remember(selectedBrowser) {
        selectedBrowser?.let { ComponentName.unflattenFromString(it) }
    }

    AppListPage(
        titleContent = textContent(R.string.unruled_default_browser_chooser_title),
        appListModel = viewModel.appListModel,
        onBackPressed = onBackPressed
    ) { item, padding, shape ->
        val selected = remember(selectedCmp, item) {
            (selectedCmp != null && selectedCmp == item.componentName) || (selectedBrowser == item.packageName)
        }
        RadioButtonListItem(
            selected = selected,
            onSelect = {
                viewModel.selectDefaultBrowser(item)
            },
            padding = padding,
            shape = shape,
            position = ContentPosition.Trailing,
            headlineContent = content {
                Text(text = item.label, overflow = TextOverflow.Ellipsis, maxLines = 1)
            },
            supportingContent = content {
                Text(
                    text = item.packageName,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1
                )
            },
            otherContent = {
                AppInfoIcon(appInfo = item)
            }
        )
    }
}
