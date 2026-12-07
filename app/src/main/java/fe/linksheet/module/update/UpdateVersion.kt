package fe.linksheet.module.update

data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<SemanticVersion> {
    override fun compareTo(other: SemanticVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        return patch.compareTo(other.patch)
    }
}

/**
 * Parses a version of the form major.minor.patch. A leading "v" and any
 * "-suffix" or "+build" part are ignored, so "v0.1.0-beta" parses as 0.1.0.
 */
fun parseSemanticVersion(value: String): SemanticVersion? {
    val core = value.trim()
        .removePrefix("v")
        .removePrefix("V")
        .substringBefore('-')
        .substringBefore('+')

    val parts = core.split('.')
    if (parts.size != 3) return null

    val major = parts[0].toIntOrNull() ?: return null
    val minor = parts[1].toIntOrNull() ?: return null
    val patch = parts[2].toIntOrNull() ?: return null
    if (major < 0 || minor < 0 || patch < 0) return null

    return SemanticVersion(major, minor, patch)
}

/**
 * Returns true if [latestTag] is newer than [installed], false if it is not,
 * and null if either version cannot be parsed.
 */
fun isNewerVersion(installed: String, latestTag: String): Boolean? {
    val installedVersion = parseSemanticVersion(installed) ?: return null
    val latestVersion = parseSemanticVersion(latestTag) ?: return null
    return latestVersion > installedVersion
}
