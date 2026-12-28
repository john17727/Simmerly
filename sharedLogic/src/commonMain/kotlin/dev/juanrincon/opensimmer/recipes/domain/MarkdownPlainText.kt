package dev.juanrincon.opensimmer.recipes.domain

// The IDE calls the "\]" escapes redundant, but Android and iOS use other regex engines than the JVM.
@Suppress("RegExpRedundantEscape")
private val IMAGE = Regex("""!\[([^\]]*)]\([^)]*\)""")

@Suppress("RegExpRedundantEscape")
private val LINK = Regex("""\[([^\]]+)]\([^)]*\)""")
private val CODE = Regex("""`+([^`]+)`+""")
private val STARS = Regex("""(\*{1,3})(?=\S)(.+?)(?<=\S)\1""")

// Underscores only count at word edges, so "snake_case_name" keeps its own.
private val UNDERSCORES = Regex("""(?<!\w)(_{1,3})(?=\S)(.+?)(?<=\S)\1(?!\w)""")
private val STRIKE = Regex("""~~(.+?)~~""")
private val LINE_MARKER = Regex("""^[ \t]*(?:#{1,6}[ \t]+|>[ \t]?|[-*+][ \t]+)""", RegexOption.MULTILINE)

/** This markdown as plain words, for one-line places that can't show formatting. */
fun String.markdownToPlainText(): String = this
    .replace(LINE_MARKER, "")
    .replace(IMAGE, "$1")
    .replace(LINK, "$1")
    .replace(CODE, "$1")
    .replace(STARS, "$2")
    .replace(UNDERSCORES, "$2")
    .replace(STRIKE, "$1")
