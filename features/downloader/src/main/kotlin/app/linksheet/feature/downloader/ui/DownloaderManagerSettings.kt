package app.linksheet.feature.downloader.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.linksheet.feature.app.ui.AppListPage
import app.linksheet.feature.downloader.R
import app.linksheet.feature.downloader.viewmodel.DownloaderManagerViewModel
import fe.android.compose.text.ComposableTextContent.Companion.content
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.composekit.component.list.item.ContentPosition
import fe.composekit.component.list.item.type.RadioButtonListItem
import fe.composekit.layout.column.SaneLazyListScope
import fe.composekit.preference.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

@Composable
fun DownloaderManagerSettings(
    onBackPressed: () -> Unit,
    viewModel: DownloaderManagerViewModel = koinViewModel(),
) {
    val selected by viewModel.selectedManager.collectAsStateWithLifecycle()

    AppListPage(
        titleContent = textContent(R.string.downloader_preferred_manager),
        appListModel = viewModel.appListModel,
        onBackPressed = onBackPressed,
        header = {
            noManagerItem(selected = selected == null) { viewModel.selectManager(null) }
        },
    ) { item, padding, shape ->
        RadioButtonListItem(
            shape = shape,
            padding = padding,
            selected = item.flatComponentName == selected || item.packageName == selected,
            onSelect = {
                viewModel.selectManager(item.flatComponentName)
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

private fun SaneLazyListScope.noManagerItem(selected: Boolean, onSelect: () -> Unit) {
    item(key = "no_manager") {
        Column {
            RadioButtonListItem(
                selected = selected,
                onSelect = onSelect,
                position = ContentPosition.Trailing,
                headlineContent = textContent(R.string.downloader_preferred_manager_none),
                supportingContent = textContent(R.string.downloader_preferred_manager_none_explainer),
                otherContent = null,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
