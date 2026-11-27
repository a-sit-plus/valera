package ui.viewmodels.authentication

import at.asitplus.iso.DocRequestId
import at.asitplus.iso.ElementReference
import ui.presentation.isoMatchingResult
import ui.presentation.isoTestMatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AuthenticationSelectionIsoDeviceRequestViewModelTest {

    @Test
    fun submitsOneSelectedCredentialPerDocumentRequest() {
        val matching = isoMatchingResult(
            credentials = listOf("first", "second"),
            matches = listOf(
                listOf(isoTestMatch(0, "ns", "given_name"), isoTestMatch(1, "ns", "given_name")),
                listOf(isoTestMatch(1, "ns", "family_name")),
            ),
        )
        var submitted: CredentialPresentationSubmissions<String>? = null
        val viewModel = AuthenticationSelectionIsoDeviceRequestViewModel(
            credentialMatchingResult = matching,
            confirmSelections = { submitted = it },
            navigateUp = {},
        )
        viewModel.credentialSelection.getValue(0).value = viewModel.requests[0][1]

        viewModel.onNext()
        viewModel.onNext()

        val docRequestSubmissions = (submitted as IsoDeviceRequestCredentialSubmissions<*>).docRequestSubmissions
        assertEquals(listOf(DocRequestId(0), DocRequestId(1)), docRequestSubmissions.keys.toList())
        assertEquals(listOf("second", "second"), docRequestSubmissions.values.map { it.single().credential })
        assertEquals(
            listOf(ElementReference("ns", "given_name"), ElementReference("ns", "family_name")),
            docRequestSubmissions.values.map { it.single().disclosedElements.single() },
        )
    }

    @Test
    fun rejectsAnyDocumentRequestWithoutACompleteMatch() {
        val matching = isoMatchingResult(
            credentials = listOf("credential"),
            matches = listOf(listOf(isoTestMatch(0, "ns", "given_name")), emptyList()),
        )

        assertFailsWith<IllegalStateException> {
            AuthenticationSelectionIsoDeviceRequestViewModel(matching, {}, {})
        }
    }
}
