package ui.presentation

import at.asitplus.KmmResult
import at.asitplus.catching
import at.asitplus.iso.DeviceRequest
import at.asitplus.iso.DocRequestId
import at.asitplus.iso.DocRequestSubmissionOption
import at.asitplus.iso.itemsRequest
import at.asitplus.iso.requestedUseCases
import at.asitplus.openid.dcql.DCQLCredentialQueryIdentifier
import at.asitplus.openid.dcql.DCQLCredentialSubmissionOption
import at.asitplus.openid.dcql.DCQLQuery
import at.asitplus.wallet.app.common.DcqlConsentData
import at.asitplus.wallet.app.common.IsoDeviceRequestConsentData
import at.asitplus.wallet.app.common.QueryConsentData
import at.asitplus.wallet.app.common.ZkMode
import at.asitplus.wallet.app.common.extractConsentData
import at.asitplus.wallet.app.common.relyingParty.RelyingPartyValidationUi
import at.asitplus.wallet.app.common.zkMode
import at.asitplus.wallet.lib.agent.DCQLMatchingResult
import at.asitplus.wallet.lib.agent.HolderDCQLQueryMatchingResult
import at.asitplus.wallet.lib.agent.HolderIsoDeviceRetrievalQueryMatchingResult
import at.asitplus.wallet.lib.agent.IsoDeviceRetrievalMatchingResult
import at.asitplus.wallet.lib.agent.validation.relyingParty.registrationCertificate.RequestCredentialAttributesValidity
import at.asitplus.wallet.lib.agent.validation.relyingParty.registrationCertificate.WrpCredentialRequest

/**
 * A presentation request as the selection flow asks for it, the same for DCQL and ISO: [credentialSets] of options of
 * queries, of which the user chooses one option for each required set, and whether to present an optional one, and
 * then the credentials for each query of the chosen options.
 *
 * For DCQL, the sets are the credential sets (OpenID4VP 1.0, 6.2) and the queries the credential queries; for ISO, the
 * sets are the use cases (ISO/IEC DIS 18013-5:2026, 10.2.5), their options the document sets, and the queries the
 * document requests. A request without sets has one required set of all its queries.
 */
data class PresentationBuilderRequest(
    val credentialSets: List<PresentationBuilderCredentialSet>,
    /** By query key, in the order of the request. */
    val queries: Map<String, PresentationBuilderQuery>,
) {
    val satisfiableQueries: Set<String>
        get() = queries.filterValues { it.isSatisfiable }.keys
}

data class PresentationBuilderCredentialSet(
    val required: Boolean,
    /** Each option is the keys of the queries to present together. */
    val options: List<List<String>>,
    /**
     * The purpose hints of an ISO use case by the ID of the entity that defines them, empty if it has none, to tell
     * use cases apart; `null` for a DCQL credential set, which has no purpose.
     */
    val purposeHints: Map<String, Int>? = null,
)

class PresentationBuilderQuery(
    /** Whether the user may choose several credentials, e.g. DCQL `multiple`, ISO `uniqueDocSetRequired == false`. */
    val allowsMultiple: Boolean,
    /** Whether a credential matches the query. */
    val isSatisfiable: Boolean,
    val zkMode: ZkMode,
    /** What the relying party is registered to request of this query, if its registration does not cover it all. */
    val allowedAttributes: RequestCredentialAttributesValidity?,
    /**
     * Resolves what the query asks for, which may fetch type metadata: [DcqlConsentData] for a DCQL credential query,
     * [IsoDeviceRequestConsentData] for an ISO document request.
     */
    val loadConsentData: suspend () -> QueryConsentData,
)

/** The selection flow of a DCQL query: query keys are the credential query identifiers. */
fun DCQLMatchingResult<*>.toPresentationBuilderRequest(
    relyingPartyValidation: RelyingPartyValidationUi?,
): PresentationBuilderRequest {
    val dcqlQuery = presentationRequest.dcqlQuery
    return PresentationBuilderRequest(
        credentialSets = dcqlQuery.toPresentationBuilderCredentialSets(),
        queries = dcqlQuery.credentials.associate { query ->
            query.id.string to PresentationBuilderQuery(
                allowsMultiple = query.multiple,
                isSatisfiable = matchingResult.credentialQueryMatches[query.id].orEmpty().isNotEmpty(),
                zkMode = query.zkMode(),
                allowedAttributes = relyingPartyValidation.unregisteredAttributes {
                    (it as? WrpCredentialRequest.WrpDcqlCredentialQuery)?.query?.id == query.id
                },
                loadConsentData = { query.extractConsentData() },
            )
        },
    )
}

