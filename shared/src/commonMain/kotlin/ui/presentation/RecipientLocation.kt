package ui.presentation

import at.asitplus.openid.OpenIdConstants.ClientIdScheme
import io.ktor.http.Url

/**
 * Where the data of a presentation goes, as the relying party identifies itself: the client identifier of an OpenID4VP
 * request, e.g. `redirect_uri:https://verifier.example/response`, of which the pages show the host. The origin of a
 * DC API request is shown whole instead, see [PresentationType.locatesByOrigin].
 */
data class RecipientLocation(
    /** The location as received, e.g. the whole client identifier. */
    val value: String,
    /** The client identifier prefix of OpenID4VP, e.g. `redirect_uri`, or `null` if [value] has none. */
    val prefix: String?,
    /** [value] without its [prefix], e.g. a URL. */
    val identifier: String,
    /** The host [identifier] names, e.g. `verifier.example`, or `null` if it names none, e.g. an `x509_hash`. */
    val host: String?,
) {
    /** The [prefix] and the whole [identifier], to show as technical details next to the [host]. */
    val technicalDetails: String
        get() = listOfNotNull(prefix, identifier).joinToString(" · ")

    companion object {
        fun parse(value: String): RecipientLocation {
            // A client identifier with an unknown prefix, or a URL, e.g. `https://verifier.example`, is `Other`
            val scheme = ClientIdScheme.decodeFromClientId(value)
                .takeUnless { it is ClientIdScheme.Other || it is ClientIdScheme.PreRegistered }
            val identifier = scheme?.let { value.removePrefix(it.prefix) } ?: value
            val host = when {
                scheme == ClientIdScheme.X509SanDns -> identifier
                identifier.startsWith("https://") || identifier.startsWith("http://") ->
                    runCatching { Url(identifier).host }.getOrNull()

                else -> null
            }?.takeIf { it.isNotBlank() }
            return RecipientLocation(
                value = value,
                prefix = scheme?.stringRepresentation,
                identifier = identifier,
                host = host,
            )
        }
    }
}
