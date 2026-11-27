package ui.presentation

import at.asitplus.KmmResult
import at.asitplus.iso.DeviceRequest
import at.asitplus.iso.DeviceRequestMatchingResult
import at.asitplus.iso.DocRequest
import at.asitplus.iso.DocRequestId
import at.asitplus.iso.DocRequestMatch
import at.asitplus.iso.ElementReference
import at.asitplus.iso.IssuerSignedItem
import at.asitplus.iso.ItemsRequest
import at.asitplus.iso.ItemsRequestList
import at.asitplus.iso.SingleItemsRequest
import at.asitplus.signum.indispensable.cosef.io.ByteStringWrapper
import at.asitplus.wallet.lib.agent.HolderIsoDeviceRetrievalQueryMatchingResult
import at.asitplus.wallet.lib.agent.IsoDeviceRetrievalMatchingResult
import at.asitplus.wallet.lib.data.CredentialPresentationRequest
import io.github.z4kn4fein.semver.Version

/** A synthetic data element that a credential discloses for a document request. */
internal data class IsoTestMatch(val credentialIndex: Int, val element: ElementReference)

internal fun isoTestMatch(credentialIndex: Int, namespace: String, element: String) =
    IsoTestMatch(credentialIndex, ElementReference(namespace, element))

/**
 * A device request with one document request per entry of [matches], each requesting the elements matched for it,
 * and the result of matching [credentials]: a credential matches a document request if [matches] lists it there.
 */
internal fun <Credential : Any> isoMatchingResult(
    credentials: List<Credential>,
    matches: List<List<IsoTestMatch>>,
): IsoDeviceRetrievalMatchingResult<Credential> {
    val deviceRequest = DeviceRequest(
        parsedVersion = Version(1, 0),
        docRequests = matches.map { docRequestMatches ->
            val elements = docRequestMatches.map { it.element }.ifEmpty { listOf(ElementReference("ns", "unmatched")) }
            DocRequest(
                itemsRequest = ByteStringWrapper(
                    ItemsRequest(
                        docType = "org.example.synthetic",
                        namespaces = elements.groupBy { it.namespace }.mapValues { (_, references) ->
                            ItemsRequestList(references.distinct().map { SingleItemsRequest(it.dataElementIdentifier, false) })
                        },
                    )
                )
            )
        }.toTypedArray(),
    )
    val matchingResult = DeviceRequestMatchingResult(
        matches.withIndex().associate { (docRequestIndex, docRequestMatches) ->
            DocRequestId(docRequestIndex) to credentials.indices.map { credentialIndex ->
                docRequestMatches.filter { it.credentialIndex == credentialIndex }.takeIf { it.isNotEmpty() }
                    ?.let { matched ->
                        KmmResult.success(
                            DocRequestMatch(matched.withIndex().associate { (digestId, match) ->
                                match.element to IssuerSignedItem(
                                    digestId = digestId.toUInt(),
                                    random = byteArrayOf(digestId.toByte()),
                                    elementIdentifier = match.element.dataElementIdentifier,
                                    elementValue = "value",
                                )
                            })
                        )
                    }
                    ?: KmmResult.failure(IllegalArgumentException("No match"))
            }
        }
    )
    return IsoDeviceRetrievalMatchingResult(
        presentationRequest = CredentialPresentationRequest.IsoDeviceRetrieval(deviceRequest),
        matchingResult = HolderIsoDeviceRetrievalQueryMatchingResult(
            deviceRequestMatchingResult = matchingResult,
            credentials = credentials,
            deviceRequest = deviceRequest,
        ),
    )
}
