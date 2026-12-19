package fe.linksheet.module.viewmodel

import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import org.junit.Test

/**
 * The sheet launches the app of a result at most once.
 *
 * A metadata update carries the same app as the result it follows, so the auto launch must not
 * happen twice for one link.
 */
class AutoLaunchGateTest {

    @Test
    fun `the first launch is allowed and the second one is not`() {
        val gate = AutoLaunchGate()

        assertThat(gate.tryAcquire()).isTrue()
        assertThat(gate.tryAcquire()).isFalse()
        assertThat(gate.tryAcquire()).isFalse()
    }

    @Test
    fun `a new resolve allows the launch again`() {
        val gate = AutoLaunchGate()

        assertThat(gate.tryAcquire()).isTrue()
        gate.reset()
        assertThat(gate.tryAcquire()).isTrue()
    }
}
