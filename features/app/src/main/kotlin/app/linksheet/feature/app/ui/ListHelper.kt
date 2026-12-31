package app.linksheet.feature.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.linksheet.compose.extension.listHelper
import app.linksheet.compose.util.ListState
import app.linksheet.feature.app.R
import app.linksheet.feature.app.core.IAppInfo
import fe.composekit.layout.column.SaneLazyListScope

fun <T : IAppInfo> SaneLazyListScope.appList(
    listState: ListState,
    list: List<T>?,
    listKey: (T) -> Any,
    noItems: Int? = null,
    notFound: Int? = null,
    content: @Composable LazyItemScope.(T, PaddingValues, Shape) -> Unit,
) {
    listHelper(
        noItems = noItems ?: R.string.no_apps_found,
        notFound = notFound ?: R.string.no_such_app_found,
        listState = listState,
        list = list,
        listKey = listKey,
        loaderEnabled = false,
        content = content
    )

    when (listState) {
        ListState.NoItems -> noItems?.let { text ->
            item(key = "empty") { EmptyAppListText(text) }
        }
        ListState.NoResult -> notFound?.let { text ->
            item(key = "no_result") { EmptyAppListText(text) }
        }
        else -> Unit
    }
}

@Composable
private fun EmptyAppListText(text: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
