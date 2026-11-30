package ch.elodin.realmquill.chat.usecase

import java.net.URI
import java.net.URISyntaxException

private val SUPPORTED_SCHEMES = setOf("http", "https")
private const val API_PATH = "/api"

/**
 * Base address of the server from the input of the player: "192.168.1.20:8081" becomes
 * "http://192.168.1.20:8081". A trailing "/api" or "/" is removed. Null: not a usable address.
 */
fun normalizeServerUrl(input: String): String? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null
    // The scheme first: without it, removing the slashes of "http://" would leave "http:" as a host name.
    val withScheme = if ("://" in trimmed) trimmed else "http://$trimmed"
    val uri = try {
        URI(withScheme.trimEnd('/'))
    } catch (e: URISyntaxException) {
        return null
    }
    val scheme = uri.scheme?.lowercase()
    if (scheme !in SUPPORTED_SCHEMES || uri.host.isNullOrEmpty()) return null
    if (!uri.rawQuery.isNullOrEmpty() || !uri.rawFragment.isNullOrEmpty()) return null
    val path = uri.path.orEmpty().trimEnd('/').removeSuffix(API_PATH)
    return URI(scheme, null, uri.host, uri.port, path.ifEmpty { null }, null, null).toString()
}
