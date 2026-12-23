package data.credentials

import at.asitplus.openid.ClaimDescription
import at.asitplus.openid.OpenId4VciClaimsPathPointer
import at.asitplus.openid.OpenId4VciClaimsPathPointerSegmentString
import at.asitplus.openid.dcql.DCQLClaimsPathPointer
import at.asitplus.openid.dcql.DCQLClaimsPathPointerSegment
import at.asitplus.wallet.app.common.memberName
import at.asitplus.wallet.app.common.toDisplayString
import at.asitplus.wallet.lib.data.CredentialScheme
import at.asitplus.wallet.lib.data.VcDataModelConstants
import at.asitplus.wallet.lib.data.VcJwtCredentialScheme
import at.asitplus.wallet.lib.data.vcJwtQualifiedClaimDescriptions

// Helpers to drive a generic credential UI from SD-JWT VC Type Metadata claim descriptions, for schemes that have
// no bespoke renderer (e.g. resolved from remote type metadata into an Extracted*CredentialScheme).

/** The metadata claim path as a claims path pointer of only its string segments, or null if it has none. */
fun OpenId4VciClaimsPathPointer.toNamesPathOrNull(): DCQLClaimsPathPointer? =
    namesPathOf(mapNotNull { (it as? OpenId4VciClaimsPathPointerSegmentString)?.string })

/** The claims path pointer of [names], or null if there are none. */
fun namesPathOf(names: List<String>): DCQLClaimsPathPointer? =
    names.firstOrNull()?.let { DCQLClaimsPathPointer(it, *names.drop(1).toTypedArray()) }

/** Localized display label for [path] from this scheme's type-metadata claim descriptions, or null. */
fun CredentialScheme.metadataLabel(path: DCQLClaimsPathPointer, locale: String = "en"): String? =
    metadataLabelCandidatePaths(path).firstNotNullOfOrNull { claimDescriptions.labelOf(it, locale) }
        ?: (this as? VcJwtCredentialScheme)?.subjectClaimLabel(path, locale)

/**
 * The label of a claim of a W3C VC whose path is relative to the credential subject on one side only: DCQL claims
 * paths start at the root of the VC (OpenID4VP 1.0, B.1.2), e.g. `["credentialSubject", "given_name"]`, while a stored
 * VC lists the claims of its subject, e.g. `["given_name"]`, and the claim descriptions of a scheme use either form,
 * see [vcJwtQualifiedClaimDescriptions]. Both [path] and the claim descriptions are compared starting at the root.
 */
private fun VcJwtCredentialScheme.subjectClaimLabel(path: DCQLClaimsPathPointer, locale: String): String? =
    vcJwtQualifiedClaimDescriptions.labelOf(path.qualifiedWithCredentialSubject(), locale)

private fun DCQLClaimsPathPointer.qualifiedWithCredentialSubject(): DCQLClaimsPathPointer =
    if ((first() as? DCQLClaimsPathPointerSegment.NameSegment)?.name == VcDataModelConstants.CREDENTIAL_SUBJECT) this
    else DCQLClaimsPathPointer(VcDataModelConstants.CREDENTIAL_SUBJECT) + this

/**
 * Display label for the claim at [path], e.g. one an issuer left out: from this scheme's type-metadata claim
 * descriptions, otherwise the dot-joined member names of [path] without the ISO namespace of this scheme.
 */
fun CredentialScheme.claimLabel(path: OpenId4VciClaimsPathPointer, locale: String = "en"): String {
    val names = path.mapNotNull { (it as? OpenId4VciClaimsPathPointerSegmentString)?.string }
    val withoutNamespace = if (isoNamespace != null && names.firstOrNull() == isoNamespace) names.drop(1) else names
    return listOf(names, withoutNamespace).distinct()
        .filter { it.isNotEmpty() }
        .firstNotNullOfOrNull { segments -> namesPathOf(segments)?.let { metadataLabel(it, locale) } }
        ?: withoutNamespace.joinToString(".").ifEmpty { path.toString() }
}

/** Last-resort claim label when no metadata localization exists: the dot-joined claim path itself. */
fun DCQLClaimsPathPointer.genericLabel(): String =
    (0 until size).mapNotNull { memberName(it) }.joinToString(".").ifEmpty { toDisplayString() }

/** Registered JWT claims rendered in dedicated cards (or not at all) rather than in attribute lists. */
val HIDDEN_TOP_LEVEL_CLAIMS = setOf("status", "cnf", "vct", "iat", "iss", "nbf", "exp", "sub")

private fun Collection<ClaimDescription>.labelOf(path: DCQLClaimsPathPointer, locale: String): String? {
    val claim = firstOrNull { it.path.toNamesPathOrNull() == path } ?: return null
    val displays = claim.display ?: return null
    return (displays.firstOrNull { it.locale?.startsWith(locale) == true } ?: displays.firstOrNull())?.name
}

private fun CredentialScheme.metadataLabelCandidatePaths(path: DCQLClaimsPathPointer): List<DCQLClaimsPathPointer> {
    val expanded = path.expandSingleDottedName()
    return buildList {
        add(path)
        if (expanded != path) add(expanded)
        isoNamespace?.takeIf { expanded.memberName(0) != it }?.let { namespace ->
            add(DCQLClaimsPathPointer(namespace) + expanded)
        }
    }
}

private fun DCQLClaimsPathPointer.expandSingleDottedName(): DCQLClaimsPathPointer =
    memberName(0)
        ?.takeIf { size == 1 && "." in it }
        ?.let { namesPathOf(it.split(".")) }
        ?: this
