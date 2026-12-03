package ui.presentation

import at.asitplus.KmmResult
import at.asitplus.iso.DocRequestId
import at.asitplus.iso.UseCase
import at.asitplus.openid.dcql.DCQLCredentialQueryMatchingResult
import at.asitplus.openid.dcql.DCQLQuery
import at.asitplus.openid.dcql.DCQLQueryMatchingResult
import at.asitplus.wallet.lib.agent.DCQLMatchingResult
import at.asitplus.wallet.lib.agent.HolderDCQLQueryMatchingResult
import at.asitplus.wallet.lib.data.CredentialPresentationRequest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** DCQL queries and ISO device requests share one selection flow, see [PresentationBuilderRequest]. */
class PresentationBuilderRequestTest {

    @Test
    fun asksForTheCredentialSetsOfADcqlQuery() {
        val query = Json.decodeFromString<DCQLQuery>(
            """
            {
              "credentials": [
                { "id": "pid", "format": "dc+sd-jwt", "meta": { "vct_values": ["urn:eudi:pid:1"] }, "multiple": true },
                { "id": "mdl", "format": "mso_mdoc", "meta": { "doctype_value": "org.iso.18013.5.1.mDL" } }
              ],
              "credential_sets": [
                { "options": [ ["pid"], ["mdl"] ] },
                { "options": [ ["mdl"] ], "required": false }
              ]
            }
            """.trimIndent()
        )
        val matching = DCQLMatchingResult(
            presentationRequest = CredentialPresentationRequest.DCQLRequest(query),
            matchingResult = HolderDCQLQueryMatchingResult(
                dcqlQueryMatchingResult = DCQLQueryMatchingResult(
                    query.credentials.associate { credentialQuery ->
                        credentialQuery.id to listOf(
                            if (credentialQuery.id.string == "pid") {
                                KmmResult.success(DCQLCredentialQueryMatchingResult.AllClaimsMatchingResult)
                            } else {
                                KmmResult.failure(IllegalArgumentException("No match"))
                            }
                        )
                    }
                ),
                credentials = listOf("pid"),
                dcqlQuery = query,
            ),
        )

        val request = matching.toPresentationBuilderRequest(relyingPartyValidation = null)

        assertEquals(
            listOf(
                PresentationBuilderCredentialSet(required = true, options = listOf(listOf("pid"), listOf("mdl"))),
                PresentationBuilderCredentialSet(required = false, options = listOf(listOf("mdl"))),
            ),
            request.credentialSets,
        )
        assertEquals(listOf("pid", "mdl"), request.queries.keys.toList())
        assertEquals(setOf("pid"), request.satisfiableQueries)
        assertTrue(request.queries.getValue("pid").allowsMultiple)
        assertFalse(request.queries.getValue("mdl").allowsMultiple)
    }

    @Test
    fun asksForTheUseCasesOfAnIsoDeviceRequest() {
        val ageVerification = mapOf(UseCase.PURPOSE_CONTROLLER_ISO to UseCase.PURPOSE_AGE_VERIFICATION)
        val matching = isoMatchingResult(
            credentials = listOf("credential"),
            matches = listOf(emptyList(), listOf(isoTestMatch(0, "ns", "age_over_18"))),
            useCases = listOf(
                useCase(mandatory = true, listOf(0), listOf(1), purposeHints = ageVerification),
                useCase(mandatory = false, listOf(0, 1)),
            ),
            multipleAllowed = setOf(1),
        )

        val request = matching.toPresentationBuilderRequest(relyingPartyValidation = null)

        assertEquals(
            listOf(
                PresentationBuilderCredentialSet(
                    required = true,
                    options = listOf(listOf("0"), listOf("1")),
                    purposeHints = ageVerification,
                ),
                PresentationBuilderCredentialSet(
                    required = false,
                    options = listOf(listOf("0", "1")),
                    purposeHints = emptyMap(),
                ),
            ),
            request.credentialSets,
        )
        assertEquals(setOf("1"), request.satisfiableQueries)
        assertFalse(request.queries.getValue("0").allowsMultiple)
        assertTrue(request.queries.getValue("1").allowsMultiple)
    }

    /** Without use cases, every document request is asked for, as one mandatory use case of all of them. */
    @Test
    fun asksForEveryDocumentRequestWithoutUseCases() {
        val matching = isoMatchingResult(
            credentials = listOf("credential"),
            matches = listOf(listOf(isoTestMatch(0, "ns", "given_name")), listOf(isoTestMatch(0, "ns", "family_name"))),
        )

        val request = matching.toPresentationBuilderRequest(relyingPartyValidation = null)

        assertEquals(1, request.credentialSets.size)
        assertTrue(request.credentialSets.single().required)
        assertEquals(listOf(listOf("0", "1")), request.credentialSets.single().options)
    }

    @Test
    fun submitsTheChosenAlternativeDocumentSetWithTheChosenCredential() {
        val matching = isoMatchingResult(
            credentials = listOf("first", "second"),
            matches = listOf(
                listOf(isoTestMatch(0, "ns", "given_name")),
                listOf(isoTestMatch(0, "ns", "age_over_18"), isoTestMatch(1, "ns", "age_over_18")),
            ),
            useCases = listOf(useCase(mandatory = true, listOf(0), listOf(1))),
        )

        val submission = matching.matchingResult.toSubmission(
            selection(mapOf("1" to setOf(1u)), options = mapOf(0u to 1u))
        ).getOrThrow()

        assertEquals(setOf(DocRequestId(1)), submission.keys)
        assertEquals(listOf("second"), submission.getValue(DocRequestId(1)).map { it.credential })
    }

