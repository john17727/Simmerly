package dev.juanrincon.opensimmer.auth.data

import kotlin.io.encoding.Base64

internal expect fun sha256(bytes: ByteArray): ByteArray

internal expect fun secureRandomBytes(count: Int): ByteArray

private val UrlSafeBase64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)

/** 256 bits of randomness as URL-safe text: a PKCE verifier, a state or a nonce. */
internal fun randomUrlSafeString(): String = UrlSafeBase64.encode(secureRandomBytes(32))

/** The S256 code challenge of RFC 7636. */
internal fun codeChallenge(verifier: String): String =
    UrlSafeBase64.encode(sha256(verifier.encodeToByteArray()))
