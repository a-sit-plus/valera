package ui.presentation

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import at.asitplus.iso.DocRequestSubmissionOption
import at.asitplus.wallet.app.common.TrustListService
import at.asitplus.wallet.app.common.ZkMode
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
    /** How the wallet received the request, e.g. from a reader nearby or a relying party online. */
    type: PresentationType,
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
    relyingPartyValidation: RelyingPartyValidationUi? = null,
    /** Whether the first page shows the relying party, see [RelyingPartyDetails], as no start page has shown it. */
    showRelyingPartyOnFirstPage: Boolean = false,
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
    PresentationSelectionGraphView(
        title = title,
        type = type,
        serviceProviderLocalizedName = serviceProviderLocalizedName,
        serviceProviderLocalizedLocation = serviceProviderLocalizedLocation,
        presentationRequest = presentationRequest,
        onClickLogo = onClickLogo,
        selectableCredentialSubmissionCards = selectableCredentialSubmissionCards,
        onError = onError,
        onNavigateUp = onNavigateUp,
        onSubmit = { selection ->
            matchingResult.matchingResult.toSubmission(selection)
                .onSuccess { onSubmit(IsoDeviceRequestCredentialSubmissions(it)) }
                .onFailure(onError)
        },
        trustListService = trustListService,
        relyingPartyValidation = relyingPartyValidation,
        submissionError = { selection ->
            matchingResult.matchingResult.toSubmission(selection).exceptionOrNull()
        },
        showRelyingPartyOnFirstPage = showRelyingPartyOnFirstPage,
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
        zkMode: ZkMode,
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
            zkMode = zkMode,
        )
    }

    override val credentialFreshnessSummary = freshnessState
}