/**
 * The submission of the credentials the user chose for a DCQL query, by the index in
 * [HolderDCQLQueryMatchingResult.credentialQueryMatches] for each credential query, as the selection only shows the
 * matching credentials. A credential query without a chosen credential is not presented.
 *
 * Fails unless [checkSelection] accepts the credential sets the chosen credentials satisfy.
 */
fun <Credential : Any> HolderDCQLQueryMatchingResult<Credential>.toSubmission(
    selection: PresentationBuilderSelection,
): KmmResult<Map<DCQLCredentialQueryIdentifier, List<DCQLCredentialSubmissionOption<Credential>>>> = catching {
    checkSelection(selection).getOrThrow()
    selection.submissionIndices.filterValues { it.isNotEmpty() }.entries.associate { (key, indices) ->
        val queryId = DCQLCredentialQueryIdentifier(key)
        val matches = credentialQueryMatches[queryId]
            ?: throw IllegalArgumentException("The query has no credential query $queryId")
        queryId to indices.map { index ->
            matches.getOrNull(index.toInt())
                ?: throw IllegalStateException("No credential at index $index matches credential query $queryId")
        }
    }
}

/** The credential sets of this query, or one required set of all its credential queries if it has none. */
fun DCQLQuery.toPresentationBuilderCredentialSets(): List<PresentationBuilderCredentialSet> =
    requestedCredentialSetQueries.map { set ->
        PresentationBuilderCredentialSet(
            required = set.required,
            options = set.options.map { option -> option.map { it.string } },
        )
    }

/**
 * The use cases of this request, or one mandatory use case of all its document requests if it has none, see
 * [requestedUseCases], before any credential is matched: with purpose hints, empty if a use case has none, only if
 * the request has use cases.
 */
fun DeviceRequest.toPresentationBuilderCredentialSets(): List<PresentationBuilderCredentialSet> {
    val hasUseCases = deviceRequestInfo?.value?.useCases != null
    return requestedUseCases.map { useCase ->
        PresentationBuilderCredentialSet(
            required = useCase.mandatory,
            options = useCase.documentSets.map { set -> set.map { DocRequestId(it.toInt()).toQueryKey() } },
            purposeHints = if (hasUseCases) useCase.purposeHints.orEmpty() else null,
        )
    }
}

/** The key of the query of a document request in the selection flow. */
fun DocRequestId.toQueryKey(): String = index.toString()

/**
 * The selection flow of an ISO device request: query keys are the positions of the document requests, see
 * [toQueryKey], and the sets the use cases of VC-K, i.e. one mandatory use case of all document requests if the
 * request has none.
 */
fun IsoDeviceRetrievalMatchingResult<*>.toPresentationBuilderRequest(
    relyingPartyValidation: RelyingPartyValidationUi?,
): PresentationBuilderRequest {
    val deviceRequest = presentationRequest.deviceRequest
    return PresentationBuilderRequest(
        credentialSets = matchingResult.useCases.map { useCase ->
            PresentationBuilderCredentialSet(
                required = useCase.mandatory,
                options = useCase.documentSets.map { set -> set.docRequestIds.map { it.toQueryKey() } },
                purposeHints = useCase.purposeHints,
            )
        },
        queries = deviceRequest.docRequests.withIndex().associate { (index, docRequest) ->
            val id = DocRequestId(index)
            id.toQueryKey() to PresentationBuilderQuery(
                allowsMultiple = deviceRequest.itemsRequest(id).requestInfo?.uniqueDocSetRequired == false,
                isSatisfiable = matchingResult.docRequestMatches[id].orEmpty().isNotEmpty(),
                zkMode = docRequest.zkMode(),
                allowedAttributes = relyingPartyValidation.unregisteredAttributes {
                    (it as? WrpCredentialRequest.WrpDocRequest)?.query == docRequest
                },
                loadConsentData = { docRequest.extractConsentData() },
            )
        },
    )
}

private fun RelyingPartyValidationUi?.unregisteredAttributes(
    isRequest: (WrpCredentialRequest) -> Boolean,
): RequestCredentialAttributesValidity? =
    this?.unregisteredRequests?.firstOrNull { isRequest(it.request) }?.validity?.credentialAttributesValidity

