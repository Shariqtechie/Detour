package fe.linksheet.module.preference.app

import app.linksheet.api.PreferenceRegistry
import app.linksheet.api.mapped
import fe.android.preference.helper.Mapper
import fe.android.preference.helper.TypeMapper
import fe.android.preference.helper.Unmapper
import fe.linksheet.activity.bottomsheet.TapConfig

class BottomSheet(registry: PreferenceRegistry) {
    val usageStatsSorting = registry.boolean("usage_stats_sorting")
    val gridLayout = registry.boolean("grid_layout")
    val dontShowFilteredItem = registry.boolean("dont_show_filtered_item")
    val hideBottomSheetChoiceButtons = registry.boolean("hide_bottom_sheet_choice_buttons")
    val expandOnAppSelect = registry.boolean("expand_on_app_select", true)
    val bottomSheetNativeLabel = registry.boolean("bottom_sheet_native_label", true)
    val hideReferringApp = registry.boolean("hide_referrer_from_sheet")
    val showOpenWithHeader = registry.boolean("show_open_with_header", true)
    val closeOnBackPress = registry.boolean("close_sheet_on_back_press")
    val expandFully = registry.boolean("expand_fully")
    val hiddenPackages = registry.mapped(
        key = "hidden_apps",
        default = emptySet<String>(),
        mapper = HiddenAppsTypeMapper,
    )

    val openGraphPreview = OpenGraphPreview(registry)
    val tapConfig = TapConfig(registry)
    val actionBar = ActionBar(registry)
}

class OpenGraphPreview(registry: PreferenceRegistry) {
    val enable = registry.boolean("url_bar_preview")
    val skipBrowser = registry.boolean("url_bar_preview_skip_browser")
}

class TapConfig(registry: PreferenceRegistry) {
    val single = registry.mapped("tap_config_single", TapConfig.SelectItem, TapConfig)
    val double = registry.mapped("tap_config_double", TapConfig.OpenApp, TapConfig)
    val long = registry.mapped("tap_config_long", TapConfig.OpenSettings, TapConfig)
}

class ActionBar(registry: PreferenceRegistry) {
    val enable = registry.boolean("preview_url", true)
    val enableOpenExternallyButton = registry.boolean("enable_open_externally_button", false)
    val doubleTapUrl = registry.boolean("double_tap_url")
    val hideAfterCopying = registry.boolean("hide_after_copying", false)

    val showCopyLabel = registry.boolean("action_bar_label_copy", true)
    val showShareLabel = registry.boolean("action_bar_label_share", true)
    val showDownloadLabel = registry.boolean("action_bar_label_download", true)
    val showUndoLabel = registry.boolean("action_bar_label_undo", true)
    val showIgnoreLibRedirectLabel = registry.boolean("action_bar_label_ignore_libredirect", true)
    val showManualRedirectLabel = registry.boolean("action_bar_label_manual_redirect", true)
    val showOpenExternallyLabel = registry.boolean("action_bar_label_open_externally", true)
    val showProfileLabel = registry.boolean("action_bar_label_profile", true)
}

private object HiddenAppsTypeMapper : TypeMapper<Set<String>, String> {
    private const val Separator = "\n"

    override val map: Mapper<Set<String>, String> = { packages ->
        packages.joinToString(separator = Separator)
    }

    override val unmap: Unmapper<String, Set<String>> = { value ->
        value.split(Separator)
            .filter { it.isNotBlank() }
            .toSet()
    }
}
