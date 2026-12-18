package fe.linksheet.composable.page.settings.bottomsheet

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.linksheet.compose.list.item.PreferenceSwitchListItem
import app.linksheet.compose.page.SaneScaffoldSettingsPage
import fe.android.compose.text.AnnotatedStringResourceContent.Companion.annotatedStringResource
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.linksheet.R
import fe.linksheet.module.viewmodel.UndoSettingsViewModel
import org.koin.androidx.compose.koinViewModel
import app.linksheet.feature.clearurls.R as ClearURLsR
import app.linksheet.feature.libredirect.R as LibRedirectR

@Composable
fun UndoSettingsRoute(
    onBackPressed: () -> Unit,
    viewModel: UndoSettingsViewModel = koinViewModel(),
) {
    SaneScaffoldSettingsPage(
        headline = stringResource(id = R.string.undo_features_title),
        onBackPressed = onBackPressed,
    ) {
        group(size = 7) {
            item(key = ClearURLsR.string.use_clear_urls) { padding, shape ->
                PreferenceSwitchListItem(
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.undoClearUrls,
                    headlineContent = textContent(ClearURLsR.string.use_clear_urls),
                    supportingContent = annotatedStringResource(ClearURLsR.string.use_clear_urls_explainer),
                )
            }
            item(key = R.string.instagram_share_link_cleaner_title) { padding, shape ->
                PreferenceSwitchListItem(
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.undoInstagramShareLinkCleaner,
                    headlineContent = textContent(R.string.instagram_share_link_cleaner_title),
                    supportingContent = textContent(R.string.instagram_share_link_cleaner_explainer),
                )
            }
            item(key = R.string.fastfoward_rules) { padding, shape ->
                PreferenceSwitchListItem(
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.undoFastForward,
                    headlineContent = textContent(R.string.fastfoward_rules),
                    supportingContent = annotatedStringResource(R.string.fastfoward_rules_explainer),
                )
            }
            item(key = R.string.follow_redirects) { padding, shape ->
                PreferenceSwitchListItem(
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.undoFollowRedirects,
                    headlineContent = textContent(R.string.follow_redirects),
                    supportingContent = annotatedStringResource(R.string.follow_redirects_explainer),
                )
            }
            item(key = R.string.enable_amp2html) { padding, shape ->
                PreferenceSwitchListItem(
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.undoAmp2Html,
                    headlineContent = textContent(R.string.enable_amp2html),
                    supportingContent = annotatedStringResource(R.string.enable_amp2html_explainer),
                )
            }
            item(key = R.string.resolve_embeds) { padding, shape ->
                PreferenceSwitchListItem(
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.undoResolveEmbeds,
                    headlineContent = textContent(R.string.resolve_embeds),
                    supportingContent = textContent(R.string.resolve_embeds_explainer),
                )
            }
            item(key = LibRedirectR.string.enable_libredirect) { padding, shape ->
                PreferenceSwitchListItem(
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.undoLibRedirect,
                    headlineContent = textContent(LibRedirectR.string.enable_libredirect),
                    supportingContent = annotatedStringResource(LibRedirectR.string.enable_libredirect_explainer),
                )
            }
        }
    }
}
