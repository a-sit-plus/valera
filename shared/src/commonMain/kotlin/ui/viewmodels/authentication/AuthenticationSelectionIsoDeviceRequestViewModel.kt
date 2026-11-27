package ui.viewmodels.authentication

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.SnapshotStateMap
import at.asitplus.iso.DocRequestId
import at.asitplus.iso.DocRequestSubmissionOption
import at.asitplus.wallet.lib.agent.IsoDeviceRetrievalMatchingResult

class AuthenticationSelectionIsoDeviceRequestViewModel<Credential : Any>(
    val credentialMatchingResult: IsoDeviceRetrievalMatchingResult<Credential>,
    val confirmSelections: (CredentialPresentationSubmissions<Credential>) -> Unit,
    val navigateUp: () -> Unit,
) {
    /**
     * One page per document request to present, in the order of the device request: those of the document sets VC-K
     * chooses by default for the use cases of the request (ISO/IEC DIS 18013-5:2026, 10.2.5), i.e. every document
     * request if it has no use cases. Optional use cases and other document sets can not be chosen yet.
     */
    val docRequestIds: List<DocRequestId> = credentialMatchingResult.matchingResult.toDefaultSubmission()
        .getOrElse { throw IllegalStateException("ISO Device Request can not be satisfied", it) }
        .keys.sortedBy { it.index }

    /** The matching credentials of each page, see [docRequestIds]. */
    val requests: List<List<DocRequestSubmissionOption<Credential>>> = docRequestIds.map {
        credentialMatchingResult.matchingResult.docRequestMatches[it].orEmpty()
    }

    val requestIterator = mutableStateOf(0)
    val credentialSelection: SnapshotStateMap<Int, MutableState<DocRequestSubmissionOption<Credential>>> =
        mutableStateMapOf()

    init {
        // Callers route an unsatisfiable request to the no-credential screen; state the precondition here so a
        // future caller that forgets fails on construction instead of indexing an empty list in the view.
        check(requests.isNotEmpty()) { "ISO Device Request has no document request to present" }
        requests.forEachIndexed { requestIndex, matches ->
            val docRequestId = docRequestIds[requestIndex]
            credentialSelection[requestIndex] = mutableStateOf(
                matches.firstOrNull()
                    ?: throw IllegalStateException("ISO document request $docRequestId has no complete match")
            )
        }
    }

    val onBack = {
        if (requestIterator.value > 0) requestIterator.value -= 1 else navigateUp()
    }

    val onNext = {
        if (requestIterator.value < requests.lastIndex) {
            requestIterator.value += 1
        } else {
            val docRequestSubmissions = docRequestIds.withIndex().associate { (requestIndex, docRequestId) ->
                docRequestId to listOf(
                    requireNotNull(credentialSelection[requestIndex]?.value) {
                        "No credential selected for ISO document request $docRequestId"
                    }
                )
            }
            confirmSelections(IsoDeviceRequestCredentialSubmissions(docRequestSubmissions))
        }
    }
}
