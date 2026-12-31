package app.linksheet.feature.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.linksheet.compose.util.listState
import app.linksheet.feature.app.applist.AppListModel
import app.linksheet.feature.app.core.IAppInfo
import fe.android.compose.text.TextContent
import fe.composekit.component.CommonDefaults
import fe.composekit.component.list.column.SaneLazyColumnLayout
import fe.composekit.component.page.SaneSettingsScaffold
import fe.composekit.layout.column.SaneLazyListScope
import my.nanihadesuka.compose.InternalLazyColumnScrollbar
import my.nanihadesuka.compose.ScrollbarSettings

@Composable
fun <T : IAppInfo> AppListPage(
    titleContent: TextContent,
    appListModel: AppListModel<T>,
    lazyListState:  LazyListState = rememberLazyListState(),
    refreshState: PullToRefreshState = rememberPullToRefreshState(),
    onBackPressed: () -> Unit,
    actions: @Composable (RowScope.() -> Unit) = {},
    additionalContent: @Composable () -> Unit = {},
    header: (SaneLazyListScope.() -> Unit)? = null,
    footer: (SaneLazyListScope.() -> Unit)? = null,
    itemsTransform: (List<T>) -> List<T> = { it },
    noItems: Int? = null,
    notFound: Int? = null,
    hideContentWhileLoading: Boolean = false,
    listItem: @Composable LazyItemScope.(T, PaddingValues, Shape) -> Unit
) {
    val appListState by appListModel.appsFiltered.collectAsStateWithLifecycle()
    val searchFilter by appListModel.searchQuery.collectAsStateWithLifecycle()

    val items = appListState?.apps?.let(itemsTransform)
    val listState = remember(items, searchFilter) {
        listState(list = items, filter = searchFilter)
    }
    val isRefreshing = appListState?.isLoading ?: true
    val hideContent = hideContentWhileLoading && items == null
    val showContent = !hideContent

    SaneSettingsScaffold(
        topBar = {
            AppFilterSearchTopAppBar(
                appListModel = appListModel,
                titleContent = titleContent,
                onBackPressed = onBackPressed,
                actions = actions
            )
        }
    ) { padding ->
        additionalContent()

        PullToRefreshBox(
            modifier = Modifier.padding(padding),
            isRefreshing = isRefreshing,
            onRefresh = appListModel::refresh,
            state = refreshState,
            indicator = {
                if (!hideContent) {
                    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                    PullToRefreshDefaults.LoadingIndicator(
                        state = refreshState,
                        isRefreshing = isRefreshing,
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                }
            }
        ) {
            if (hideContent) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            if (showContent) {
                SaneLazyColumnLayout(
                    state = lazyListState,
                    padding = CommonDefaults.EmptyPadding
                ) {
                    header?.invoke(this)
                    item(key = "0") {
                        // Works around odd re-order scroll behavior: https://issuetracker.google.com/issues/234223556
                    }
                    appList(
                        listState = listState,
                        list = items,
                        listKey = IAppInfo::uniqueKey,
                        noItems = noItems,
                        notFound = notFound,
                        content = listItem
                    )
                    footer?.invoke(this)
                }

                InternalLazyColumnScrollbar(
                    modifier = Modifier.padding(paddingValues = WindowInsets.navigationBars.asPaddingValues()),
                    state = lazyListState,
                    settings = ScrollbarSettings.Default.copy(
//                        alwaysShowScrollbar = true,
                        thumbSelectedColor = MaterialTheme.colorScheme.primary,
                        thumbUnselectedColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }
    }
}
