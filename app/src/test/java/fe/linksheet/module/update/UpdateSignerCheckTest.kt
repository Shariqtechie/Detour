package fe.linksheet.module.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateSignerCheckTest {

    private val keyA = ByteArray(32) { it.toByte() }
    private val keyB = ByteArray(32) { (it + 100).toByte() }

    @Test
    fun `same key is allowed`() {
        val verdict = UpdateSignerCheck.evaluate(listOf(keyA), listOf(keyA))
        assertTrue(verdict.allowed)
        assertFalse(verdict.unknown)
    }

    @Test
    fun `rotated key via history is allowed`() {
        val verdict = UpdateSignerCheck.evaluate(listOf(keyB, keyA), listOf(keyA))
        assertTrue(verdict.allowed)
        assertFalse(verdict.unknown)
    }

    @Test
    fun `empty update list is not blocked`() {
        val verdict = UpdateSignerCheck.evaluate(listOf(keyA), emptyList())
        assertTrue(verdict.allowed)
        assertTrue(verdict.unknown)
    }

    @Test
    fun `empty installed list is not blocked`() {
        val verdict = UpdateSignerCheck.evaluate(null, listOf(keyA))
        assertTrue(verdict.allowed)
        assertTrue(verdict.unknown)
    }

    @Test
    fun `different keys are blocked with short fingerprints`() {
        val verdict = UpdateSignerCheck.evaluate(listOf(keyA), listOf(keyB))
        assertFalse(verdict.allowed)
        assertFalse(verdict.unknown)
        assertEquals(8, verdict.installedFingerprint?.length)
        assertEquals(8, verdict.updateFingerprint?.length)
    }

    @Test
    fun `multiple signers with one overlap are allowed`() {
        val verdict = UpdateSignerCheck.evaluate(listOf(keyA, keyB), listOf(keyB, keyA))
        assertTrue(verdict.allowed)
        assertFalse(verdict.unknown)
    }
}
