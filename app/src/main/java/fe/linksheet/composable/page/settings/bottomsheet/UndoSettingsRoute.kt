package fe.linksheet.composable.page.settings.bottomsheet

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.linksheet.compose.list.item.PreferenceSwitchListItem
import app.linksheet.compose.page.SaneScaffoldSettingsPage
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.linksheet.R
import fe.linksheet.module.viewmodel.UndoSettingsViewModel
import org.koin.androidx.compose.koinViewModel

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
            item(key = R.string.undo_clear_urls_title) { padding, shape ->
                PreferenceSwitchListItem(
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.undoClearUrls,
                    headlineContent = textContent(R.string.undo_clear_urls_title),
                    supportingContent = textContent(R.string.undo_clear_urls_explainer),
                )
            }
            item(key = R.string.undo_instagram_share_link_cleaner_title) { padding, shape ->
                PreferenceSwitchListItem(
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.undoInstagramShareLinkCleaner,
                    headlineContent = textContent(R.string.undo_instagram_share_link_cleaner_title),
                    supportingContent = textContent(R.string.undo_instagram_share_link_cleaner_explainer),
                )
            }
            item(key = R.string.undo_fastforward_rules_title) { padding, shape ->
                PreferenceSwitchListItem(
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.undoFastForward,
                    headlineContent = textContent(R.string.undo_fastforward_rules_title),
                    supportingContent = textContent(R.string.undo_fastforward_rules_explainer),
                )
            }
            item(key = R.string.undo_follow_redirects_title) { padding, shape ->
                PreferenceSwitchListItem(
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.undoFollowRedirects,
                    headlineContent = textContent(R.string.undo_follow_redirects_title),
                    supportingContent = textContent(R.string.undo_follow_redirects_explainer),
                )
            }
            item(key = R.string.undo_amp2html_title) { padding, shape ->
                PreferenceSwitchListItem(
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.undoAmp2Html,
                    headlineContent = textContent(R.string.undo_amp2html_title),
                    supportingContent = textContent(R.string.undo_amp2html_explainer),
                )
            }
            item(key = R.string.undo_resolve_embeds_title) { padding, shape ->
                PreferenceSwitchListItem(
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.undoResolveEmbeds,
                    headlineContent = textContent(R.string.undo_resolve_embeds_title),
                    supportingContent = textContent(R.string.undo_resolve_embeds_explainer),
                )
            }
            item(key = R.string.undo_libredirect_title) { padding, shape ->
                PreferenceSwitchListItem(
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.undoLibRedirect,
                    headlineContent = textContent(R.string.undo_libredirect_title),
                    supportingContent = textContent(R.string.undo_libredirect_explainer),
                )
            }
        }
    }
}
