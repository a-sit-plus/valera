package at.asitplus.wallet.app.common.dcapi.data.export

import at.asitplus.openid.dcql.DCQLClaimsPathPointer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class SdJwtEntry(
    @SerialName("documentId")
    val jwtId: String,
    @SerialName("vct")
    val verifiableCredentialType: String,
    // No serialization default: the version must be present even when encodeDefaults is false.
    val claimsFormatVersion: Int,
    val claimsTree: SdJwtClaimNode,
    /**
     * Whether the credential is bound to a holder key (`cnf`), so the matcher offers it to a credential query requiring
     * cryptographic holder binding (OpenID4VP 1.0, 6.1), as the Multipaz matcher reads `keyBound`. No serialization
     * default, like [claimsFormatVersion].
     */
    @SerialName("keyBound")
    val holderBound: Boolean,
) {
    companion object {
        /** Exports reconstructed JSON without flattening names or inventing wildcard claims. */
        fun fromJson(
            jwtId: String,
            verifiableCredentialType: String,
            claims: JsonObject,
            holderBound: Boolean,
            attributeLabel: (DCQLClaimsPathPointer) -> String?,
        ): SdJwtEntry = SdJwtEntry(
            jwtId = jwtId,
            verifiableCredentialType = verifiableCredentialType,
            claimsFormatVersion = 1,
            claimsTree = SdJwtClaimNode.fromJson(claims, attributeLabel),
            holderBound = holderBound,
        )
    }
}
