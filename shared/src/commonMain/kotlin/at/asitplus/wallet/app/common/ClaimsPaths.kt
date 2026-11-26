package at.asitplus.wallet.app.common

import at.asitplus.data.NonEmptyList.Companion.toNonEmptyList
import at.asitplus.openid.dcql.DCQLClaimsPathPointer
import at.asitplus.openid.dcql.DCQLClaimsPathPointerSegment
import at.asitplus.openid.dcql.DCQLClaimsPathPointerSegment.IndexSegment
import at.asitplus.openid.dcql.DCQLClaimsPathPointerSegment.NameSegment
import at.asitplus.openid.dcql.DCQLClaimsPathPointerSegment.NullSegment

// Valera addresses the claims of a credential with DCQL claims path pointers (OpenID4VP 1.0, 7). A pointer has at
// least one segment, so the root of a credential is `null` where a path is built up from it.

/** The pointer of [segments], `null` for none, i.e. for the root. */
fun claimsPathOf(segments: List<DCQLClaimsPathPointerSegment>): DCQLClaimsPathPointer? =
    segments.takeIf { it.isNotEmpty() }?.let { DCQLClaimsPathPointer(it.toNonEmptyList()) }

/** The pointer of the claim [name] below this one, or of [name] itself below the root (`null`). */
fun DCQLClaimsPathPointer?.child(name: String): DCQLClaimsPathPointer =
    this?.plus(name) ?: DCQLClaimsPathPointer(name)

/** The pointer of the array element at [index] below this one, or of [index] itself below the root (`null`). */
fun DCQLClaimsPathPointer?.child(index: UInt): DCQLClaimsPathPointer =
    this?.plus(index) ?: DCQLClaimsPathPointer(index)

/** The [id]-th name of this pointer, counting only names, e.g. not the index `0` of `["nationalities", 0]`. */
fun DCQLClaimsPathPointer.memberName(id: Int): String? =
    filterIsInstance<NameSegment>().map { it.name }.getOrNull(id)

/** This pointer without the names equal to [name], keeping other segments; `null` if nothing remains. */
fun DCQLClaimsPathPointer.withoutName(name: String): DCQLClaimsPathPointer? =
    claimsPathOf(filter { it !is NameSegment || it.name != name })

/** This pointer with its names only, e.g. `["nationalities"]` for `["nationalities", 0]`; `null` if it has none. */
fun DCQLClaimsPathPointer.namesOnly(): DCQLClaimsPathPointer? =
    claimsPathOf(filterIsInstance<NameSegment>())

/**
 * The concrete part of this pointer, up to its first array wildcard, e.g. `["nationalities"]` for
 * `["nationalities", null]`; `null` if it starts with a wildcard.
 */
fun DCQLClaimsPathPointer.untilWildcard(): DCQLClaimsPathPointer? =
    claimsPathOf(takeWhile { it != NullSegment })

/**
 * This pointer for display where no label is known, in JSONPath shorthand without its root, e.g.
 * `address.country`, `nationalities[0]`, `nationalities[*]`, or `['family name']` for a name that is not an
 * identifier.
 */
fun DCQLClaimsPathPointer.toDisplayString(): String = buildString {
    this@toDisplayString.forEach { segment ->
        when (segment) {
            is NameSegment -> if (segment.name.isIdentifier()) {
                if (isNotEmpty()) append('.')
                append(segment.name)
            } else {
                append("['").append(segment.name.replace("\\", "\\\\").replace("'", "\\'")).append("']")
            }

            is IndexSegment -> append('[').append(segment.index).append(']')
            NullSegment -> append("[*]")
        }
    }
}

private fun String.isIdentifier() =
    isNotEmpty() && (first().isLetter() || first() == '_') && all { it.isLetterOrDigit() || it == '_' }
