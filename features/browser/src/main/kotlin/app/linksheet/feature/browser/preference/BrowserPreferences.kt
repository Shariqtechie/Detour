package app.linksheet.feature.browser.preference

import app.linksheet.api.PreferenceRegistry
import fe.android.preference.helper.Preference

interface BrowserPreferences {
    val enable: Preference.Boolean
    val bypassSheetForDefaultBrowser: Preference.Boolean
    val unruledDefaultBrowserPackage: Preference.Nullable<String>
}

fun browserPreferences(registry: PreferenceRegistry): BrowserPreferences {
    return object : BrowserPreferences {
        override val enable = registry.boolean("enable_request_private_browsing_button", false)
        override val bypassSheetForDefaultBrowser = registry.boolean("bypass_sheet_for_default_browser", false)
        override val unruledDefaultBrowserPackage = registry.string("unruled_default_browser_package")
    }
}
