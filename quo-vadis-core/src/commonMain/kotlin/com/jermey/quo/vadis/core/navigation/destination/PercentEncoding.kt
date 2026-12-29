package com.jermey.quo.vadis.core.navigation.destination

/** The characters that RFC 3986 allows everywhere in a URI without encoding. */
private const val UNRESERVED = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"

/** One or more escape sequences. They are decoded together, because a character can take several bytes. */
private val ESCAPE_SEQUENCES = Regex("(?:%[0-9A-Fa-f]{2})+")

/** Percent-encodes everything in [text] except unreserved characters, as UTF-8. */
internal fun percentEncode(text: String): String = buildString {
    text.encodeToByteArray().forEach { byte ->
        val char = byte.toInt().toChar()
        if (char in UNRESERVED) append(char) else append('%').append(byte.toHexString(HexFormat.UpperCase))
    }
}

/**
 * Decodes the percent-encoded sequences in [text] as UTF-8.
 *
 * A `%` that doesn't start a valid sequence is kept, and so is `+`, which stands for a space only in HTML forms.
 */
internal fun percentDecode(text: String): String = ESCAPE_SEQUENCES.replace(text) { match ->
    match.value.drop(1).split('%').map { it.hexToByte() }.toByteArray().decodeToString()
}
