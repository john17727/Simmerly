package dev.juanrincon.opensimmer.recipes.share.domain

private val HOME_ENDINGS = listOf(".local", ".lan", ".home", ".internal", ".home.arpa")

/**
 * Whether [host] is probably only reachable at home: a name without a dot, one of the endings home
 * routers use, or a private address. It's a guess, so it only ever leads to a warning.
 */
fun looksLikeHomeNetwork(host: String): Boolean {
    val name = host.trim().removeSurrounding("[", "]").trimEnd('.').lowercase()
    if (name.isEmpty()) return false
    if (':' in name) return isPrivateIpv6(name)
    if ('.' !in name) return true
    val octets = name.split('.').map { it.toIntOrNull() }
    if (octets.size == 4 && octets.all { it != null && it in 0..255 }) {
        return isPrivateIpv4(octets[0]!!, octets[1]!!)
    }
    return HOME_ENDINGS.any { name.endsWith(it) }
}

private fun isPrivateIpv4(first: Int, second: Int): Boolean = when (first) {
    10, 127 -> true
    172 -> second in 16..31
    192 -> second == 168
    169 -> second == 254
    // Shared by providers and used by VPNs such as Tailscale; never reachable from outside.
    100 -> second in 64..127
    else -> false
}

private fun isPrivateIpv6(address: String): Boolean =
    address == "::1" || address.startsWith("fc") || address.startsWith("fd") || address.startsWith("fe80")
