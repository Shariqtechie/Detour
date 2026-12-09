package app.linksheet.feature.downloader.preference

import app.linksheet.api.PreferenceRegistry
import app.linksheet.api.mapped
import app.linksheet.feature.downloader.core.DownloaderMode
import app.linksheet.feature.downloader.core.DownloaderPickerMode
import fe.android.preference.helper.Preference

interface DownloaderPreferences {
    val enable: Preference.Boolean
    val mode: Preference.Mapped<DownloaderMode, String>
    val checkUrlMimeType: Preference.Boolean
    val requestTimeout: Preference.Int
    val preferredManager: Preference.Nullable<String>
    val hideAfterDownloading: Preference.Boolean
    val twoStagePicker: Preference.Boolean
    val pickerMode: Preference.Mapped<DownloaderPickerMode, String>
    val chosenDownloaders: Preference.Nullable<String>
    val defaultDownloaderPackage: Preference.Nullable<String>
}

fun downloaderPreferences(registry: PreferenceRegistry): DownloaderPreferences {
    return object : DownloaderPreferences {
        override val enable = registry.boolean("enable_downloader", false)
        override val mode = registry.mapped("downloader_mode", DownloaderMode.Auto, DownloaderMode)
        override val checkUrlMimeType = registry.boolean("downloaderCheckUrlMimeType", false)
        override val requestTimeout = registry.int("downloader_request_timeout", 15)
        override val preferredManager = registry.string("downloader_preferred_manager")
        override val hideAfterDownloading = registry.boolean("hide_after_downloading", true)
        override val twoStagePicker = registry.boolean("two_stage_downloader_picker", true)
        override val pickerMode = registry.mapped(
            "downloader_picker_mode",
            DownloaderPickerMode.AskAll,
            DownloaderPickerMode,
        )
        override val chosenDownloaders = registry.string("chosen_downloaders", "")
        override val defaultDownloaderPackage = registry.string("default_downloader_package")
    }
}
