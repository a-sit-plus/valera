package at.asitplus.wallet.app.common.thirdParty.kotlinx.serialization.json

import at.asitplus.openid.dcql.DCQLClaimsPathPointer
import at.asitplus.wallet.app.common.child
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * The leaves of this JSON tree, i.e. its values that are neither objects nor arrays, each with its concrete claims
 * path pointer. A leaf at the root, which has no pointer, is left out.
 */
fun JsonElement.leafClaims(): List<Pair<DCQLClaimsPathPointer, JsonElement>> = leafClaims(null)

private fun JsonElement.leafClaims(path: DCQLClaimsPathPointer?): List<Pair<DCQLClaimsPathPointer, JsonElement>> =
    when (this) {
        is JsonArray -> flatMapIndexed { index, element -> element.leafClaims(path.child(index.toUInt())) }
        is JsonObject -> entries.flatMap { (name, value) -> value.leafClaims(path.child(name)) }
        else -> path?.let { listOf(it to this) } ?: emptyList()
    }
