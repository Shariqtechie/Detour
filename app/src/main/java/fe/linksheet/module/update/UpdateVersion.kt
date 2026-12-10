package fe.linksheet.module.update

const val VERSION_CODE_BASE_MULTIPLIER = 100000L
const val STABLE_VERSION_CODE_SUFFIX = 99999L

enum class UpdateChannel {
    STABLE,
    BETA,
}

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

    override fun toString(): String = "$major.$minor.$patch"
}

data class BetaMarker(
    val versionCode: Long,
    val versionName: String,
)

private val betaMarkerRegex =
    Regex("""<!--\s*detour:\s*versionCode=(\d+)\s+versionName=([^\s>]+)\s*-->""")

private val betaTagRegex = Regex("""^ci-(\d+)$""")

private val stableTagRegex = Regex("""^v(\d+)\.(\d+)\.(\d+)$""")

private val basedOnRegex = Regex("""(?m)^\s*Based on\s+v?(\d+\.\d+\.\d+)""")

/**
 * Parses a version of the form major.minor.patch. A leading "v" and any
 * "-suffix" or "+build" part are ignored, so "v0.1.0-beta" parses as 0.1.0.
 */
fun parseSemanticVersion(value: String?): SemanticVersion? {
    val core = value?.trim()
        ?.removePrefix("v")
        ?.removePrefix("V")
        ?.substringBefore('-')
        ?.substringBefore('+')
        ?: return null

    val parts = core.split('.')
    if (parts.size != 3) return null

    val major = parts[0].toIntOrNull() ?: return null
    val minor = parts[1].toIntOrNull() ?: return null
    val patch = parts[2].toIntOrNull() ?: return null
    if (major < 0 || minor < 0 || patch < 0) return null

    return SemanticVersion(major, minor, patch)
}

/** base(X.Y.Z) = X * 10000 + Y * 100 + Z */
fun baseVersionCode(version: SemanticVersion): Long {
    return version.major.toLong() * 10000L + version.minor.toLong() * 100L + version.patch.toLong()
}

/** Stable vX.Y.Z: versionCode = base(X.Y.Z) * 100000 + 99999 */
fun stableVersionCode(version: SemanticVersion): Long {
    return baseVersionCode(version) * VERSION_CODE_BASE_MULTIPLIER + STABLE_VERSION_CODE_SUFFIX
}

fun stableVersionCode(tag: String?): Long? {
    val version = parseStableTag(tag) ?: return null
    return stableVersionCode(version)
}

fun parseStableTag(tag: String?): SemanticVersion? {
    val match = stableTagRegex.matchEntire(tag?.trim() ?: return null) ?: return null
    val major = match.groupValues[1].toIntOrNull() ?: return null
    val minor = match.groupValues[2].toIntOrNull() ?: return null
    val patch = match.groupValues[3].toIntOrNull() ?: return null
    return SemanticVersion(major, minor, patch)
}

fun parseBetaTagRunNumber(tag: String?): Int? {
    val match = betaTagRegex.matchEntire(tag?.trim() ?: return null) ?: return null
    return match.groupValues[1].toIntOrNull()
}

/** Reads `<!-- detour: versionCode=<code> versionName=<name> -->` from the release body. */
fun parseBetaMarker(body: String?): BetaMarker? {
    if (body == null) return null
    val match = betaMarkerRegex.find(body) ?: return null
    val code = match.groupValues[1].toLongOrNull() ?: return null
    val name = match.groupValues[2].trim().takeIf { it.isNotEmpty() } ?: return null
    return BetaMarker(code, name)
}

/** Reads the first line `Based on X.Y.Z.` from a beta release body. */
fun parseBasedOnVersion(body: String?): SemanticVersion? {
    if (body == null) return null
    val match = basedOnRegex.find(body) ?: return null
    return parseSemanticVersion(match.groupValues[1])
}

/**
 * Beta ci-N: use the marker when present. Older betas had no marker, so fall
 * back to (base(lastStable) + 1) * 100000 + N.
 */
fun betaVersionCode(tag: String?, body: String?): Long? {
    parseBetaMarker(body)?.let { return it.versionCode }

    val runNumber = parseBetaTagRunNumber(tag) ?: return null
    val lastStable = parseBasedOnVersion(body) ?: return null
    return (baseVersionCode(lastStable) + 1L) * VERSION_CODE_BASE_MULTIPLIER + runNumber.toLong()
}

/** Version code derived from a release tag and body, or null when it cannot be computed. */
fun expectedVersionCode(tag: String?, body: String?): Long? {
    parseStableTag(tag)?.let { return stableVersionCode(it) }
    return betaVersionCode(tag, body)
}

fun expectedVersionName(tag: String?, body: String?): String? {
    parseBetaMarker(body)?.let { return it.versionName }

    parseStableTag(tag)?.let { return it.toString() }

    val runNumber = parseBetaTagRunNumber(tag) ?: return null
    val lastStable = parseBasedOnVersion(body) ?: return null
    return "${lastStable}-ci.$runNumber"
}

fun channelForTag(tag: String): UpdateChannel {
    return if (betaTagRegex.matches(tag.trim())) UpdateChannel.BETA else UpdateChannel.STABLE
}

/** An update is offered only when the release code is strictly bigger than the installed code. */
fun isUpdateOffered(installedVersionCode: Long, expectedVersionCode: Long?): Boolean {
    if (expectedVersionCode == null) return false
    return expectedVersionCode > installedVersionCode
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
