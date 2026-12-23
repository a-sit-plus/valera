package ui.presentation

import at.asitplus.KmmResult
import at.asitplus.iso.AlternativeDataElementsSet
import at.asitplus.iso.DeviceRequest
import at.asitplus.iso.DocRequest
import at.asitplus.iso.DocRequestId
import at.asitplus.iso.DocRequestInfo
import at.asitplus.iso.ElementReference
import at.asitplus.iso.IsoMdocCredential
import at.asitplus.iso.IssuerSignedItem
import at.asitplus.iso.ItemsRequest
import at.asitplus.iso.ItemsRequestList
import at.asitplus.iso.SingleItemsRequest
import at.asitplus.iso.checkDisclosure
import at.asitplus.iso.findDocRequestMatches
import at.asitplus.openid.dcql.DCQLCredentialQueryIdentifier
import at.asitplus.openid.dcql.DCQLCredentialQueryMatchingResult
import at.asitplus.openid.dcql.DCQLQuery
import at.asitplus.openid.dcql.DCQLQueryMatchingResult
import at.asitplus.signum.indispensable.cosef.io.ByteStringWrapper
import at.asitplus.wallet.app.common.dcapi.DCAPICredentialQuerySelection
import at.asitplus.wallet.lib.agent.DCQLMatchingResult
import at.asitplus.wallet.lib.agent.HolderDCQLQueryMatchingResult
import at.asitplus.wallet.lib.agent.HolderIsoDeviceRetrievalQueryMatchingResult
import at.asitplus.wallet.lib.agent.IsoDeviceRetrievalMatchingResult
import at.asitplus.wallet.lib.data.CredentialPresentationRequest
import io.github.z4kn4fein.semver.Version
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The credentials selected by the system through the DC API may match several credential queries, e.g. the
 * alternative options of one credential set, but must be presented once only, for the query the system selected; for
 * ISO device requests, for the document request the system selected.
 */
class FixedDcApiSubmissionsTest {

    // As requested by eid.egiz.gv.at: one PID as SD-JWT or ISO mdoc, each with two alternative queries
    private val alternativePidQueries = Json.decodeFromString<DCQLQuery>(
        """
        {
          "credentials": [
            { "id": "sd-jwt-1", "format": "dc+sd-jwt", "meta": { "vct_values": ["urn:eudi:pid:1"] } },
            { "id": "sd-jwt-2", "format": "dc+sd-jwt", "meta": { "vct_values": ["urn:eudi:pid:1"] } },
            { "id": "mdoc-1", "format": "mso_mdoc", "meta": { "doctype_value": "eu.europa.ec.eudi.pid.1" } },
            { "id": "mdoc-2", "format": "mso_mdoc", "meta": { "doctype_value": "eu.europa.ec.eudi.pid.1" } }
          ],
          "credential_sets": [
            { "options": [ ["sd-jwt-1"], ["sd-jwt-2"], ["mdoc-1"], ["mdoc-2"] ] }
          ]
        }
        """.trimIndent()
    )

    @Test
    fun submitsCredentialForSelectedQueryOnly() {
        val submissions = alternativePidQueries.matching(
            credentials = listOf("mdoc", "other mdoc"),
            matchingQueries = setOf("mdoc-1", "mdoc-2"),
        ).toFixedDcApiSubmissions(listOf(DCAPICredentialQuerySelection("mdoc", "mdoc-2"))) { it }.getOrThrow()

        assertEquals(setOf(DCQLCredentialQueryIdentifier("mdoc-2")), submissions.keys)
        assertEquals(listOf("mdoc"), submissions.values.single().map { it.credential })
    }

    @Test
    fun failsForSelectedQueryNotSatisfiedByCredential() {
        val result = alternativePidQueries.matching(
            credentials = listOf("mdoc"),
            matchingQueries = setOf("mdoc-1"),
        ).toFixedDcApiSubmissions(listOf(DCAPICredentialQuerySelection("mdoc", "mdoc-2"))) { it }

        assertTrue(result.isFailure)
    }

    @Test
    fun failsForSelectedUnknownQuery() {
        val result = alternativePidQueries.matching(
            credentials = listOf("mdoc"),
            matchingQueries = setOf("mdoc-1"),
        ).toFixedDcApiSubmissions(listOf(DCAPICredentialQuerySelection("mdoc", "unknown"))) { it }

        assertTrue(result.isFailure)
    }

