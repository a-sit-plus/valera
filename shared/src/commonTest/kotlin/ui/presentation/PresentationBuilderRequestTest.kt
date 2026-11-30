package ui.presentation

import at.asitplus.KmmResult
import at.asitplus.iso.DocRequestId
import at.asitplus.iso.UseCase
import at.asitplus.openid.dcql.DCQLCredentialQueryIdentifier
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

    /** The selection shows only the credentials that match a credential query, and chooses by their position. */
    @Test
    fun submitsTheChosenMatchingCredentialOfADcqlQuery() {
        val query = Json.decodeFromString<DCQLQuery>(
            """
            {
              "credentials": [
                { "id": "pid", "format": "dc+sd-jwt", "meta": { "vct_values": ["urn:eudi:pid:1"] } },
                { "id": "mdl", "format": "mso_mdoc", "meta": { "doctype_value": "org.iso.18013.5.1.mDL" } }
              ],
              "credential_sets": [ { "options": [ ["pid"] ] }, { "options": [ ["mdl"] ], "required": false } ]
            }
            """.trimIndent()
        )
        val noMatch = KmmResult.failure<DCQLCredentialQueryMatchingResult>(IllegalArgumentException("No match"))
        val match = KmmResult.success<DCQLCredentialQueryMatchingResult>(
            DCQLCredentialQueryMatchingResult.AllClaimsMatchingResult
        )
        val matching = HolderDCQLQueryMatchingResult(
            dcqlQueryMatchingResult = DCQLQueryMatchingResult(
                mapOf(
                    DCQLCredentialQueryIdentifier("pid") to listOf(noMatch, match, match),
                    DCQLCredentialQueryIdentifier("mdl") to listOf(match, noMatch, noMatch),
                )
            ),
            credentials = listOf("mdl", "first pid", "second pid"),
            dcqlQuery = query,
        )

        val submission = matching.toSubmission(
            selection(mapOf("pid" to setOf(1u), "mdl" to emptySet()), options = mapOf(1u to null))
        ).getOrThrow()

        assertEquals(setOf(DCQLCredentialQueryIdentifier("pid")), submission.keys)
        assertEquals(listOf("second pid"), submission.getValue(DCQLCredentialQueryIdentifier("pid")).map { it.credential })
        assertTrue(matching.toSubmission(selection(mapOf("pid" to setOf(2u)), options = mapOf(1u to null))).isFailure)
        assertTrue(matching.toSubmission(selection(mapOf("unknown" to setOf(0u)))).isFailure)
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

    /** The start page shows the use cases of a request before matching, with purpose hints only if it has use cases. */
    @Test
    fun showsTheUseCasesOfADeviceRequestBeforeMatching() {
        val ageVerification = mapOf(UseCase.PURPOSE_CONTROLLER_ISO to UseCase.PURPOSE_AGE_VERIFICATION)
        val withUseCases = isoMatchingResult(
            credentials = listOf("credential"),
            matches = listOf(emptyList(), emptyList()),
            useCases = listOf(
                useCase(mandatory = true, listOf(0), purposeHints = ageVerification),
                useCase(mandatory = false, listOf(1)),
            ),
        ).presentationRequest.deviceRequest
        val withoutUseCases = isoMatchingResult(
            credentials = listOf("credential"),
            matches = listOf(emptyList(), emptyList()),
        ).presentationRequest.deviceRequest

        assertEquals(
            listOf(
                PresentationBuilderCredentialSet(true, listOf(listOf("0")), purposeHints = ageVerification),
                PresentationBuilderCredentialSet(false, listOf(listOf("1")), purposeHints = emptyMap()),
            ),
            withUseCases.toPresentationBuilderCredentialSets(),
        )
        assertEquals(
            listOf(PresentationBuilderCredentialSet(true, listOf(listOf("0", "1")), purposeHints = null)),
            withoutUseCases.toPresentationBuilderCredentialSets(),
        )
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

    @Test
    fun acceptsTheChosenOptionsOfADcqlQuery() {
        val matching = dcqlMatchingResult(
            credentialQueryIds = listOf("pid", "mdl", "loyalty"),
            credentialSets = """
                [ { "options": [ ["pid"], ["mdl"] ] }, { "options": [ ["loyalty"] ], "required": false } ]
            """,
        )

        assertNull(
            matching.checkSelection(selection(mapOf("mdl" to setOf(0u)), options = mapOf(0u to 1u, 1u to null)))
                .exceptionOrNull()
        )
        assertNull(
            matching.checkSelection(
                selection(mapOf("pid" to setOf(0u), "loyalty" to setOf(0u)), options = mapOf(0u to 0u, 1u to 0u))
            ).exceptionOrNull()
        )
    }

    /** Every required credential set has to be satisfied (OpenID4VP 1.0, 6.4.2). */
    @Test
    fun rejectsADcqlSelectionMissingARequiredSet() {
        val matching = dcqlMatchingResult(
            credentialQueryIds = listOf("pid", "loyalty"),
            credentialSets = """[ { "options": [ ["pid"] ] }, { "options": [ ["loyalty"] ], "required": false } ]""",
        )

        val result = matching.checkSelection(selection(mapOf("loyalty" to setOf(0u)), options = mapOf(1u to 0u)))

        assertTrue(result.isFailure)
    }

    /** The final page shows every credential query credentials are chosen for, so each one has to be presented. */
    @Test
    fun rejectsDcqlCredentialsChosenOutsideTheChosenOptions() {
        val matching = dcqlMatchingResult(
            credentialQueryIds = listOf("pid", "mdl"),
            credentialSets = """[ { "options": [ ["pid"], ["mdl"] ] } ]""",
        )

        val result = matching.checkSelection(
            selection(mapOf("pid" to setOf(0u), "mdl" to setOf(0u)), options = mapOf(0u to 0u))
        )

        assertTrue(result.isFailure)
    }

    /**
     * The option the user chose of a credential set is presented, also if the credential queries chosen for another set
     * satisfy another option of it, which DCQL allows, as a set needs one option satisfied only (OpenID4VP 1.0, 6.4.2).
     */
    @Test
    fun keepsTheChosenDcqlOptionIfOtherChoicesSatisfyAnotherOne() {
        val matching = dcqlMatchingResult(
            credentialQueryIds = listOf("a", "b", "c", "d"),
            credentialSets = """[ { "options": [ ["a"], ["b"] ] }, { "options": [ ["c"], ["a", "d"] ] } ]""",
        )

        val result = matching.checkSelection(
            selection(
                mapOf("b" to setOf(0u), "a" to setOf(0u), "d" to setOf(0u)),
                options = mapOf(0u to 1u, 1u to 1u),
            )
        )

        assertNull(result.exceptionOrNull())
    }

    /** A DCQL query of SD-JWT credential queries, each of which one credential matches, with [credentialSets]. */
    private fun dcqlMatchingResult(
        credentialQueryIds: List<String>,
        credentialSets: String,
    ): HolderDCQLQueryMatchingResult<String> {
        val credentials = credentialQueryIds.joinToString(",") {
            """{ "id": "$it", "format": "dc+sd-jwt", "meta": { "vct_values": ["urn:test:$it"] } }"""
        }
        val query = Json.decodeFromString<DCQLQuery>(
            """{ "credentials": [$credentials], "credential_sets": $credentialSets }"""
        )
        return HolderDCQLQueryMatchingResult(
            dcqlQueryMatchingResult = DCQLQueryMatchingResult(
                query.credentials.associate {
                    it.id to listOf(KmmResult.success(DCQLCredentialQueryMatchingResult.AllClaimsMatchingResult))
                }
            ),
            credentials = listOf("credential"),
            dcqlQuery = query,
        )
    }

    private fun selection(submissionIndices: Map<String, Set<UInt>>, options: Map<UInt, UInt?> = emptyMap()) =
        PresentationBuilderSelection(submissionIndices = submissionIndices, credentialSetOptions = options)
}
