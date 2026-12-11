package fe.linksheet.module.update

import org.json.JSONArray
import org.json.JSONObject

object UpdateCandidateJson {
    fun encode(candidate: UpdateCandidate): String {
        val assets = JSONArray()
        candidate.assets.forEach { asset ->
            assets.put(
                JSONObject()
                    .put("name", asset.name)
                    .put("size", asset.size)
                    .put("download_url", asset.downloadUrl)
                    .put("digest", asset.digest)
            )
        }

        return JSONObject()
            .put("tag_name", candidate.tagName)
            .put("name", candidate.name)
            .put("body", candidate.body)
            .put("html_url", candidate.htmlUrl)
            .put("published_at", candidate.publishedAt)
            .put("prerelease", candidate.prerelease)
            .put("channel", candidate.channel.name)
            .put("version_name", candidate.versionName)
            .put("expected_version_code", candidate.expectedVersionCode)
            .put("assets", assets)
            .toString()
    }

    fun decode(value: String?): UpdateCandidate? {
        if (value.isNullOrBlank()) return null

        return try {
            val json = JSONObject(value)
            val assetsJson = json.optJSONArray("assets") ?: JSONArray()
            val assets = ArrayList<UpdateAsset>(assetsJson.length())
            for (index in 0 until assetsJson.length()) {
                val asset = assetsJson.optJSONObject(index) ?: continue
                val name = asset.optString("name")
                val url = asset.optString("download_url")
                if (name.isBlank() || url.isBlank()) continue
                assets.add(
                    UpdateAsset(
                        name = name,
                        size = asset.optLong("size", -1L),
                        downloadUrl = url,
                        digest = asset.optString("digest").takeIf { it.isNotBlank() },
                    )
                )
            }

            UpdateCandidate(
                tagName = json.getString("tag_name"),
                name = json.optString("name").takeIf { it.isNotBlank() },
                body = json.optString("body").takeIf { it.isNotBlank() },
                htmlUrl = json.getString("html_url"),
                publishedAt = json.optString("published_at").takeIf { it.isNotBlank() },
                prerelease = json.optBoolean("prerelease", false),
                channel = runCatching { UpdateChannel.valueOf(json.getString("channel")) }
                    .getOrDefault(UpdateChannel.STABLE),
                versionName = json.getString("version_name"),
                expectedVersionCode = json.getLong("expected_version_code"),
                assets = assets,
            )
        } catch (e: Throwable) {
            android.util.Log.d("UpdateCandidateJson", "discarding stored candidate: ${e.javaClass.name}: ${e.message}")
            null
        }
    }
}
