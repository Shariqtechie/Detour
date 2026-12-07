package fe.linksheet.module.repository

import assertk.assertThat
import assertk.assertions.isEqualTo
import org.junit.Test

class PreferredAppDomainMatchTest {

    @Test
    fun `a registrable domain has no parent`() {
        assertThat(parentDomains("example.com")).isEqualTo(emptyList<String>())
    }

    @Test
    fun `a single label host has no parent`() {
        assertThat(parentDomains("localhost")).isEqualTo(emptyList<String>())
    }

    @Test
    fun `an ip address has no parent`() {
        assertThat(parentDomains("192.168.0.1")).isEqualTo(emptyList<String>())
    }

    @Test
    fun `an empty host has no parent`() {
        assertThat(parentDomains("")).isEqualTo(emptyList<String>())
    }

    @Test
    fun `a subdomain has its parents`() {
        assertThat(parentDomains("www.example.com")).isEqualTo(listOf("example.com"))
    }

    @Test
    fun `a deep subdomain has all its parents`() {
        assertThat(parentDomains("a.b.example.com"))
            .isEqualTo(listOf("b.example.com", "example.com"))
    }
}
