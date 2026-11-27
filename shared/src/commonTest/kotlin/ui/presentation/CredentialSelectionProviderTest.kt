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
            ).matchingResult.hasUnsatisfiedDocumentRequest()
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
            ).matchingResult.hasUnsatisfiedDocumentRequest()
        )
    }
}