/** What the user confirmed in the selection flow of a [PresentationBuilderRequest]. */
data class PresentationBuilderSelection(
    /** The indices of the chosen credentials by query key. */
    val submissionIndices: Map<String, Set<UInt>>,
    /**
     * The index of the option the user chose of a credential set, by the index of the set in
     * [PresentationBuilderRequest.credentialSets]; `null` for an optional set the user chose not to present. A set the
     * user was not asked about, e.g. as it has one option only or as earlier choices satisfy it, has no entry.
     */
    val credentialSetOptions: Map<UInt, UInt?>,
) {
    /** The keys of the queries the user chose credentials for, which the final page shows. */
    val chosenQueryKeys: Set<String>
        get() = submissionIndices.filterValues { it.isNotEmpty() }.keys

    /**
     * The option of each credential set to present, as the protocol names them, of [credentialSets] in the order of
     * [PresentationBuilderRequest.credentialSets]: the one the user chose, see [credentialSetOptions], or, for a set
     * the user was not asked about, the first one all of whose queries, see [queryKeys], the user chose credentials
     * for.
     */
    fun <CredentialSet, Option> chosenOptions(
        credentialSets: List<CredentialSet>,
        options: (CredentialSet) -> List<Option>,
        queryKeys: (Option) -> List<String>,
    ): Map<CredentialSet, Option> = credentialSets.withIndex().mapNotNull { (index, credentialSet) ->
        val key = index.toUInt()
        if (key in credentialSetOptions) {
            credentialSetOptions[key]?.let { option ->
                options(credentialSet).getOrNull(option.toInt())
                    ?: throw IllegalArgumentException("The credential set at $index has no option at $option")
            }
        } else {
            options(credentialSet).firstOrNull { option -> queryKeys(option).all { it in chosenQueryKeys } }
        }?.let { credentialSet to it }
    }.toMap()

    /**
     * Fails unless the chosen options present exactly the queries the user chose credentials for, as the final page
     * shows those, so that the user confirms what is presented.
     */
    fun requirePresentsChosenQueries(presentedQueryKeys: Set<String>) {
        require(presentedQueryKeys == chosenQueryKeys) {
            "The chosen options present the queries $presentedQueryKeys, " +
                "but credentials are chosen for $chosenQueryKeys"
        }
    }
}

/**
 * Checks the credentials the user chose for a DCQL query against its credential sets (OpenID4VP 1.0, 6.4.2).
 *
 * The option of each credential set is the one the user chose, or, for a set the user was not asked about, the first
 * one all of whose credential queries the user chose credentials for, see [PresentationBuilderSelection.chosenOptions].
 * VC-K checks that choice of options, e.g. that every required set has one, see
 * [HolderDCQLQueryMatchingResult.toSubmission].
 *
 * Fails unless these options present exactly the credential queries the user chose credentials for, see
 * [PresentationBuilderSelection.requirePresentsChosenQueries].
 */
fun HolderDCQLQueryMatchingResult<*>.checkSelection(
    selection: PresentationBuilderSelection,
): KmmResult<Unit> = catching {
    val options = selection.chosenOptions(
        credentialSets = credentialSets,
        options = { it.options },
        queryKeys = { option -> option.credentialQueryIds.map { it.string } },
    )
    val presented = toSubmission(options).getOrThrow().keys.map { it.string }.toSet()
    selection.requirePresentsChosenQueries(presented)
}

/**
 * The submission of the credentials the user chose for an ISO device request, by the index in
 * [HolderIsoDeviceRetrievalQueryMatchingResult.docRequestMatches] for each document request, see [toQueryKey].
 *
 * The document set of each use case is the one the user chose, or, for a use case the user was not asked about, the
 * first one all of whose document requests the user chose credentials for, see
 * [PresentationBuilderSelection.chosenOptions]. VC-K checks that choice of document sets, e.g. that every mandatory use
 * case and at least one use case is satisfied, and exactly one document set of each (ISO/IEC DIS 18013-5:2026,
 * 10.2.5), and returns the document requests to present, each with the credentials the user chose for it.
 *
 * Fails unless these are exactly the document requests the user chose credentials for, see
 * [PresentationBuilderSelection.requirePresentsChosenQueries].
 */
fun <Credential : Any> HolderIsoDeviceRetrievalQueryMatchingResult<Credential>.toSubmission(
    selection: PresentationBuilderSelection,
): KmmResult<Map<DocRequestId, List<DocRequestSubmissionOption<Credential>>>> = catching {
    val documentSets = selection.chosenOptions(
        credentialSets = useCases,
        options = { it.documentSets },
        queryKeys = { set -> set.docRequestIds.map { it.toQueryKey() } },
    )
    val submission = toSubmission(documentSets).getOrThrow()
    selection.requirePresentsChosenQueries(submission.keys.map { it.toQueryKey() }.toSet())
    submission.mapValues { (id, _) ->
        val matches = docRequestMatches[id].orEmpty()
        selection.submissionIndices[id.toQueryKey()].orEmpty().map { index ->
            matches.getOrNull(index.toInt())
                ?: throw IllegalStateException("No credential at index $index matches document request $id")
        }
    }
}
