package ui.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import at.asitplus.openid.RequestParametersFrom
import at.asitplus.wallet.app.common.TrustListService
import at.asitplus.wallet.app.common.relyingParty.RelyingPartyValidationUi

@ExperimentalMaterial3Api
@Composable
fun DCQLPresentationBuilderGraphView(
    title: String,
    authenticateAtRelyingParty: Boolean,
    serviceProviderLocalizedName: String?,
    serviceProviderLocalizedLocation: String,
    /** The request of a DCQL query or an ISO device request, see [toPresentationBuilderRequest]. */
    presentationRequest: PresentationBuilderRequest,
    onClickLogo: () -> Unit,
    /**
     * This delegates to library users how to display the credential cards, by query key.
     * A library user may also include credentials that did not match and simply not invoke the selection function.
     */
    selectableCredentialSubmissionCards: Map<String, List<SelectableCredentialSubmissionCard>>,
    onError: (Throwable) -> Unit,
    onNavigateUp: () -> Unit,
    /** The indices of the chosen cards by query key. */
    onSubmit: (Map<String, Set<UInt>>) -> Unit,
    trustListService: TrustListService,
    /** The request of the relying party, `null` for proximity presentations. */
    request: RequestParametersFrom<*>?,
    relyingPartyValidation: RelyingPartyValidationUi? = null,
    /** Why the protocol rejects the chosen cards, shown on the final page instead of submitting them. */
    submissionError: (Map<String, Set<UInt>>) -> Throwable? = { null },
    /** Whether the first page shows the details of [relyingPartyValidation], as no start page has shown them. */
    showRelyingPartyValidation: Boolean = false,
) {
    val navigationManager = rememberSaveable(saver = DCQLPresentationBuilderGraphViewNavigationManager.Saver) {
        DCQLPresentationBuilderGraphViewNavigationManager(listOf())
    }

    val selectionStack = navigationManager.selectionStack
    val backState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(state = backState, isBackEnabled = selectionStack.isNotEmpty()) {
        navigationManager.popSelection()
    }

    // for optional credential set queries, 0 represents "none" and all other indices need to subtract 1
    val selectedRequiredCredentialSetQueryOptions = selectionStack.toRequiredCredentialSetQueryOptions()
    val selectedOptionalCredentialSetQueryOptions = selectionStack.toOptionalCredentialSetQueryOptions()
    val selectedSubmissionIndices = selectionStack.toSubmissionIndices()

    // separately tracking confirmations so we know which page to show
    val confirmedSelections = selectionStack.subList(
        0, selectionStack.lastIndexOf(DCQLPresentationBuilderGraphViewModelSelection.ContinueWithSelection) + 1
    )
    val confirmedRequiredCredentialSetQueryOptions = confirmedSelections.toRequiredCredentialSetQueryOptions()
    val confirmedOptionalCredentialSetQueryOptions = confirmedSelections.toOptionalCredentialSetQueryOptions()
    val confirmedSubmissionIndices = confirmedSelections.toSubmissionIndices()

    CommonPresentationPageScaffold(
        title = title,
        onClickLogo = onClickLogo,
        onNavigateUp = {
            navigationManager.popSelectionsUntilConfirmationInclusive {
                onNavigateUp()
            }
        },
    ) {
        Column {
            DCQLPresentationBuilderGraphViewContent(
                authenticateAtRelyingParty = authenticateAtRelyingParty,
                serviceProviderLocalizedLocation = serviceProviderLocalizedLocation,
                serviceProviderLocalizedName = serviceProviderLocalizedName,
                presentationRequest = presentationRequest,
                selectableCredentialSubmissionCards = selectableCredentialSubmissionCards,
                selectedOptionalCredentialSetQueryOptions = selectedOptionalCredentialSetQueryOptions,
                selectedRequiredCredentialSetQueryOptions = selectedRequiredCredentialSetQueryOptions,
                selectedSubmissionIndices = selectedSubmissionIndices,
                confirmedOptionalCredentialSetQueryOptions = confirmedOptionalCredentialSetQueryOptions,
                confirmedRequiredCredentialSetQueryOptions = confirmedRequiredCredentialSetQueryOptions,
                confirmedSubmissionIndices = confirmedSubmissionIndices,
                onSelectSubmissions = { unfulfilledRequestedCredentialQuery, selections ->
                    navigationManager.pushSelection(
                        DCQLPresentationBuilderGraphViewModelSelection.SelectSubmissions(
                            queryIdentifier = unfulfilledRequestedCredentialQuery,
                            submissionIndices = selections
                        )
                    )
                },
                onSelectRequiredCredentialSetQueryOption = { credentialSetQueryIndex, optionIndex ->
                    navigationManager.pushSelection(
                        DCQLPresentationBuilderGraphViewModelSelection.SelectRequiredCredentialSetQueryOption(
                            credentialSetQueryIndex = credentialSetQueryIndex,
                            credentialSetQueryOptionIndex = optionIndex,
                        )
                    )
                },
                onSelectOptionalCredentialSetQueryOption = { credentialSetQueryIndex, optionIndex ->
                    navigationManager.pushSelection(
                        DCQLPresentationBuilderGraphViewModelSelection.SelectOptionalCredentialSetQueryOption(
                            credentialSetQueryIndex = credentialSetQueryIndex,
                            credentialSetQueryOptionIndex = optionIndex,
                        )
                    )
                },
                onContinueWithSelection = {
                    navigationManager.pushSelection(
                        DCQLPresentationBuilderGraphViewModelSelection.ContinueWithSelection
                    )
                },
                onNavigateUp = {
                    navigationManager.popSelectionsUntilConfirmationInclusive {
                        onNavigateUp()
                    }
                },
                errorAction = onError,
                onSubmit = {
                    onSubmit(selectedSubmissionIndices)
                },
                trustListService = trustListService,
                request = request,
                relyingPartyValidation = relyingPartyValidation,
                submissionError = submissionError,
                showRelyingPartyValidation = showRelyingPartyValidation,
            )
        }
    }
}