    @Test
    fun failsForSelectedUnavailableCredential() {
        val result = alternativePidQueries.matching(
            credentials = listOf("mdoc"),
            matchingQueries = setOf("mdoc-1"),
        ).toFixedDcApiSubmissions(listOf(DCAPICredentialQuerySelection("other mdoc", "mdoc-1"))) { it }

        assertTrue(result.isFailure)
    }

    @Test
    fun submitsSdJwtForSelectedOneOfAlternativeQueries() {
        val dcqlQuery = Json.decodeFromString<DCQLQuery>(
            """
            {
              "credentials": [
                { "id": "sd-jwt-1", "format": "dc+sd-jwt", "meta": { "vct_values": ["urn:eudi:pid:1"] } },
                { "id": "sd-jwt-2", "format": "dc+sd-jwt", "meta": { "vct_values": ["urn:eudi:pid:1"] } }
              ],
              "credential_sets": [
                { "options": [ ["sd-jwt-1"], ["sd-jwt-2"] ] }
              ]
            }
            """.trimIndent()
        )

        // The matcher lists the PID once per query, the user selected the entry of the second one
        val submissions = dcqlQuery.matching(
            credentials = listOf("sd-jwt"),
            matchingQueries = setOf("sd-jwt-1", "sd-jwt-2"),
        ).toFixedDcApiSubmissions(listOf(DCAPICredentialQuerySelection("sd-jwt", "sd-jwt-2"))) { it }.getOrThrow()

        assertEquals(setOf(DCQLCredentialQueryIdentifier("sd-jwt-2")), submissions.keys)
        assertEquals(listOf("sd-jwt"), submissions.values.single().map { it.credential })
    }

    @Test
    fun submitsSdJwtForEachOfRequiredQueries() {
        // Without credential sets, both queries are required, and the matcher offers a set with one slot per query
        val submissions = requiredSdJwtQueries.matching(
            credentials = listOf("sd-jwt"),
            matchingQueries = setOf("sd-jwt-1", "sd-jwt-2"),
        ).toFixedDcApiSubmissions(
            listOf(
                DCAPICredentialQuerySelection("sd-jwt", "sd-jwt-1"),
                DCAPICredentialQuerySelection("sd-jwt", "sd-jwt-2"),
            )
        ) { it }.getOrThrow()

        assertEquals(setOf("sd-jwt-1", "sd-jwt-2").map { DCQLCredentialQueryIdentifier(it) }.toSet(), submissions.keys)
        submissions.values.forEach { assertEquals(listOf("sd-jwt"), it.map { it.credential }) }
    }

    @Test
    fun failsForSelectionMissingRequiredSdJwtQuery() {
        // A Credential Manager runtime without sets lets the user select a single entry only
        val result = requiredSdJwtQueries.matching(
            credentials = listOf("sd-jwt"),
            matchingQueries = setOf("sd-jwt-1", "sd-jwt-2"),
        ).toFixedDcApiSubmissions(listOf(DCAPICredentialQuerySelection("sd-jwt", "sd-jwt-1"))) { it }

        assertTrue(result.isFailure)
    }

    private val requiredSdJwtQueries = Json.decodeFromString<DCQLQuery>(
        """
        {
          "credentials": [
            { "id": "sd-jwt-1", "format": "dc+sd-jwt", "meta": { "vct_values": ["urn:eudi:pid:1"] } },
            { "id": "sd-jwt-2", "format": "dc+sd-jwt", "meta": { "vct_values": ["urn:eudi:pid:1"] } }
          ]
        }
        """.trimIndent()
    )

    @Test
    fun submitsOnlyFirstSatisfiableOptionOfCredentialSetWithoutSelectedQueries() {
        val dcqlQuery = alternativePidQueries
        val submissions = dcqlQuery.matching(
            credentials = listOf("selected mdoc"),
            matchingQueries = setOf("mdoc-1", "mdoc-2"),
        ).toFixedDcApiSubmissions(emptyList()) { it }.getOrThrow()

        assertEquals(setOf(DCQLCredentialQueryIdentifier("mdoc-1")), submissions.keys)
        assertEquals(listOf("selected mdoc"), submissions.values.single().map { it.credential })
    }

