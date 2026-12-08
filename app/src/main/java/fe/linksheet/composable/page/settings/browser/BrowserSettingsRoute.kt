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
import fe.linksheet.navigation.FallbackBrowserSettingsRoute
import fe.linksheet.navigation.PreferredBrowserSettingsRoute
import fe.linksheet.navigation.inAppBrowserSettingsRoute
import fe.linksheet.module.viewmodel.BrowserSettingsViewModel
import org.koin.androidx.compose.koinViewModel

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

        group(size = 2) {
            item(key = R.string.enable_fallback_browser) { padding, shape ->
                PreferenceSwitchListItem(
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.enableFallbackBrowser,
                    headlineContent = textContent(R.string.enable_fallback_browser),
                    supportingContent = textContent(R.string.enable_fallback_browser_explainer),
                )
            }

            item(key = R.string.fallback_browser) { padding, shape ->
                val selectedBrowser by viewModel.fallbackBrowserPackage.collectAsStateWithLifecycle()
                val appInfo = remember(selectedBrowser) { viewModel.getAppInfo(selectedBrowser) }

                DefaultTwoLineIconClickableShapeListItem(
                    headlineContent = textContent(R.string.fallback_browser),
                    supportingContent = appInfo?.let { text(it.appInfo.label) }
                        ?: textContent(R.string.fallback_browser_none),
                    icon = Icons.Outlined.OpenInBrowser.iconPainter,
                    shape = shape,
                    padding = padding,
                    onClick = { navigateNew(FallbackBrowserSettingsRoute) }
                )
            }
        }
    }
}
