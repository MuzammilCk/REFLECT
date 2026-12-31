package com.reflect.home

import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

private val coordinates = Regex("""(-?[0-9]{1,2}(?:\.[0-9]+)?),(-?[0-9]{1,3}(?:\.[0-9]+)?)(?:\?q=([^&#]+))?""")
private val encodedControl = Regex("""%(?:0[0-9a-f]|1[0-9a-f]|7f|5c)""", RegexOption.IGNORE_CASE)
private val dnsLabel = Regex("""[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?""")
private val phone = Regex("""\+?[0-9]{1,32}""")

// Parse as data only. Never interpret an incoming Intent URI, options or package.
fun safeLink(value: String, kind: Kind): String? {
    if (kind != Kind.LINK && kind != Kind.PLACE && kind != Kind.MEDIA) return null
    if (value.length > 4096) return null
    val text = value.trim(' ')
    if (text.length !in 1..4096 || text.any { it.isISOControl() || it.category == CharCategory.FORMAT }) return null
    val uri = try {
        URI(text)
    } catch (_: URISyntaxException) {
        return null
    }
    if (encodedControl.containsMatchIn(text)) return null
    if (kind == Kind.PLACE && uri.scheme.equals("geo", true)) {
        if (uri.rawFragment != null) return null
        val point = coordinates.matchEntire(uri.rawSchemeSpecificPart) ?: return null
        if (point.groupValues[1].toDouble() !in -90.0..90.0 ||
            point.groupValues[2].toDouble() !in -180.0..180.0) return null
        return "geo:" + point.value
    }
    if (!uri.scheme.equals("https", true) || uri.rawUserInfo != null) return null
    val host = uri.host?.lowercase(Locale.ROOT) ?: return null
    // Require a DNS-style authority. Reject ambiguous ports, numeric shorthands and encoded hosts.
    if (host.length > 253 || '.' !in host || host.substringAfterLast('.').firstOrNull()?.isLetter() != true ||
        host.split('.').any { !it.matches(dnsLabel) }) return null
    val port = uri.port
    if (port != -1 && port !in 1..65535) return null
    val authority = host + if (port == -1) "" else ":$port"
    if (!authority.equals(uri.rawAuthority, true)) return null
    return buildString {
        append("https://").append(host)
        if (port != -1 && port != 443) append(':').append(port)
        append(uri.rawPath.ifEmpty { "/" })
        uri.rawQuery?.let { append('?').append(it) }
        uri.rawFragment?.let { append('#').append(it) }
    }.takeIf { it.length <= 4096 }
}

// Keep a single recipient. Reject USSD, dial sequences, pauses, extensions and SMS parameters.
internal fun recipient(value: String): String? {
    if (value.length > 96 || value.any { it.isISOControl() }) return null
    val number = value.filterNot { it.isWhitespace() || it in "().-" }
    return number.takeIf { it.matches(phone) }
}