    @Test
    fun submitsEveryQueryWithoutCredentialSets() {
        val dcqlQuery = Json.decodeFromString<DCQLQuery>(
            """
            {
              "credentials": [
                { "id": "pid", "format": "mso_mdoc", "meta": { "doctype_value": "eu.europa.ec.eudi.pid.1" } },
                { "id": "mdl", "format": "mso_mdoc", "meta": { "doctype_value": "org.iso.18013.5.1.mDL" } }
              ]
            }
            """.trimIndent()
        )

        val submissions = dcqlQuery.matching(
            credentials = listOf("selected credential"),
            matchingQueries = setOf("pid", "mdl"),
        ).toFixedDcApiSubmissions(emptyList()) { it }.getOrThrow()

        assertEquals(setOf("pid", "mdl").map { DCQLCredentialQueryIdentifier(it) }.toSet(), submissions.keys)
    }

    @Test
    fun failsWithoutMatchForRequiredQuery() {
        val dcqlQuery = Json.decodeFromString<DCQLQuery>(
            """
            {
              "credentials": [
                { "id": "pid", "format": "mso_mdoc", "meta": { "doctype_value": "eu.europa.ec.eudi.pid.1" } },
                { "id": "mdl", "format": "mso_mdoc", "meta": { "doctype_value": "org.iso.18013.5.1.mDL" } }
              ]
            }
            """.trimIndent()
        )

        val result = dcqlQuery.matching(
            credentials = listOf("selected pid"),
            matchingQueries = setOf("pid"),
        ).toFixedDcApiSubmissions(emptyList()) { it }

        assertTrue(result.isFailure)
    }

    // The Android matcher names the document request at position i of an ISO device request `cred<i>`

    @Test
    fun submitsTheIsoDocumentSetTheSystemSelected() {
        // The picker offered the alternative document set of the use case, e.g. a PID instead of an mDL
        val matching = isoMatchingResult(
            credentials = listOf("mdl", "pid"),
            matches = listOf(listOf(isoTestMatch(0, "ns", "age_over_18")), listOf(isoTestMatch(1, "ns", "age_over_18"))),
            useCases = listOf(useCase(mandatory = true, listOf(0), listOf(1))),
        )

        val submissions = matching.toFixedSubmissions(listOf(DCAPICredentialQuerySelection("pid", "cred1")))
            .getOrThrow()

        assertEquals(setOf(DocRequestId(1)), submissions.keys)
        assertEquals(listOf("pid"), submissions.getValue(DocRequestId(1)).map { it.credential })
    }

    @Test
    fun submitsAnOptionalIsoUseCaseOnlyIfTheSystemSelectedIt() {
        val matching = isoMatchingResult(
            credentials = listOf("pid", "photo id"),
            matches = listOf(listOf(isoTestMatch(0, "ns", "given_name")), listOf(isoTestMatch(1, "ns", "portrait"))),
            useCases = listOf(useCase(mandatory = true, listOf(0)), useCase(mandatory = false, listOf(1))),
        )
        val pid = DCAPICredentialQuerySelection("pid", "cred0")
        val photoId = DCAPICredentialQuerySelection("photo id", "cred1")

        assertEquals(
            setOf(DocRequestId(0)),
            matching.toFixedSubmissions(listOf(pid)).getOrThrow().keys,
        )
        assertEquals(
            setOf(DocRequestId(0), DocRequestId(1)),
            matching.toFixedSubmissions(listOf(pid, photoId)).getOrThrow().keys,
        )
    }

    @Test
    fun failsForIsoSelectionMissingAMandatoryUseCase() {
        val matching = isoMatchingResult(
            credentials = listOf("pid", "photo id"),
            matches = listOf(listOf(isoTestMatch(0, "ns", "given_name")), listOf(isoTestMatch(1, "ns", "portrait"))),
            useCases = listOf(useCase(mandatory = true, listOf(0)), useCase(mandatory = false, listOf(1))),
        )

        assertTrue(matching.toFixedSubmissions(listOf(DCAPICredentialQuerySelection("photo id", "cred1"))).isFailure)
    }

    @Test
    fun failsForIsoSelectionOfACredentialNotMatchingTheDocumentRequest() {
        val matching = isoMatchingResult(
            credentials = listOf("mdl", "pid"),
            matches = listOf(listOf(isoTestMatch(0, "ns", "age_over_18")), listOf(isoTestMatch(1, "ns", "age_over_18"))),
            useCases = listOf(useCase(mandatory = true, listOf(0), listOf(1))),
        )

        assertTrue(matching.toFixedSubmissions(listOf(DCAPICredentialQuerySelection("mdl", "cred1"))).isFailure)
        assertTrue(matching.toFixedSubmissions(listOf(DCAPICredentialQuerySelection("other", "cred1"))).isFailure)
    }

