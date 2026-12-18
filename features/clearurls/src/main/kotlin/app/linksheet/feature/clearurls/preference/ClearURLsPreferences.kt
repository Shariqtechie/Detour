package app.linksheet.feature.clearurls.preference

import app.linksheet.api.PreferenceRegistry
import fe.android.preference.helper.Preference

interface ClearURLsPreferences {
    val useClearUrls: Preference.Boolean
    val instagramShareLinkCleaner: Preference.Boolean
}

fun clearURLsPreferences(registry: PreferenceRegistry): ClearURLsPreferences {
    return object : ClearURLsPreferences {
        override val useClearUrls = registry.boolean("use_clear_urls", true)
        override val instagramShareLinkCleaner = registry.boolean("instagram_share_link_cleaner", false)
    }
}