private fun List<DCQLPresentationBuilderGraphViewModelSelection>.toRequiredCredentialSetQueryOptions() =
    mutableMapOf<UInt, UInt>().apply {
        this@toRequiredCredentialSetQueryOptions.forEach {
            when (it) {
                DCQLPresentationBuilderGraphViewModelSelection.ContinueWithSelection,
                is DCQLPresentationBuilderGraphViewModelSelection.SelectOptionalCredentialSetQueryOption,
                is DCQLPresentationBuilderGraphViewModelSelection.SelectSubmissions -> {
                    // noop
                }

                is DCQLPresentationBuilderGraphViewModelSelection.SelectRequiredCredentialSetQueryOption -> {
                    set(it.credentialSetQueryIndex, it.credentialSetQueryOptionIndex)
                }
            }
        }
    }.toMap()

private fun List<DCQLPresentationBuilderGraphViewModelSelection>.toOptionalCredentialSetQueryOptions() =
    mutableMapOf<UInt, UInt?>().apply {
        this@toOptionalCredentialSetQueryOptions.forEach {
            when (it) {
                DCQLPresentationBuilderGraphViewModelSelection.ContinueWithSelection,
                is DCQLPresentationBuilderGraphViewModelSelection.SelectRequiredCredentialSetQueryOption,
                is DCQLPresentationBuilderGraphViewModelSelection.SelectSubmissions -> {
                    // noop
                }

                is DCQLPresentationBuilderGraphViewModelSelection.SelectOptionalCredentialSetQueryOption -> {
                    set(it.credentialSetQueryIndex, it.credentialSetQueryOptionIndex)
                }
            }
        }
    }.toMap()

private fun List<DCQLPresentationBuilderGraphViewModelSelection>.toSubmissionIndices() =
    mutableMapOf<String, Set<UInt>>().apply {
        this@toSubmissionIndices.forEach {
            when (it) {
                DCQLPresentationBuilderGraphViewModelSelection.ContinueWithSelection,
                is DCQLPresentationBuilderGraphViewModelSelection.SelectRequiredCredentialSetQueryOption,
                is DCQLPresentationBuilderGraphViewModelSelection.SelectOptionalCredentialSetQueryOption -> {
                    // noop
                }

                is DCQLPresentationBuilderGraphViewModelSelection.SelectSubmissions -> {
                    set(it.queryIdentifier, it.submissionIndices)
                }
            }
        }
    }.toMap()

