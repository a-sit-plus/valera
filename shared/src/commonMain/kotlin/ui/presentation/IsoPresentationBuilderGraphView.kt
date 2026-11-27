package ui.presentation

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import at.asitplus.iso.DocRequestSubmissionOption
import at.asitplus.openid.RequestParametersFrom
import at.asitplus.wallet.app.common.TrustListService
import at.asitplus.wallet.app.common.relyingParty.RelyingPartyValidationUi
import at.asitplus.wallet.lib.agent.IsoDeviceRetrievalMatchingResult
import at.asitplus.wallet.lib.agent.SubjectCredentialStore
import kotlinx.coroutines.flow.StateFlow
import ui.composables.IsoDocRequestSubmissionSelectionOption
import ui.models.CredentialFreshnessValidationStateUiModel
import ui.viewmodels.authentication.CredentialPresentationSubmissions
import ui.viewmodels.authentication.IsoDeviceRequestCredentialSubmissions

/**
 * Lets the user choose the use cases of an ISO device request and the credentials for their document requests, with
 * the selection flow DCQL queries use, see [toPresentationBuilderRequest], and submits them, see [toSubmission].
 * Only credentials that match a document request are offered for it.
 */
@ExperimentalMaterial3Api
@Composable
fun IsoPresentationBuilderGraphView(
    title: String,
    authenticateAtRelyingParty: Boolean,
    serviceProviderLocalizedName: String?,
    serviceProviderLocalizedLocation: String,
    matchingResult: IsoDeviceRetrievalMatchingResult<SubjectCredentialStore.StoreEntry>,
    /** The freshness of each credential of [matchingResult], in the same order. */
    credentialFreshnessProviders: List<StateFlow<CredentialFreshnessValidationStateUiModel>>,
    onClickLogo: () -> Unit,
    onError: (Throwable) -> Unit,
    onNavigateUp: () -> Unit,
    onSubmit: (CredentialPresentationSubmissions<SubjectCredentialStore.StoreEntry>) -> Unit,
    trustListService: TrustListService,
    /** The request of the relying party, `null` for proximity presentations. */
    request: RequestParametersFrom<*>?,
    relyingPartyValidation: RelyingPartyValidationUi? = null,
    /** Whether the first page shows the details of [relyingPartyValidation], as no start page has shown them. */
    showRelyingPartyValidation: Boolean = false,
) {
    val presentationRequest = remember(matchingResult, relyingPartyValidation) {
        matchingResult.toPresentationBuilderRequest(relyingPartyValidation)
    }
    val selectableCredentialSubmissionCards = remember(matchingResult, credentialFreshnessProviders, trustListService) {
        val freshnessByCredential = matchingResult.matchingResult.credentials.zip(credentialFreshnessProviders).toMap()
        matchingResult.matchingResult.docRequestMatches.entries.associate { (id, options) ->
            id.toQueryKey() to options.map { option ->
                isoCredentialSubmissionCard(
                    option = option,
                    freshnessState = requireNotNull(freshnessByCredential[option.credential]) {
                        "No freshness of a credential matching document request $id"
                    },
                    trustListService = trustListService,
                )
            }
        }
    }
    DCQLPresentationBuilderGraphView(
        title = title,
        authenticateAtRelyingParty = authenticateAtRelyingParty,
        serviceProviderLocalizedName = serviceProviderLocalizedName,
        serviceProviderLocalizedLocation = serviceProviderLocalizedLocation,
        presentationRequest = presentationRequest,
        onClickLogo = onClickLogo,
        selectableCredentialSubmissionCards = selectableCredentialSubmissionCards,
        onError = onError,
        onNavigateUp = onNavigateUp,
        onSubmit = { selectedIndices ->
            matchingResult.matchingResult.toSubmission(selectedIndices)
                .onSuccess { onSubmit(IsoDeviceRequestCredentialSubmissions(it)) }
                .onFailure(onError)
        },
        trustListService = trustListService,
        request = request,
        relyingPartyValidation = relyingPartyValidation,
        submissionError = { selectedIndices ->
            matchingResult.matchingResult.toSubmission(selectedIndices).exceptionOrNull()
        },
        showRelyingPartyValidation = showRelyingPartyValidation,
    )
}

private fun isoCredentialSubmissionCard(
    option: DocRequestSubmissionOption<SubjectCredentialStore.StoreEntry>,
    freshnessState: StateFlow<CredentialFreshnessValidationStateUiModel>,
    trustListService: TrustListService,
) = object : SelectableCredentialSubmissionCard {
    @Composable
    override fun invoke(
        isSelected: Boolean,
        allowMultiSelection: Boolean,
        onToggleSelection: (() -> Unit)?,
        onLoadingChanged: (Boolean) -> Unit,
        onError: (Throwable) -> Unit,
    ) {
        IsoDocRequestSubmissionSelectionOption(
            isSelected = isSelected,
            onToggleSelection = onToggleSelection,
            allowMultiSelection = allowMultiSelection,
            option = option,
            freshnessState = freshnessState,
            trustListService = trustListService,
            onLoadingChanged = onLoadingChanged,
            onError = onError,
        )
    }

    override val credentialFreshnessSummary = freshnessState
    override val matchingException: Throwable? = null
}
