package fe.linksheet.module.update

import java.io.File

data class UpdateAsset(
    val name: String,
    val size: Long,
    val downloadUrl: String,
    val digest: String?,
)

data class UpdateRelease(
    val tagName: String,
    val name: String?,
    val body: String?,
    val htmlUrl: String,
    val publishedAt: String?,
    val prerelease: Boolean,
    val assets: List<UpdateAsset>,
)

data class UpdateCandidate(
    val tagName: String,
    val name: String?,
    val body: String?,
    val htmlUrl: String,
    val publishedAt: String?,
    val prerelease: Boolean,
    val channel: UpdateChannel,
    val versionName: String,
    val expectedVersionCode: Long,
    val assets: List<UpdateAsset>,
) {
    fun assetFor(supportedAbis: List<String>): UpdateAsset? {
        return pickUpdateAsset(assets, tagName, supportedAbis)
    }
}

fun UpdateRelease.toCandidate(): UpdateCandidate? {
    val expectedCode = expectedVersionCode(tagName, body) ?: return null
    val versionName = expectedVersionName(tagName, body) ?: tagName
    return UpdateCandidate(
        tagName = tagName,
        name = name,
        body = body,
        htmlUrl = htmlUrl,
        publishedAt = publishedAt,
        prerelease = prerelease,
        channel = channelForTag(tagName),
        versionName = versionName,
        expectedVersionCode = expectedCode,
        assets = assets,
    )
}

/** Picks the highest expected version from a list of candidates, or null when none can be used. */
fun pickBestCandidate(candidates: List<UpdateCandidate>, installedVersionCode: Long): UpdateCandidate? {
    return candidates
        .filter { isUpdateOffered(installedVersionCode, it.expectedVersionCode) }
        .maxByOrNull { it.expectedVersionCode }
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val candidate: UpdateCandidate) : UpdateState
    data class Downloading(
        val candidate: UpdateCandidate,
        val progress: Float,
        val bytesDownloaded: Long,
        val totalBytes: Long,
    ) : UpdateState

    data class Verifying(val candidate: UpdateCandidate) : UpdateState
    data class ReadyToInstall(val candidate: UpdateCandidate, val file: File) : UpdateState
    data class NeedsPermission(val candidate: UpdateCandidate) : UpdateState
    data class Installing(
        val candidate: UpdateCandidate,
        val phase: InstallPhase = InstallPhase.Preparing,
        val progress: Float? = null,
    ) : UpdateState
    data object Done : UpdateState
    data class Failed(val message: String, val candidate: UpdateCandidate? = null) : UpdateState
}

enum class InstallPhase {
    Preparing,
    WaitingForConfirmation,
    Updating,
}

/** In-memory marker for an APK already size/digest/package/signer verified in this process. */
data class VerifiedDownload(
    val path: String,
    val size: Long,
    val lastModified: Long,
    val tagName: String,
    val versionCode: Long,
) {
    fun matches(file: File): Boolean {
        return file.absolutePath == path && file.length() == size && file.lastModified() == lastModified
    }
}
