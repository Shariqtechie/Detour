package fe.linksheet.module.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateVersionTest {

    private fun betaBody(lastStable: String, marker: String? = null): String {
        val base = "Beta build. May be unstable. Based on v$lastStable.\n\nChanges since v$lastStable:\n- something"
        return if (marker == null) base else "$base\n$marker"
    }

    @Test
    fun `contract example stable 0_2_0`() {
        assertEquals(20_099_999L, stableVersionCode("v0.2.0"))
        assertEquals("0.2.0", expectedVersionName("v0.2.0", null))
    }

    @Test
    fun `contract example beta ci-1 after 0_2_0 without marker`() {
        val body = betaBody("0.2.0")
        assertEquals(20_100_001L, betaVersionCode("ci-1", body))
        assertEquals("0.2.0-ci.1", expectedVersionName("ci-1", body))
    }

    @Test
    fun `contract example stable 0_2_1`() {
        assertEquals(20_199_999L, stableVersionCode("v0.2.1"))
    }

    @Test
    fun `contract example beta ci-2 after 0_2_1 without marker`() {
        val body = betaBody("0.2.1")
        assertEquals(20_200_002L, betaVersionCode("ci-2", body))
        assertEquals("0.2.1-ci.2", expectedVersionName("ci-2", body))
    }

    @Test
    fun `marker wins over computed beta code`() {
        val body = betaBody(
            "0.2.0",
            "<!-- detour: versionCode=20100042 versionName=0.2.0-ci.42 -->",
        )
        assertEquals(20_100_042L, expectedVersionCode("ci-42", body))
        assertEquals("0.2.0-ci.42", expectedVersionName("ci-42", body))
    }

    @Test
    fun `marker parse returns null when missing or malformed`() {
        assertNull(parseBetaMarker(null))
        assertNull(parseBetaMarker("no marker here"))
        assertNull(parseBetaMarker("<!-- detour: versionCode=abc versionName=x -->"))
    }

    @Test
    fun `beta without marker and without based on line is ignored`() {
        assertNull(expectedVersionCode("ci-3", "Some notes without a base version"))
    }

    @Test
    fun `based on parse reads the first matching line`() {
        val version = parseBasedOnVersion("Beta build. May be unstable. Based on v1.2.3.\nBased on v9.9.9.")
        assertEquals(SemanticVersion(1, 2, 3), version)
    }

    @Test
    fun `offer rules equal lower higher`() {
        assertFalse(isUpdateOffered(20_099_999L, 20_099_999L))
        assertFalse(isUpdateOffered(20_100_001L, 20_099_999L))
        assertTrue(isUpdateOffered(20_099_999L, 20_100_001L))
        assertFalse(isUpdateOffered(20_099_999L, null))
    }

    @Test
    fun `beta user gets the newest of stable and beta`() {
        val stable = UpdateCandidate(
            tagName = "v0.2.1",
            name = null,
            body = null,
            htmlUrl = "https://example/stable",
            publishedAt = null,
            prerelease = false,
            channel = UpdateChannel.STABLE,
            versionName = "0.2.1",
            expectedVersionCode = 20_199_999L,
            assets = emptyList(),
        )
        val beta = UpdateCandidate(
            tagName = "ci-2",
            name = null,
            body = betaBody("0.2.1"),
            htmlUrl = "https://example/beta",
            publishedAt = null,
            prerelease = true,
            channel = UpdateChannel.BETA,
            versionName = "0.2.1-ci.2",
            expectedVersionCode = 20_200_002L,
            assets = emptyList(),
        )

        val olderBeta = beta.copy(
            tagName = "ci-1",
            versionName = "0.1.0-ci.1",
            expectedVersionCode = 10_100_001L,
        )

        assertEquals(beta, pickBestCandidate(listOf(stable, beta), 20_099_999L))
        assertEquals(stable, pickBestCandidate(listOf(stable, olderBeta), 20_099_999L))
        assertNull(pickBestCandidate(listOf(stable, beta), 20_200_002L))
    }

    @Test
    fun `abi pick follows contract order and device support`() {
        assertEquals(
            "arm64-v8a",
            pickUpdateAbi(listOf("arm64-v8a", "armeabi-v7a"), setOf("arm64-v8a", "armeabi-v7a")),
        )
        assertEquals(
            "x86_64",
            pickUpdateAbi(listOf("x86_64", "x86"), setOf("x86_64", "x86")),
        )
        assertNull(pickUpdateAbi(listOf("x86"), setOf("arm64-v8a")))
    }

    @Test
    fun `asset pick uses device abi then universal and ignores non apk`() {
        val assets = listOf(
            UpdateAsset("checksums.txt", 10, "https://example/checksums", null),
            UpdateAsset("detour-arm64-v8a-ci-4.apk", 100, "https://example/arm64", null),
            UpdateAsset("detour-universal-ci-4.apk", 500, "https://example/universal", null),
        )

        assertEquals(
            "detour-arm64-v8a-ci-4.apk",
            pickUpdateAsset(assets, "ci-4", listOf("arm64-v8a"))?.name,
        )
        assertEquals(
            "detour-universal-ci-4.apk",
            pickUpdateAsset(assets, "ci-4", listOf("x86"))?.name,
        )
    }

    @Test
    fun `digest parse requires sha256 prefix and hex`() {
        val hex = "a".repeat(64)
        assertEquals(hex, parseSha256Digest("sha256:$hex"))
        assertEquals(hex, parseSha256Digest("SHA256:" + hex.uppercase()))
        assertNull(parseSha256Digest(null))
        assertNull(parseSha256Digest("md5:$hex"))
        assertNull(parseSha256Digest("sha256:abc"))
    }
}
