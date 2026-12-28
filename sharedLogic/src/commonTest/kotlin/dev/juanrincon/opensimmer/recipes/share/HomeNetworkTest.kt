package dev.juanrincon.opensimmer.recipes.share

import assertk.assertThat
import assertk.assertions.isEmpty
import dev.juanrincon.opensimmer.recipes.share.domain.looksLikeHomeNetwork
import kotlin.test.Test

class HomeNetworkTest {

    @Test
    fun namesAndAddressesThatOnlyWorkAtHome() {
        val hosts = listOf(
            "mealie", "localhost", "mealie.local", "mealie.home.lan", "MEALIE.LAN", "server.home", "nas.internal",
            "mealie.home.arpa", "mealie.local.", "10.0.0.4", "127.0.0.1", "172.16.0.1", "172.31.255.1",
            "192.168.1.20", "169.254.3.4", "100.64.0.9", "::1", "[fd12:3456::1]", "fe80::1",
        )
        assertThat(hosts.filterNot { looksLikeHomeNetwork(it) }).isEmpty()
    }

    @Test
    fun namesAndAddressesThatWorkAnywhere() {
        val hosts = listOf(
            "mealie.example.com", "home.example.com", "lan.dev", "myhome.com", "8.8.8.8", "172.15.0.1", "172.32.0.1",
            "192.169.1.1", "100.128.0.1", "2001:db8::1", "10.example.com", "",
        )
        assertThat(hosts.filter { looksLikeHomeNetwork(it) }).isEmpty()
    }
}