    @Test
    fun submitsAnOptionalUseCaseOnlyIfChosen() {
        val matching = isoMatchingResult(
            credentials = listOf("credential"),
            matches = listOf(listOf(isoTestMatch(0, "ns", "given_name")), listOf(isoTestMatch(0, "ns", "portrait"))),
            useCases = listOf(useCase(mandatory = true, listOf(0)), useCase(mandatory = false, listOf(1))),
        )

        assertEquals(
            setOf(DocRequestId(0)),
            matching.matchingResult.toSubmission(selection(mapOf("0" to setOf(0u)), options = mapOf(1u to null)))
                .getOrThrow().keys,
        )
        assertEquals(
            setOf(DocRequestId(0), DocRequestId(1)),
            matching.matchingResult.toSubmission(
                selection(mapOf("0" to setOf(0u), "1" to setOf(0u)), options = mapOf(1u to 0u))
            ).getOrThrow().keys,
        )
    }

    @Test
    fun submitsSeveralCredentialsIfTheDocumentRequestAllowsIt() {
        val matching = isoMatchingResult(
            credentials = listOf("first", "second"),
            matches = listOf(listOf(isoTestMatch(0, "ns", "given_name"), isoTestMatch(1, "ns", "given_name"))),
            multipleAllowed = setOf(0),
        )

        val submission = matching.matchingResult.toSubmission(selection(mapOf("0" to setOf(0u, 1u)))).getOrThrow()

        assertEquals(listOf("first", "second"), submission.getValue(DocRequestId(0)).map { it.credential })
    }

    /** At least one use case has to be satisfied, which a choice of "none" for every optional one does not. */
    @Test
    fun rejectsNoUseCaseAtAll() {
        val matching = isoMatchingResult(
            credentials = listOf("credential"),
            matches = listOf(listOf(isoTestMatch(0, "ns", "given_name"))),
            useCases = listOf(useCase(mandatory = false, listOf(0))),
        )

        assertTrue(matching.matchingResult.toSubmission(selection(emptyMap(), options = mapOf(0u to null))).isFailure)
    }

    /** Exactly one document set of a use case has to be satisfied, which choices for other use cases may break. */
    @Test
    fun rejectsChoicesSatisfyingSeveralDocumentSetsOfOneUseCase() {
        val matching = isoMatchingResult(
            credentials = listOf("credential"),
            matches = listOf(listOf(isoTestMatch(0, "ns", "given_name")), listOf(isoTestMatch(0, "ns", "portrait"))),
            useCases = listOf(useCase(mandatory = true, listOf(0), listOf(1)), useCase(mandatory = true, listOf(1))),
        )

        val result = matching.matchingResult.toSubmission(selection(mapOf("0" to setOf(0u), "1" to setOf(0u))))

        assertTrue(result.isFailure)
        assertNull(matching.matchingResult.toSubmission(selection(mapOf("1" to setOf(0u)))).exceptionOrNull())
    }

    /**
     * The document set the user chose for a use case is presented, also if the document requests chosen for another
     * use case satisfy an earlier one: with `[A]` or `[B]`, and `[C]` or `[A, D]`, choosing `[B]` and `[A, D]` presents
     * `A, B, D`, which satisfies both document sets of the first use case, instead of `A, D` without `B`.
     */
    @Test
    fun keepsTheChosenDocumentSetIfOtherChoicesSatisfyAnEarlierOne() {
        val matching = isoMatchingResult(
            credentials = listOf("credential"),
            matches = listOf(
                listOf(isoTestMatch(0, "ns", "a")),
                listOf(isoTestMatch(0, "ns", "b")),
                listOf(isoTestMatch(0, "ns", "c")),
                listOf(isoTestMatch(0, "ns", "d")),
            ),
            useCases = listOf(
                useCase(mandatory = true, listOf(0), listOf(1)),
                useCase(mandatory = true, listOf(2), listOf(0, 3)),
            ),
        )
        val chosenB = selection(
            mapOf("1" to setOf(0u), "0" to setOf(0u), "3" to setOf(0u)),
            options = mapOf(0u to 1u, 1u to 1u),
        )
        val chosenA = selection(mapOf("0" to setOf(0u), "3" to setOf(0u)), options = mapOf(0u to 0u, 1u to 1u))

        assertTrue(matching.matchingResult.toSubmission(chosenB).isFailure)
        assertEquals(
            setOf(DocRequestId(0), DocRequestId(3)),
            matching.matchingResult.toSubmission(chosenA).getOrThrow().keys,
        )
    }

    /** The final page shows every document request credentials are chosen for, so each one has to be presented. */
    @Test
    fun rejectsCredentialsChosenOutsideTheChosenDocumentSets() {
        val matching = isoMatchingResult(
            credentials = listOf("credential"),
            matches = listOf(listOf(isoTestMatch(0, "ns", "given_name")), listOf(isoTestMatch(0, "ns", "portrait"))),
            useCases = listOf(useCase(mandatory = true, listOf(0), listOf(1))),
        )

        val result = matching.matchingResult.toSubmission(
            selection(mapOf("0" to setOf(0u), "1" to setOf(0u)), options = mapOf(0u to 0u))
        )

        assertTrue(result.isFailure)
    }

    private fun selection(submissionIndices: Map<String, Set<UInt>>, options: Map<UInt, UInt?> = emptyMap()) =
        PresentationBuilderSelection(submissionIndices = submissionIndices, credentialSetOptions = options)
}
