package fe.linksheet.composable.page.settings.bottomsheet.hiddenapps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.linksheet.feature.app.ui.AppInfoIcon
import app.linksheet.feature.app.ui.AppListPage
import fe.android.compose.text.ComposableTextContent.Companion.content
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.composekit.component.list.item.ContentPosition
import fe.composekit.component.list.item.type.SwitchListItem
import fe.composekit.preference.collectAsStateWithLifecycle
import fe.linksheet.R
import fe.linksheet.module.viewmodel.HiddenAppsSettingsViewModel
import org.koin.androidx.compose.koinViewModel

@Composable
fun HiddenAppsSettingsRoute(
    onBackPressed: () -> Unit,
    viewModel: HiddenAppsSettingsViewModel = koinViewModel(),
) {
    val hiddenPackages by viewModel.hiddenPackages.collectAsStateWithLifecycle()
    val hiddenAtOpen = remember { hiddenPackages }
    var filter by remember { mutableStateOf(HiddenAppsFilter.All) }

    AppListPage(
        titleContent = textContent(R.string.hidden_apps_title),
        appListModel = viewModel.appListModel,
        onBackPressed = onBackPressed,
        header = {
            item(key = "hidden_apps_filters") {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HiddenAppsFilter.entries.forEach { entry ->
                        FilterChip(
                            selected = filter == entry,
                            onClick = { filter = entry },
                            label = { Text(text = stringResource(entry.labelRes)) },
                        )
                    }
                }
            }
        },
        itemsTransform = { apps ->
            hiddenAppsFirst(filterHiddenAppsByType(apps, filter), hiddenAtOpen)
        },
    ) { item, padding, shape ->
        SwitchListItem(
            shape = shape,
            padding = padding,
            checked = item.packageName in hiddenPackages,
            onCheckedChange = { hidden -> viewModel.save(item, hidden, hiddenPackages) },
            position = ContentPosition.Trailing,
            headlineContent = content {
                Text(text = item.label, overflow = TextOverflow.Ellipsis, maxLines = 1)
            },
            supportingContent = textContent(R.string.hidden_apps_hide_from_sheet),
            otherContent = {
                AppInfoIcon(appInfo = item)
            }
        )
    }
}
