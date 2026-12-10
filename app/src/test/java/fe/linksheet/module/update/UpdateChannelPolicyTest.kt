package fe.linksheet.module.update

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateChannelPolicyTest {
    @Test
    fun `beta only when both are on`() {
        assertEquals(true, effectiveBeta(autoCheckOn = true, betaPref = true))
        assertEquals(false, effectiveBeta(autoCheckOn = false, betaPref = true))
        assertEquals(false, effectiveBeta(autoCheckOn = true, betaPref = false))
        assertEquals(false, effectiveBeta(autoCheckOn = false, betaPref = false))
    }
}
