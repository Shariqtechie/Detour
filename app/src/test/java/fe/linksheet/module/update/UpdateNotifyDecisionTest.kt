package fe.linksheet.module.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateNotifyDecisionTest {

    private fun shouldPost(
        expected: Long = 20_100_012L,
        installed: Long = 20_099_999L,
        ignored: Long = 0L,
        lastNotified: Long = 0L,
        stage: UpdateNotificationStage = UpdateNotificationStage.None,
        allowed: Boolean = true,
        sheetVisible: Boolean = false,
    ): Boolean {
        return shouldPostUpdateAvailable(
            expectedVersionCode = expected,
            installedVersionCode = installed,
            ignoredVersionCode = ignored,
            lastNotifiedVersionCode = lastNotified,
            stage = stage,
            notificationsAllowed = allowed,
            sheetVisible = sheetVisible,
        )
    }

    @Test
    fun `newer candidate with permission posts when the sheet is hidden`() {
        assertTrue(shouldPost())
    }

    @Test
    fun `manual check has no separate path but a visible sheet suppresses posting`() {
        assertFalse(shouldPost(sheetVisible = true))
    }

    @Test
    fun `missing notification permission does not post`() {
        assertFalse(shouldPost(allowed = false))
    }

    @Test
    fun `installed ignored and already notified candidates do not post`() {
        assertFalse(shouldPost(expected = 20_099_999L))
        assertFalse(shouldPost(expected = 20_099_998L))
        assertFalse(shouldPost(ignored = 20_100_012L))
        assertFalse(shouldPost(lastNotified = 20_100_012L))
    }

    @Test
    fun `busy download ready and installing stages do not repost available`() {
        assertFalse(shouldPost(stage = UpdateNotificationStage.Downloading))
        assertFalse(shouldPost(stage = UpdateNotificationStage.Ready))
        assertFalse(shouldPost(stage = UpdateNotificationStage.Installing))
    }

    @Test
    fun `an available stage may post a different candidate`() {
        assertTrue(
            shouldPost(
                stage = UpdateNotificationStage.Available,
                lastNotified = 20_100_011L,
            ),
        )
        assertFalse(
            shouldPost(
                stage = UpdateNotificationStage.Available,
                lastNotified = 20_100_012L,
            ),
        )
    }
}
