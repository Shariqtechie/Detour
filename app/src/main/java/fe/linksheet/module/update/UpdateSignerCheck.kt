package fe.linksheet.module.update

import java.security.MessageDigest

data class SignerVerdict(
    val allowed: Boolean,
    val unknown: Boolean,
    val installedFingerprint: String?,
    val updateFingerprint: String?,
)

/**
 * Pure signing-certificate comparison. A missing signer list never blocks: the platform
 * installer is the final authority and rejects real key mismatches itself.
 */
object UpdateSignerCheck {
    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(bytes).joinToString("") { byte -> "%02x".format(byte) }
    }

    fun fingerprints(certificates: List<ByteArray>?): Set<String> {
        if (certificates.isNullOrEmpty()) return emptySet()
        return certificates.mapTo(linkedSetOf()) { sha256Hex(it) }
    }

    fun evaluate(
        installedCertificates: List<ByteArray>?,
        updateCertificates: List<ByteArray>?,
    ): SignerVerdict {
        val installed = fingerprints(installedCertificates)
        val update = fingerprints(updateCertificates)
        val installedFingerprint = installed.firstOrNull()?.take(8)
        val updateFingerprint = update.firstOrNull()?.take(8)

        if (installed.isEmpty() || update.isEmpty()) {
            return SignerVerdict(
                allowed = true,
                unknown = true,
                installedFingerprint = installedFingerprint,
                updateFingerprint = updateFingerprint,
            )
        }

        val allowed = installed.any { it in update }
        return SignerVerdict(
            allowed = allowed,
            unknown = false,
            installedFingerprint = installedFingerprint,
            updateFingerprint = updateFingerprint,
        )
    }
}
