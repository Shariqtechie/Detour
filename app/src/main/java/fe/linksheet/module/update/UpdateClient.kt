package fe.linksheet.module.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

const val STABLE_RELEASES_URL = "https://api.github.com/repos/Shariqtechie/Detour/releases/latest"
const val BETA_RELEASES_URL = "https://api.github.com/repos/Shariqtechie/Detour/releases?per_page=10"

private const val CONNECT_TIMEOUT_MS = 15_000
private const val READ_TIMEOUT_MS = 20_000

class UpdateNetworkException(cause: Throwable? = null) : Exception(cause)

class UpdateRateLimitException(val retryAtMillis: Long?) : Exception()

class UpdateResponseException : Exception()

data class ReleasesResponse(
    val notModified: Boolean,
    val etag: String?,
    val releases: List<UpdateRelease>,
)

class UpdateClient {

    suspend fun fetchStable(versionName: String, etag: String?): ReleasesResponse = withContext(Dispatchers.IO) {
        val response = request(STABLE_RELEASES_URL, versionName, etag)
        if (response.notModified) {
            return@withContext ReleasesResponse(true, response.etag, emptyList())
        }
        if (response.body.isBlank()) {
            return@withContext ReleasesResponse(false, response.etag, emptyList())
        }

        val release = try {
            parseRelease(JSONObject(response.body))
        } catch (e: JSONException) {
            throw UpdateResponseException()
        }

        ReleasesResponse(false, response.etag, listOf(release))
    }

    suspend fun fetchBeta(versionName: String, etag: String?): ReleasesResponse = withContext(Dispatchers.IO) {
        val response = request(BETA_RELEASES_URL, versionName, etag)
        if (response.notModified) {
            return@withContext ReleasesResponse(true, response.etag, emptyList())
        }
        if (response.body.isBlank()) {
            return@withContext ReleasesResponse(false, response.etag, emptyList())
        }

        val array = try {
            JSONArray(response.body)
        } catch (e: JSONException) {
            throw UpdateResponseException()
        }

        val releases = ArrayList<UpdateRelease>(array.length())
        for (index in 0 until array.length()) {
            val json = array.optJSONObject(index) ?: continue
            if (!json.optBoolean("prerelease", false)) continue
            if (json.optBoolean("draft", false)) continue

            val tag = json.optString("tag_name").trim()
            if (!tag.matches(Regex("""^ci-\d+$"""))) continue

            try {
                releases.add(parseRelease(json))
            } catch (e: JSONException) {
                continue
            }
        }

        ReleasesResponse(false, response.etag, releases)
    }

    private fun request(url: String, versionName: String, etag: String?): RawResponse {
        val connection = try {
            URL(url).openConnection() as HttpURLConnection
        } catch (e: IOException) {
            throw UpdateNetworkException(e)
        }

        try {
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "Detour/$versionName")
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            if (!etag.isNullOrBlank()) {
                connection.setRequestProperty("If-None-Match", etag)
            }

            val code = try {
                connection.responseCode
            } catch (e: IOException) {
                throw UpdateNetworkException(e)
            }

            when (code) {
                HttpURLConnection.HTTP_NOT_MODIFIED -> {
                    return RawResponse(notModified = true, etag = etag, body = "")
                }

                HttpURLConnection.HTTP_NOT_FOUND -> {
                    return RawResponse(notModified = false, etag = etag, body = "")
                }

                403, 429 -> {
                    throw UpdateRateLimitException(readRetryAt(connection))
                }

                in 200..299 -> {
                    val body = try {
                        connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    } catch (e: IOException) {
                        throw UpdateNetworkException(e)
                    }

                    return RawResponse(
                        notModified = false,
                        etag = connection.getHeaderField("ETag"),
                        body = body,
                    )
                }

                else -> throw UpdateNetworkException()
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun readRetryAt(connection: HttpURLConnection): Long? {
        val reset = connection.getHeaderField("x-ratelimit-reset")?.toLongOrNull()
        if (reset != null) return reset * 1000L

        val retryAfter = connection.getHeaderField("Retry-After")?.toLongOrNull()
        if (retryAfter != null) return System.currentTimeMillis() + retryAfter * 1000L

        return null
    }

    private fun parseRelease(json: JSONObject): UpdateRelease {
        val tagName = json.optString("tag_name").trim().takeIf { it.isNotEmpty() }
            ?: throw JSONException("missing tag_name")
        val htmlUrl = json.optString("html_url").trim().takeIf { it.isNotEmpty() }
            ?: throw JSONException("missing html_url")

        val assetsJson = json.optJSONArray("assets") ?: JSONArray()
        val assets = ArrayList<UpdateAsset>(assetsJson.length())
        for (index in 0 until assetsJson.length()) {
            val asset = assetsJson.optJSONObject(index) ?: continue
            val name = asset.optString("name").trim()
            val downloadUrl = asset.optString("browser_download_url").trim()
            if (name.isEmpty() || downloadUrl.isEmpty()) continue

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
            prerelease = json.optBoolean("prerelease", false),
            assets = assets,
        )
    }

    private data class RawResponse(
        val notModified: Boolean,
        val etag: String?,
        val body: String,
    )
}

private fun JSONObject.stringOrNull(key: String): String? {
    if (!has(key) || isNull(key)) return null
    return optString(key).takeIf { it.isNotBlank() }
}
