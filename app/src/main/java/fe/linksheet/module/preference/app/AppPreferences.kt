@file:OptIn(UnsafePreferenceInteraction::class)

package fe.linksheet.module.preference.app


import app.linksheet.api.SensitivePreference
import app.linksheet.feature.analytics.preference.analyticsPreferences
import app.linksheet.feature.browser.preference.browserPreferences
import app.linksheet.feature.clearurls.preference.clearURLsPreferences
import app.linksheet.feature.downloader.preference.downloaderPreferences
import app.linksheet.feature.libredirect.preference.libRedirectPreferences
import app.linksheet.feature.profile.preference.profilePreferences
import app.linksheet.feature.remoteconfig.preference.remoteConfigPreferences
import app.linksheet.feature.shizuku.preference.shizukuPreferences
import app.linksheet.module.preference.app.PrivacyPreferences
import com.google.gson.JsonArray
import fe.android.preference.helper.UnsafePreferenceInteraction
import fe.gson.dsl.jsonObject
import fe.gson.util.jsonArrayItems
import fe.linksheet.module.preference.LinkSheetPreferenceDefinition
import java.util.*

object AppPreferences : LinkSheetPreferenceDefinition(
    "enable_copy_button",
    "single_tap",
    "enable_send_button",
    "show_new_bottom_sheet_banner",
    "show_dev_bottom_sheet_experiment_card",
    "amp2html_builtin_cache",
    "follow_redirects_builtin_cache",
    "use_text_share_copy_buttons",
    "telemetry_identity",
    "use_dev_bottom_sheet",
    "dev_bottom_sheet_experiment",
    "show_discord_banner",
    "donate_card_dismissed",
    "theme"
) {
    val alwaysShowPackageName = boolean("always_show_package_name")
    val clearUrls = clearURLsPreferences(registry)
    val useClearUrls = clearUrls.useClearUrls
    val undo = undoPreferences(registry)
    val showUndoButton = boolean("show_undo_button", false)
    val useFastForwardRules = boolean("fast_forward_rules")
    val requestTimeout = int("follow_redirects_timeout", 15)

    @SensitivePreference
    val useTimeMs = long("use_time", 0)

    val devModeEnabled = boolean("dev_mode_enabled")
    val hideFromBrowserChooser = boolean("hide_from_browser_chooser")
    val firstRun = boolean("first_run", true)

    val resolveEmbeds = boolean("resolve_embeds")

    val lastVersion = int("last_version", -1)

    val updateAutoCheck = boolean("update_auto_check", true)
    val updateBetaChannel = boolean("update_beta_channel")
    val updateLastCheck = long("update_last_check", 0L)
    val updateStableEtag = string("update_stable_etag")
    val updateBetaEtag = string("update_beta_etag")
    val updateStableCandidate = string("update_stable_candidate")
    val updateBetaCandidate = string("update_beta_candidate")
    val updateIgnoredVersionCode = long("update_ignored_version_code", 0L)
    val updateLastNotifiedVersionCode = long("update_last_notified_version_code", 0L)
    val updateNotificationPermissionAsked = boolean("update_notification_permission_asked", false)

    @SensitivePreference
    val installationId = string("installation_id") { UUID.randomUUID().toString() }

    // TODO: This should be moved to a proper implementation which uses a string set or something similar, but we don't have an API for that (yet)
    val lastVersions = string("last_versions_v0")
//    val lastVersionsV1 = jsonMapped<LastVersion?>("last_versions", null)

    val homeClipboardCard = boolean("home_clipboard_card", true)

    val browserMode = BrowserMode(registry)
    val bottomSheet = BottomSheet(registry)
    val domainRules = DomainRules(registry)
    val notifications = Notifications(registry)
    val amp2Html = Amp2Html(registry)
    val downloader = downloaderPreferences(registry)
    val followRedirects = FollowRedirects(registry)
    val themeV2 = ThemeV2(registry)

    val libRedirect = libRedirectPreferences(registry)
    val shizuku = shizukuPreferences(registry)
    val browser = browserPreferences(registry)
    val profileSwitcher = profilePreferences(registry)
    val analytics = analyticsPreferences(registry)
    val remoteConfig = remoteConfigPreferences(registry)
    val privacy = PrivacyPreferences(registry)

    init {
        migrate("theme") { repository ->
            if (!repository.hasStoredValue(themeV2.themeV2)) {
                val theme = repository.raw.unsafeGetInt("theme", 0)
                if (theme == 3) {
                    repository.put(themeV2.amoled, true)
                }
                val value = when(theme) {
                    0 -> fe.linksheet.composable.ui.ThemeV2.System
                    1 -> fe.linksheet.composable.ui.ThemeV2.Light
                    2, 3 -> fe.linksheet.composable.ui.ThemeV2.Dark
                    else -> null
                }
                if (value != null) {
                    repository.put(themeV2.themeV2, value)
                }
            }
        }
        requestTimeout.migrate { repository, i ->
            if(!repository.hasStoredValue(downloader.requestTimeout)) {
                repository.put(downloader.requestTimeout, i)
            }
        }

        finalize()
    }

    @SensitivePreference
    val sensitivePreferences = setOf(useTimeMs, analytics.telemetryIdentity, analytics.telemetryLevel, analytics.telemetryId)

    fun toJsonArray(preferences: Map<String, String?>): JsonArray {
        val objs = preferences.map { (key, value) ->
            jsonObject {
                "name" += key
                "value" += value
            }
        }

        return jsonArrayItems(objs)
    }
}


