package fe.linksheet.module.preference.app

import app.linksheet.api.PreferenceRegistry

class PreferredApps(registry: PreferenceRegistry) {
    val matchSubdomains = registry.boolean("preferred_apps_match_subdomains", false)
}
