package fe.linksheet.module.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.URL
import java.security.MessageDigest

private const val LATEST_RELEASE_URL = "https://api.github.com/repos/Shariqtechie/Detour/releases/latest"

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
    val assets: List<UpdateAsset>,
)

enum class UpdateErrorKind {
    NETWORK,
    INVALID_RELEASE,
    INVALID_VERSION,
    NO_APK,
    DOWNLOAD_FAILED,
    SIZE_MISMATCH,
    DIGEST_MISMATCH,
}

class UpdateCheckException(val kind: UpdateErrorKind) : Exception()

class UpdateChecker(private val downloadDir: File) {

    suspend fun fetchLatest(versionName: String): UpdateRelease = withContext(Dispatchers.IO) {
        val body = request(LATEST_RELEASE_URL, versionName)

        try {
            parseRelease(JSONObject(body))
        } catch (e: JSONException) {
            throw UpdateCheckException(UpdateErrorKind.INVALID_RELEASE)
        }
    }

    suspend fun download(release: UpdateRelease, versionName: String): File = withContext(Dispatchers.IO) {
        val asset = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
            ?: throw UpdateCheckException(UpdateErrorKind.NO_APK)

        val url = try {
            URL(asset.downloadUrl)
        } catch (e: MalformedURLException) {
            throw UpdateCheckException(UpdateErrorKind.DOWNLOAD_FAILED)
        }

        if (!url.protocol.equals("https", ignoreCase = true) ||
            !url.host.equals("github.com", ignoreCase = true)
        ) {
            throw UpdateCheckException(UpdateErrorKind.DOWNLOAD_FAILED)
        }

        if (downloadDir.exists()) {
            downloadDir.listFiles()?.forEach { it.delete() }
        } else if (!downloadDir.mkdirs()) {
            throw UpdateCheckException(UpdateErrorKind.DOWNLOAD_FAILED)
        }

        val fileName = asset.name.substringAfterLast('/').ifBlank { "update.apk" }
        val file = File(downloadDir, fileName)
        val connection = url.openConnection() as HttpURLConnection

        try {
            connection.connectTimeout = 15000
            connection.readTimeout = 60000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("Accept", "application/octet-stream")
            connection.setRequestProperty("User-Agent", "Detour/$versionName")

            val code = connection.responseCode
            if (code !in 200..299) {
                throw UpdateCheckException(UpdateErrorKind.DOWNLOAD_FAILED)
            }

            connection.inputStream.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
        } catch (e: UpdateCheckException) {
            file.delete()
            throw e
        } catch (e: IOException) {
            file.delete()
            throw UpdateCheckException(UpdateErrorKind.DOWNLOAD_FAILED)
        } finally {
            connection.disconnect()
        }

        if (asset.size >= 0 && file.length() != asset.size) {
            file.delete()
            throw UpdateCheckException(UpdateErrorKind.SIZE_MISMATCH)
        }

        val digest = asset.digest
        if (digest != null && digest.startsWith("sha256:", ignoreCase = true)) {
            val expected = digest.substringAfter(':').trim()
            if (!sha256(file).equals(expected, ignoreCase = true)) {
                file.delete()
                throw UpdateCheckException(UpdateErrorKind.DIGEST_MISMATCH)
            }
        }

        file
    }

    private fun request(url: String, versionName: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection

        try {
            connection.connectTimeout = 15000
            connection.readTimeout = 30000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "Detour/$versionName")

            val code = connection.responseCode
            if (code !in 200..299) {
                throw UpdateCheckException(UpdateErrorKind.NETWORK)
            }

            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: UpdateCheckException) {
            throw e
        } catch (e: IOException) {
            throw UpdateCheckException(UpdateErrorKind.NETWORK)
        } finally {
            connection.disconnect()
        }
    }

    private fun parseRelease(json: JSONObject): UpdateRelease {
        val tagName = json.optString("tag_name").takeIf { it.isNotBlank() }
            ?: throw UpdateCheckException(UpdateErrorKind.INVALID_RELEASE)
        val htmlUrl = json.optString("html_url").takeIf { it.isNotBlank() }
            ?: throw UpdateCheckException(UpdateErrorKind.INVALID_RELEASE)

        val assetsJson = json.optJSONArray("assets") ?: JSONArray()
        val assets = ArrayList<UpdateAsset>(assetsJson.length())
        for (index in 0 until assetsJson.length()) {
            val asset = assetsJson.optJSONObject(index) ?: continue
            val name = asset.optString("name")
            val downloadUrl = asset.optString("browser_download_url")
            if (name.isBlank() || downloadUrl.isBlank()) continue

            assets.add(
                UpdateAsset(
                    name = name,
                    size = asset.optLong("size", -1L),
                    downloadUrl = downloadUrl,
                    digest = asset.stringOrNull("digest"),
                )
            )
        }

        return UpdateRelease(
            tagName = tagName,
            name = json.stringOrNull("name"),
            body = json.stringOrNull("body"),
            htmlUrl = htmlUrl,
            publishedAt = json.stringOrNull("published_at"),
            assets = assets,
        )
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }

        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }
}

private fun JSONObject.stringOrNull(key: String): String? {
    if (!has(key) || isNull(key)) return null
    return optString(key).takeIf { it.isNotBlank() }
}
