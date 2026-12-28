package dev.juanrincon.opensimmer.auth.domain

/** What someone typed as a server address, as a base URL: a scheme (https by default), no trailing slash. */
fun normalizeServerAddress(address: String): String {
    val trimmed = address.trim().trimEnd('/')
    return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
}

/** Whether two addresses point at the same server, whatever their scheme, case or trailing slash. */
fun isSameServer(a: String, b: String): Boolean = serverKey(a) == serverKey(b)

private fun serverKey(address: String): String =
    normalizeServerAddress(address).substringAfter("://").lowercase()
