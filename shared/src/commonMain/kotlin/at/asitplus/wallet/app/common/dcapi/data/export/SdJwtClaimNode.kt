package at.asitplus.wallet.app.common.dcapi.data.export

import at.asitplus.openid.dcql.DCQLClaimsPathPointer
import at.asitplus.wallet.app.common.child
import at.asitplus.wallet.app.common.namesOnly
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * A lossless matching tree. Only [displayValue] is shortened for the credential picker, and [value] is left empty for
 * strings longer than [MAX_COMPARISON_VALUE_LENGTH], which are never compared.
 */
@Serializable
data class SdJwtClaimNode(
    val kind: String,
    val value: String = "",
    val displayName: String = "",
    val displayValue: String = "",
    val members: Map<String, SdJwtClaimNode> = emptyMap(),
    val elements: List<SdJwtClaimNode> = emptyList(),
) {
    companion object {
        fun fromJson(
            json: JsonElement,
            attributeLabel: (DCQLClaimsPathPointer) -> String?,
        ): SdJwtClaimNode = fromJson(json, null, "", attributeLabel)

        /** [path] is `null` for the root of the claims, which has no label. */
        private fun fromJson(
            json: JsonElement,
            path: DCQLClaimsPathPointer?,
            fallbackName: String,
            attributeLabel: (DCQLClaimsPathPointer) -> String?,
        ): SdJwtClaimNode {
            // Metadata paths commonly omit array indices; preserve the exact path for lookup first.
            val metadataPath = path?.namesOnly()
            val displayName = path?.let(attributeLabel)
                ?: metadataPath?.takeIf { it != path }?.let(attributeLabel)
                ?: fallbackName
            val displayValue = (if (json is JsonPrimitive) json.content else json.toString()).safeSubstring(128)
            return when (json) {
                is JsonObject -> SdJwtClaimNode(
                    kind = "object",
                    displayName = displayName,
                    displayValue = displayValue,
                    members = json.mapValues { (name, child) ->
                        fromJson(child, path.child(name), name, attributeLabel)
                    },
                )
                is JsonArray -> SdJwtClaimNode(
                    kind = "array",
                    displayName = displayName,
                    displayValue = displayValue,
                    elements = json.mapIndexed { index, child ->
                        fromJson(child, path.child(index.toUInt()), displayName, attributeLabel)
                    },
                )
                JsonNull -> SdJwtClaimNode(kind = "null", displayName = displayName, displayValue = displayValue)
                is JsonPrimitive -> SdJwtClaimNode(
                    kind = when {
                        json.isString -> "string"
                        json.booleanOrNull != null -> "boolean"
                        else -> "number"
                    },
                    value = json.content.toComparisonValue(),
                    displayName = displayName,
                    displayValue = displayValue,
                )
            }
        }
    }
}
