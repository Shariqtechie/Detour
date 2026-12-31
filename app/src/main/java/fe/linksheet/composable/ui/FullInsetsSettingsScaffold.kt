package fe.linksheet.composable.ui

import androidx.compose.runtime.Composable
import app.linksheet.compose.insets.rememberSafeContentWindowInsets
import fe.composekit.component.list.column.SaneLazyColumnLayout
import fe.composekit.component.page.SaneScaffoldSettingsPageOverride
import fe.composekit.component.page.SaneScaffoldSettingsPageOverrideScope
import fe.composekit.component.page.SaneSettingsScaffold

/**
 * Settings scaffold that keeps its content and floating button above the navigation bar.
 *
 * The default composekit scaffold removes the navigation bar from the content insets, so the
 * last list items are drawn under the transparent navigation bar. This override uses the full
 * content insets, so the list ends above the navigation bar and the floating button sits on
 * top of it.
 */
internal object FullInsetsSettingsScaffold : SaneScaffoldSettingsPageOverride {
    @Composable
    override fun SaneScaffoldSettingsPageOverrideScope.SaneScaffoldSettingsPage() {
        SaneSettingsScaffold(
            modifier = modifier,
            topBar = topBar,
            floatingActionButton = floatingActionButton,
            floatingActionButtonPosition = floatingActionButtonPosition,
            contentWindowInsets = rememberSafeContentWindowInsets(),
        ) { padding ->
            SaneLazyColumnLayout(
                state = state,
                padding = padding,
                contentPadding = contentPadding,
                verticalArrangement = verticalArrangement,
                content = content,
            )
        }
    }
}
