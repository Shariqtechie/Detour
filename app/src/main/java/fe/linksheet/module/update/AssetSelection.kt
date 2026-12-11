package fe.linksheet.module.update

val UPDATE_ABI_ORDER = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")

const val UNIVERSAL_ABI = "universal"

fun updateAssetName(tag: String, abi: String): String = "detour-$abi-$tag.apk"

/**
 * Contract order: arm64-v8a, armeabi-v7a, x86_64, x86, then universal.
 * Only ABIs that the device supports and that have an asset are considered.
 */
fun pickUpdateAbi(supportedAbis: List<String>, availableAbis: Set<String>): String? {
    val supported = supportedAbis.toSet()
    return UPDATE_ABI_ORDER.firstOrNull { it in supported && it in availableAbis }
}

fun pickUpdateAsset(
    assets: List<UpdateAsset>,
    tag: String,
    supportedAbis: List<String>,
): UpdateAsset? {
    val byName = assets.associateBy { it.name }
    val availableAbis = UPDATE_ABI_ORDER
        .filter { updateAssetName(tag, it) in byName }
        .toSet()
    val abi = pickUpdateAbi(supportedAbis, availableAbis) ?: UNIVERSAL_ABI
    return byName[updateAssetName(tag, abi)]
}

/** Returns the lower-case hex part of a `sha256:<hex>` digest, or null when it is missing or malformed. */
fun parseSha256Digest(digest: String?): String? {
    val value = digest?.trim() ?: return null
    if (!value.startsWith("sha256:", ignoreCase = true)) return null

    val hex = value.substringAfter(':').trim()
    if (hex.length != 64) return null
    if (!hex.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null

    return hex.lowercase()
}