    @Test
    fun failsForIsoSelectionOfAnUnknownDocumentRequest() {
        val matching = isoMatchingResult(
            credentials = listOf("mdl"),
            matches = listOf(listOf(isoTestMatch(0, "ns", "age_over_18"))),
        )

        listOf("cred1", "cred-1", "credential", "mdl").forEach { query ->
            assertTrue(matching.toFixedSubmissions(listOf(DCAPICredentialQuerySelection("mdl", query))).isFailure)
        }
    }

    @Test
    fun submitsSeveralIsoDocumentsOnlyIfTheDocumentRequestAllowsIt() {
        val selections = listOf(
            DCAPICredentialQuerySelection("first", "cred0"),
            DCAPICredentialQuerySelection("second", "cred0"),
        )
        val matches = listOf(listOf(isoTestMatch(0, "ns", "given_name"), isoTestMatch(1, "ns", "given_name")))

        val allowed = isoMatchingResult(listOf("first", "second"), matches, multipleAllowed = setOf(0))
        assertEquals(
            listOf("first", "second"),
            allowed.toFixedSubmissions(selections).getOrThrow().getValue(DocRequestId(0)).map { it.credential },
        )
        val unique = isoMatchingResult(listOf("first", "second"), matches)
        assertTrue(unique.toFixedSubmissions(selections).isFailure)
    }

    @Test
    fun submitsTheDefaultIsoSubmissionWithoutSelectedQueries() {
        val matching = isoMatchingResult(
            credentials = listOf("mdl", "pid"),
            matches = listOf(listOf(isoTestMatch(0, "ns", "age_over_18")), listOf(isoTestMatch(1, "ns", "age_over_18"))),
            useCases = listOf(useCase(mandatory = true, listOf(0), listOf(1))),
        )

        assertEquals(setOf(DocRequestId(0)), matching.toFixedSubmissions(emptyList()).getOrThrow().keys)
    }

    @Test
    fun disclosesTheIsoAlternativesTheSystemShowed() {
        // A with the alternative [B], B with the alternative [C]: the picker shows the first available choice of each
        // requested data element, A and B, while VC-K may prefer A and C, as A and B contain all of the choice [B]
        val itemsRequest = itemsRequestWithAlternatives(
            requested = listOf("A", "B"),
            alternatives = mapOf("A" to listOf(listOf("B")), "B" to listOf(listOf("C"))),
        )
        val available = elements("A", "B", "C")
        val matching = alternativesMatching(itemsRequest, available)

        val disclosed = matching.toFixedSubmissions(listOf(DCAPICredentialQuerySelection("cred", "cred0")), available)
            .getOrThrow().getValue(DocRequestId(0)).single().disclosedElements

        assertEquals(elements("A", "B").toList(), disclosed)
        itemsRequest.checkDisclosure(credential(available), disclosed.toSet()).getOrThrow()
    }

    @Test
    fun disclosesTheIsoAlternativeTheSystemShowedNextToARequestedElement() {
        // The example of VC-K: without family_name, the picker shows given_name and full_name, while VC-K may choose
        // full_name only
        val itemsRequest = itemsRequestWithAlternatives(
            requested = listOf("given_name", "family_name"),
            alternatives = mapOf(
                "given_name" to listOf(listOf("full_name")),
                "family_name" to listOf(listOf("full_name")),
            ),
        )
        val available = elements("given_name", "full_name")
        val matching = alternativesMatching(itemsRequest, available)

        val disclosed = matching.toFixedSubmissions(listOf(DCAPICredentialQuerySelection("cred", "cred0")), available)
            .getOrThrow().getValue(DocRequestId(0)).single().disclosedElements

        assertEquals(elements("given_name", "full_name").toList(), disclosed)
        itemsRequest.checkDisclosure(credential(available), disclosed.toSet()).getOrThrow()
    }

