package ui.presentation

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
}
