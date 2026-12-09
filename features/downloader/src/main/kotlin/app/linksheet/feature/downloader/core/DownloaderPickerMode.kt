package app.linksheet.feature.downloader.core

import fe.android.preference.helper.OptionTypeMapper

/**
 * How the download manager picker should behave when a downloadable link is opened.
 */
sealed class DownloaderPickerMode(val name: String) {
    /** Show every detected download app in the picker. */
    data object AskAll : DownloaderPickerMode("ASK_ALL")

    /** Only show the apps the user explicitly selected. */
    data object ChosenOnly : DownloaderPickerMode("CHOSEN_ONLY")

    /** Launch the app the user picked as default without showing the picker. */
    data object AlwaysOne : DownloaderPickerMode("ALWAYS_ONE")

    companion object : OptionTypeMapper<DownloaderPickerMode, String>(
        key = { it.name },
        options = { arrayOf(AskAll, ChosenOnly, AlwaysOne) }
    )
}

/**
 * Decodes the delimited string used to store the set of chosen downloader packages.
 */
fun decodePackageSet(value: String?): Set<String> {
    return value
        ?.split(',', '\n')
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        ?.toSet()
        ?: emptySet()
}

/**
 * Encodes a set of packages for storage in a plain string preference.
 */
fun encodePackageSet(packages: Collection<String>): String {
    return packages
        .asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSortedSet()
        .joinToString(",")
}
