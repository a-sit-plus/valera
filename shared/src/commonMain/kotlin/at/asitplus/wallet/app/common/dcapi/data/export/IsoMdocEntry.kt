package at.asitplus.wallet.app.common.dcapi.data.export

import at.asitplus.jsonpath.core.NormalizedJsonPath
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class IsoMdocEntry(
    @SerialName("documentId")
    val id: String,
    @SerialName("docType")
    val docType: String,
    @SerialName("namespaces")
    val isoNamespaces: Map<String, Map<String, ExportedElements>>
) {

    companion object {
        fun isoNamespacesFromNamespaceAttributeMap(
            attributeMap: Map<String, Map<String, Any>>,
            attributeLabel: (NormalizedJsonPath) -> String?,
        ): Map<String, Map<String, ExportedElements>> {
            return attributeMap.map { (namespace, valuePair) ->
                namespace to valuePair.map { (name, value) ->
                    val displayName =
                        attributeLabel(name.toJsonPath()) ?: name
                    val stringValue = value.toCustomString()
                    // DCQL can only request text, numbers and booleans as values, so a byte string, e.g. a
                    // portrait, never needs to be compared and must not inflate the registration
                    val comparisonValue = if (value is ByteArray) "" else stringValue.toComparisonValue()
                    name to ExportedElements(displayName, stringValue.safeSubstring(128), comparisonValue)
                }.toMap()
            }.toMap()
        }
    }
}
