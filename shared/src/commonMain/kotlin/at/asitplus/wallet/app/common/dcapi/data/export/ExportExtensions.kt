package at.asitplus.wallet.app.common.dcapi.data.export

import at.asitplus.jsonpath.core.NormalizedJsonPath
import at.asitplus.jsonpath.core.NormalizedJsonPathSegment
import at.asitplus.signum.indispensable.cosef.io.Base16Strict
import io.matthewnelson.encoding.core.Encoder.Companion.encodeToString
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal fun Any.toCustomString(): String = when (this) {
    is ByteArray -> this.encodeToString(Base16Strict)
    is Array<*> -> this.contentDeepToString()
    is JsonPrimitive -> this.contentOrNull ?: this.toString()
    else -> this.toString()
}

internal fun String.toJsonPath() = NormalizedJsonPath(
    NormalizedJsonPathSegment.NameSegment(this)
)

internal fun NormalizedJsonPath.toDcqlPathKey() =
    filterIsInstance<NormalizedJsonPathSegment.NameSegment>()
        .joinToString(".") { it.memberName }
        .ifEmpty { toString() }

/**
 * Longest value exported for comparison with the values a DCQL query requests. Longer values, e.g. embedded images,
 * are never requested by value and would inflate the Credential Manager registration beyond the Binder transaction
 * limit, so they are exported without a comparison value and only match queries that do not request values.
 */
internal const val MAX_COMPARISON_VALUE_LENGTH = 1024

/** This value for comparison with requested values, or an empty value if it is too long to be compared. */
internal fun String.toComparisonValue() = if (length <= MAX_COMPARISON_VALUE_LENGTH) this else ""

internal fun String.safeSubstring(len: Int) =
    if (this.length >= len) this.substring(0, len) + "..." else this
