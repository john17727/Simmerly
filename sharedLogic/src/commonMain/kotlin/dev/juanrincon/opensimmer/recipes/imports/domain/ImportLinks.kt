package dev.juanrincon.opensimmer.recipes.imports.domain

/** Finding web addresses in text, and telling when two of them are the same page. */
object ImportLinks {
    private val link = Regex("""(?:https?://|www\.)[^\s<>"]+""", RegexOption.IGNORE_CASE)
    private val host = Regex("""[^\s/?#.]+(\.[^\s/?#.]+)+(:\d+)?|localhost(:\d+)?|\[[0-9a-fA-F:]+](:\d+)?""")
    private val trackers = setOf("fbclid", "gclid", "igshid", "mc_cid", "mc_eid")

    /** The first http(s) address in [text], such as a shared message with a link in it. */
    fun first(text: String): String? = all(text).firstOrNull()

    /** Every address in [text], once each. */
    fun all(text: String): List<String> = link.findAll(text)
        .map { it.value.trimEnd('.', ',', ';', '!', '\'', '”', '’').withoutStrayParenthesis() }
        .map { if (it.startsWith("www.", ignoreCase = true)) "https://$it" else it }
        .filter { host.matches(hostOf(it)) }
        .distinctBy(::key)
        .toList()

    /** [text] as one address, adding `https://` when it was typed without. Null when it isn't one. */
    fun parse(text: String): String? {
        val typed = text.trim()
        if (typed.isEmpty() || typed.any { it.isWhitespace() }) return null
        val url = when {
            typed.startsWith("http://", ignoreCase = true) || typed.startsWith("https://", ignoreCase = true) -> typed
            "://" in typed -> return null
            else -> "https://$typed"
        }
        return url.takeIf { host.matches(hostOf(it)) }
    }

    /** `www.example.com/pasta`, for showing an address in little room. */
    fun display(url: String): String = url.substringAfter("://").trimEnd('/')

    /**
     * Equal for addresses that open the same page: the scheme, `www.`, a trailing slash, the
     * fragment and tracking parameters don't count.
     */
    internal fun key(url: String): String {
        val query = url.substringBefore('#').substringAfter('?', "").split('&').filter { part ->
            val name = part.substringBefore('=').lowercase()
            part.isNotEmpty() && !name.startsWith("utm_") && name !in trackers
        }
        return hostAndPath(url) + if (query.isEmpty()) "" else query.joinToString("&", prefix = "?")
    }

    /** The host in lower case without `www.`, then the path. Every address with the same [key] contains it. */
    internal fun hostAndPath(url: String): String {
        val rest = url.trim().substringAfter("://").substringBefore('#').substringBefore('?')
        val name = rest.substringBefore('/').lowercase().removePrefix("www.")
        return (name + rest.removePrefix(rest.substringBefore('/'))).trimEnd('/')
    }

    private fun hostOf(url: String): String =
        url.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#')
            .substringAfterLast('@')

    /** "(see https://a.com/x)" ends the address at the x, but "…/Pasta_(dish)" keeps its own. */
    private fun String.withoutStrayParenthesis(): String =
        if (endsWith(')') && count { it == ')' } > count { it == '(' }) dropLast(1) else this
}
