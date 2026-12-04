package ui.presentation

import at.asitplus.KmmResult
import at.asitplus.openid.dcql.DCQLCredentialQueryMatchingResult
import at.asitplus.openid.dcql.DCQLQuery
import at.asitplus.openid.dcql.DCQLQueryMatchingResult
import at.asitplus.wallet.lib.agent.HolderDCQLQueryMatchingResult
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CredentialSelectionProviderTest {

    @Test
    fun detectsDocumentRequestsWithoutMatches() {
        assertTrue(
            isoMatchingResult(
                credentials = listOf("credential"),
                matches = listOf(listOf(isoTestMatch(0, "ns", "given_name")), emptyList()),
            ).matchingResult.cannotBeSatisfied()
        )
    }

    @Test
    fun acceptsDocumentRequestsWithMatches() {
        assertFalse(
            isoMatchingResult(
                credentials = listOf("credential"),
                matches = listOf(
                    listOf(isoTestMatch(0, "ns", "given_name")),
                    listOf(isoTestMatch(0, "ns", "family_name")),
                ),
            ).matchingResult.cannotBeSatisfied()
        )
    }

    /** Only the use cases that are mandatory have to be satisfied (ISO/IEC DIS 18013-5:2026, 10.2.5). */
    @Test
    fun acceptsOptionalUseCaseWithoutMatch() {
        assertFalse(
            isoMatchingResult(
                credentials = listOf("credential"),
                matches = listOf(listOf(isoTestMatch(0, "ns", "given_name")), emptyList()),
                useCases = listOf(useCase(mandatory = true, listOf(0)), useCase(mandatory = false, listOf(1))),
            ).matchingResult.cannotBeSatisfied()
        )
    }

    @Test
    fun detectsMandatoryUseCaseWithoutMatch() {
        assertTrue(
            isoMatchingResult(
                credentials = listOf("credential"),
                matches = listOf(listOf(isoTestMatch(0, "ns", "given_name")), emptyList()),
                useCases = listOf(useCase(mandatory = true, listOf(0)), useCase(mandatory = true, listOf(1))),
            ).matchingResult.cannotBeSatisfied()
        )
    }

    /** One document set of a use case suffices, e.g. a second one when the first can not be satisfied. */
    @Test
    fun acceptsAlternativeDocumentSet() {
        assertFalse(
            isoMatchingResult(
                credentials = listOf("credential"),
                matches = listOf(listOf(isoTestMatch(0, "ns", "given_name")), emptyList()),
                useCases = listOf(useCase(mandatory = true, listOf(1), listOf(0))),
            ).matchingResult.cannotBeSatisfied()
        )
    }

    /** Without a mandatory use case, at least one use case has to be satisfied. */
    @Test
    fun detectsOptionalUseCasesWithoutMatch() {
        assertTrue(
            isoMatchingResult(
                credentials = listOf("credential"),
                matches = listOf(listOf(isoTestMatch(0, "ns", "given_name")), emptyList()),
                useCases = listOf(useCase(mandatory = false, listOf(1))),
            ).matchingResult.cannotBeSatisfied()
        )
    }

    /** Without credential sets, every credential query has to be satisfied (OpenID4VP 1.0, 6.4.2). */
    @Test
    fun detectsCredentialQueryWithoutMatch() {
        val matching = dcqlMatchingResult(matchingQueryIds = setOf("a"), credentialSets = null)

        val result = matching.cannotBeSatisfied()

        assertTrue(result)
    }

    /** One option of a required credential set suffices, e.g. a second one when the first can not be satisfied. */
    @Test
    fun acceptsAlternativeCredentialSetOption() {
        val matching = dcqlMatchingResult(
            matchingQueryIds = setOf("b"),
            credentialSets = """[{ "options": [["a"], ["b"]] }]""",
        )

        val result = matching.cannotBeSatisfied()

        assertFalse(result)
    }

    /**
     * The SD-JWT credential queries `a` and `b`, with [credentialSets], and one credential that matches the credential
     * queries in [matchingQueryIds] only.
     */
    private fun dcqlMatchingResult(
        matchingQueryIds: Set<String>,
        credentialSets: String?,
    ): HolderDCQLQueryMatchingResult<String> {
        val sets = credentialSets?.let { ", \"credential_sets\": $it" }.orEmpty()
        val query = Json.decodeFromString<DCQLQuery>(
            """
            {
              "credentials": [
                { "id": "a", "format": "dc+sd-jwt", "meta": { "vct_values": ["urn:test:a"] } },
                { "id": "b", "format": "dc+sd-jwt", "meta": { "vct_values": ["urn:test:b"] } }
              ]$sets
            }
            """.trimIndent()
        )
        return HolderDCQLQueryMatchingResult(
            dcqlQueryMatchingResult = DCQLQueryMatchingResult(
                query.credentials.associate {
                    it.id to listOf(
                        if (it.id.string in matchingQueryIds) {
                            KmmResult.success(DCQLCredentialQueryMatchingResult.AllClaimsMatchingResult)
                        } else {
                            KmmResult.failure(IllegalArgumentException("No match"))
                        }
                    )
                }
            ),
            credentials = listOf("credential"),
            dcqlQuery = query,
        )
    }
}
