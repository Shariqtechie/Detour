package fe.linksheet.module.preference.app

import app.linksheet.api.PreferenceRegistry
import app.linksheet.api.mapped
import app.linksheet.api.SensitivePreference
import fe.linksheet.module.resolver.InAppBrowserHandler
import fe.linksheet.module.resolver.browser.BrowserMode

class BrowserMode(registry: PreferenceRegistry) {
    val autoLaunchSingleBrowser = registry.boolean("auto_launch_single_browser")
    @SensitivePreference
    val selectedBrowser = registry.string("selected_browser")
    val browserMode = registry.mapped("browser_mode", BrowserMode.AlwaysAsk, BrowserMode)

    @SensitivePreference
    val selectedInAppBrowser = registry.string("selected_in_app_browser")
    val inAppBrowserMode = registry.mapped("in_app_browser_mode", BrowserMode.AlwaysAsk, BrowserMode)

    val unifiedPreferredBrowser = registry.boolean("unified_preferred_browser", true)

    // The browser that takes over when the app of a matching rule is gone or cannot open the link.
    // Not sensitive, so it is part of the backup.
    val routingFallbackBrowser = registry.string("routing_fallback_browser")

    // Opens links no rule applies to straight in the fallback browser instead of the app sheet.
    // Off by default and not sensitive, so it is part of the backup.
    val bypassSheetForUnruled = registry.boolean("bypass_sheet_for_unruled")

    val inAppBrowserSettings = registry.mapped(
        "in_app_browser_setting",
        InAppBrowserHandler.InAppBrowserMode.UseAppSettings,
        InAppBrowserHandler.InAppBrowserMode
    )
}
