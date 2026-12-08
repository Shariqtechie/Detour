package app.linksheet.feature.browser.preference

import app.linksheet.api.PreferenceRegistry
import fe.android.preference.helper.Preference

interface BrowserPreferences {
    val enable: Preference.Boolean
    val enableFallbackBrowser: Preference.Boolean
    val fallbackBrowserPackage: Preference.Nullable<String>
}

fun browserPreferences(registry: PreferenceRegistry): BrowserPreferences {
    return object : BrowserPreferences {
        override val enable = registry.boolean("enable_request_private_browsing_button", false)
        override val enableFallbackBrowser = registry.boolean("enable_fallback_browser", false)
        override val fallbackBrowserPackage = registry.string("fallback_browser_package")
    }
}