    @Test
    fun showsTheFirstAvailableIsoAlternativeOfEachRequestedElementOnce() {
        val itemsRequest = itemsRequestWithAlternatives(
            requested = listOf("A", "B", "D"),
            alternatives = mapOf("A" to listOf(listOf("X", "Y"), listOf("C")), "B" to listOf(listOf("C"))),
        )

        assertEquals(
            elements("C", "D").toList(),
            itemsRequest.dataElementsShownByAndroidMatcher(elements("X", "C", "D")),
        )
        assertEquals(
            elements("X", "Y", "B", "D").toList(),
            itemsRequest.dataElementsShownByAndroidMatcher(elements("X", "Y", "B", "C", "D")),
        )
        assertTrue(runCatching { itemsRequest.dataElementsShownByAndroidMatcher(elements("A", "B")) }.isFailure)
    }

    private fun elements(vararg names: String) = names.mapTo(linkedSetOf()) { ElementReference("ns", it) }

    private fun itemsRequestWithAlternatives(
        requested: List<String>,
        alternatives: Map<String, List<List<String>>>,
    ) = ItemsRequest(
        docType = "org.example.synthetic",
        namespaces = mapOf("ns" to ItemsRequestList(requested.map { SingleItemsRequest(it, false) })),
        requestInfo = DocRequestInfo(
            alternativeDataElements = alternatives.map { (element, sets) ->
                AlternativeDataElementsSet(
                    requestedElement = ElementReference("ns", element),
                    alternativeElementSets = sets.map { set -> set.map { ElementReference("ns", it) } },
                )
            },
        ),
    )

    private fun credential(available: Set<ElementReference>) = IsoMdocCredential(
        docType = "org.example.synthetic",
        issuerSignedItems = available.withIndex().associate { (digestId, element) ->
            element to IssuerSignedItem(
                digestId = digestId.toUInt(),
                random = byteArrayOf(digestId.toByte()),
                elementIdentifier = element.dataElementIdentifier,
                elementValue = "value",
            )
        },
        authorityKeyIdentifiers = emptyList(),
    )

    /** The credential `cred`, which has the data elements [available], matched by VC-K against [itemsRequest]. */
    private fun alternativesMatching(
        itemsRequest: ItemsRequest,
        available: Set<ElementReference>,
    ): IsoDeviceRetrievalMatchingResult<String> {
        val deviceRequest = DeviceRequest(
            parsedVersion = Version(1, 0),
            docRequests = arrayOf(DocRequest(itemsRequest = ByteStringWrapper(itemsRequest))),
        )
        return IsoDeviceRetrievalMatchingResult(
            presentationRequest = CredentialPresentationRequest.IsoDeviceRetrieval(deviceRequest),
            matchingResult = HolderIsoDeviceRetrievalQueryMatchingResult(
                deviceRequestMatchingResult = deviceRequest.findDocRequestMatches(listOf(credential(available))),
                credentials = listOf("cred"),
                deviceRequest = deviceRequest,
            ),
        )
    }

    /**
     * The fixed submission of these synthetic credentials, each of which has the data elements [available], or else
     * those matched for it.
     */
    private fun IsoDeviceRetrievalMatchingResult<String>.toFixedSubmissions(
        selections: List<DCAPICredentialQuerySelection>,
        available: Set<ElementReference>? = null,
    ) = toFixedDcApiSubmissions(
        credentialQuerySelections = selections,
        dcApiId = { it },
        issuerSignedElements = { credential ->
            available ?: matchingResult.docRequestMatches.values.flatten().filter { it.credential == credential }
                .flatMapTo(linkedSetOf()) { it.disclosedElements }
        },
    )

    /** Matches every credential to each query of [matchingQueries], and to no other query. */
    private fun DCQLQuery.matching(
        credentials: List<String>,
        matchingQueries: Set<String>,
    ) = DCQLMatchingResult(
        presentationRequest = CredentialPresentationRequest.DCQLRequest(this),
        matchingResult = HolderDCQLQueryMatchingResult(
            dcqlQueryMatchingResult = DCQLQueryMatchingResult(
                this.credentials.associate { query ->
                    query.id to credentials.map {
                        if (query.id.string in matchingQueries) {
                            KmmResult.success(DCQLCredentialQueryMatchingResult.AllClaimsMatchingResult)
                        } else {
                            KmmResult.failure(IllegalArgumentException("No match"))
                        }
                    }
                }
            ),
            credentials = credentials,
            dcqlQuery = this,
        ),
    )
}
