package app.linksheet.feature.clearurls.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import app.linksheet.compose.list.item.PreferenceSwitchListItem
import app.linksheet.compose.page.SaneScaffoldSettingsPage
import app.linksheet.feature.clearurls.R
import app.linksheet.feature.clearurls.viewmodel.ClearURLsSettingsViewModel
import fe.android.compose.text.AnnotatedStringResourceContent.Companion.annotatedStringResource
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.composekit.component.list.item.toEnabledContentSet
import fe.composekit.preference.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import app.linksheet.compose.R as CommonR

@Composable
internal fun ClearURLsSettings(
    onBackPressed: () -> Unit,
    viewModel: ClearURLsSettingsViewModel = koinViewModel(),
) {
    val useClearUrls by viewModel.useClearUrls.collectAsStateWithLifecycle()
    val contentSet = remember(useClearUrls) { useClearUrls.toEnabledContentSet() }

    SaneScaffoldSettingsPage(
        headline = stringResource(id = R.string.clear_urls_version),
        onBackPressed = onBackPressed,
    ) {
        group(size = 1) {
            item(key = R.string.use_clear_urls) { padding, shape ->
                PreferenceSwitchListItem(
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.useClearUrls,
                    headlineContent = textContent(R.string.use_clear_urls),
                    supportingContent = annotatedStringResource(R.string.use_clear_urls_explainer),
                )
            }
        }

        divider(id = CommonR.string.options, key = "divider|options")
        group(size = 1) {
            item(key = R.string.instagram_share_link_cleaner_title) { padding, shape ->
                PreferenceSwitchListItem(
                    enabled = contentSet,
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.instagramShareLinkCleaner,
                    headlineContent = textContent(R.string.instagram_share_link_cleaner_title),
                    supportingContent = textContent(R.string.instagram_share_link_cleaner_explainer),
                )
            }
        }
    }
}
