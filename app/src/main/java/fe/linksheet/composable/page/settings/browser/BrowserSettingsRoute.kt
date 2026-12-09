package fe.linksheet.composable.page.settings.browser

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import app.linksheet.compose.list.item.PreferenceSwitchListItem
import app.linksheet.compose.page.SaneScaffoldSettingsPage
import fe.android.compose.icon.iconPainter
import fe.android.compose.text.DefaultContent.Companion.text
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.composekit.component.list.item.default.DefaultTwoLineIconClickableShapeListItem
import fe.composekit.preference.collectAsStateWithLifecycle
import fe.composekit.route.Route
import fe.linksheet.R
import fe.linksheet.navigation.DefaultBrowserSettingsRoute
import fe.linksheet.navigation.PreferredBrowserSettingsRoute
import fe.linksheet.navigation.inAppBrowserSettingsRoute
import fe.linksheet.module.viewmodel.BrowserSettingsViewModel
import org.koin.androidx.compose.koinViewModel
import app.linksheet.compose.R as CommonR

@Composable
fun BrowserSettingsRoute(
    onBackPressed: () -> Unit,
    navigate: (String) -> Unit,
    navigateNew: (Route) -> Unit,
    viewModel: BrowserSettingsViewModel = koinViewModel(),
) {
    SaneScaffoldSettingsPage(headline = stringResource(id = R.string.app_browsers), onBackPressed = onBackPressed) {
        group(size = 3) {
            item(key = R.string.browser_mode) { padding, shape ->
                DefaultTwoLineIconClickableShapeListItem(
                    headlineContent = textContent(R.string.browser_mode),
                    supportingContent = textContent(R.string.browser_mode_subtitle),
                    icon = Icons.Outlined.OpenInBrowser.iconPainter,
                    shape = shape,
                    padding = padding,
                    onClick = { navigateNew(PreferredBrowserSettingsRoute) }
                )
            }

            item(key = R.string.in_app_browser) { padding, shape ->
                DefaultTwoLineIconClickableShapeListItem(
                    headlineContent = textContent(R.string.in_app_browser),
                    supportingContent = textContent(R.string.in_app_browser_subtitle),
                    icon = Icons.AutoMirrored.Outlined.OpenInNew.iconPainter,
                    shape = shape,
                    padding = padding,
                    onClick = { navigate(inAppBrowserSettingsRoute) }
                )
            }

            item(key = R.string.hide_from_browser_chooser) { padding, shape ->
                PreferenceSwitchListItem(
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.hideFromBrowserChooser,
                    headlineContent = textContent(R.string.hide_from_browser_chooser),
                    supportingContent = textContent(R.string.hide_from_browser_chooser_explainer),
                )
            }
        }

        divider(id = CommonR.string.options)

        group(size = 2) {
            item(key = R.string.bypass_sheet_for_default_browser) { padding, shape ->
                PreferenceSwitchListItem(
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.bypassSheetForDefaultBrowser,
                    headlineContent = textContent(R.string.bypass_sheet_for_default_browser),
                    supportingContent = textContent(R.string.bypass_sheet_for_default_browser_explainer),
                )
            }

            item(key = R.string.unruled_default_browser) { padding, shape ->
                val bypassEnabled by viewModel.bypassSheetForDefaultBrowser.collectAsStateWithLifecycle()
                val selectedBrowser by viewModel.unruledDefaultBrowserPackage.collectAsStateWithLifecycle()
                val selectedAppInfo = remember(selectedBrowser) { viewModel.getAppInfo(selectedBrowser) }

                DefaultTwoLineIconClickableShapeListItem(
                    enabled = bypassEnabled,
                    shape = shape,
                    padding = padding,
                    headlineContent = textContent(R.string.unruled_default_browser),
                    supportingContent = selectedAppInfo?.let { text(it.appInfo.label) }
                        ?: textContent(R.string.unruled_default_browser_none),
                    icon = selectedAppInfo?.appInfo?.icon
                        ?: Icons.Outlined.OpenInBrowser.iconPainter,
                    onClick = { if (bypassEnabled) navigateNew(DefaultBrowserSettingsRoute) }
                )
            }
        }
    }
}
