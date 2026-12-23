package ui.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import at.asitplus.wallet.app.common.TrustListService
import at.asitplus.wallet.app.common.relyingParty.RelyingPartyValidationUi

@ExperimentalMaterial3Api
@Composable
fun PresentationSelectionGraphView(
    title: String,
    /** How the wallet received the request, e.g. from a reader nearby or a relying party online. */
    type: PresentationType,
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
    /** The confirmed selection, the same that [submissionError] accepted for the final page. */
    onSubmit: (PresentationBuilderSelection) -> Unit,
    trustListService: TrustListService,
    relyingPartyValidation: RelyingPartyValidationUi? = null,
    /** Why the protocol rejects the confirmed selection, shown on the final page instead of submitting it. */
    submissionError: (PresentationBuilderSelection) -> Throwable? = { null },
    /** Whether the first page shows the relying party, see [RelyingPartyDetails], as no start page has shown it. */
    showRelyingPartyOnFirstPage: Boolean = false,
) {
    val navigationManager = rememberSaveable(saver = PresentationSelectionGraphViewNavigationManager.Saver) {
        PresentationSelectionGraphViewNavigationManager(listOf())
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
        0, selectionStack.lastIndexOf(PresentationSelectionGraphViewModelSelection.ContinueWithSelection) + 1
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
            PresentationSelectionGraphViewContent(
                type = type,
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
                        PresentationSelectionGraphViewModelSelection.SelectSubmissions(
                            queryIdentifier = unfulfilledRequestedCredentialQuery,
                            submissionIndices = selections
                        )
                    )
                },
                onSelectRequiredCredentialSetQueryOption = { credentialSetQueryIndex, optionIndex ->
                    navigationManager.pushSelection(
                        PresentationSelectionGraphViewModelSelection.SelectRequiredCredentialSetQueryOption(
                            credentialSetQueryIndex = credentialSetQueryIndex,
                            credentialSetQueryOptionIndex = optionIndex,
                        )
                    )
                },
                onSelectOptionalCredentialSetQueryOption = { credentialSetQueryIndex, optionIndex ->
                    navigationManager.pushSelection(
                        PresentationSelectionGraphViewModelSelection.SelectOptionalCredentialSetQueryOption(
                            credentialSetQueryIndex = credentialSetQueryIndex,
                            credentialSetQueryOptionIndex = optionIndex,
                        )
                    )
                },
                onContinueWithSelection = {
                    navigationManager.pushSelection(
                        PresentationSelectionGraphViewModelSelection.ContinueWithSelection
                    )
                },
                onNavigateUp = {
                    navigationManager.popSelectionsUntilConfirmationInclusive {
                        onNavigateUp()
                    }
                },
                errorAction = onError,
                onSubmit = onSubmit,
                trustListService = trustListService,
                relyingPartyValidation = relyingPartyValidation,
                submissionError = submissionError,
                showRelyingPartyOnFirstPage = showRelyingPartyOnFirstPage,
            )
        }
    }
}

private fun List<PresentationSelectionGraphViewModelSelection>.toRequiredCredentialSetQueryOptions() =
    mutableMapOf<UInt, UInt>().apply {
        this@toRequiredCredentialSetQueryOptions.forEach {
            when (it) {
                PresentationSelectionGraphViewModelSelection.ContinueWithSelection,
                is PresentationSelectionGraphViewModelSelection.SelectOptionalCredentialSetQueryOption,
                is PresentationSelectionGraphViewModelSelection.SelectSubmissions -> {
                    // noop
                }

                is PresentationSelectionGraphViewModelSelection.SelectRequiredCredentialSetQueryOption -> {
                    set(it.credentialSetQueryIndex, it.credentialSetQueryOptionIndex)
                }
            }
        }
    }.toMap()

private fun List<PresentationSelectionGraphViewModelSelection>.toOptionalCredentialSetQueryOptions() =
    mutableMapOf<UInt, UInt?>().apply {
        this@toOptionalCredentialSetQueryOptions.forEach {
            when (it) {
                PresentationSelectionGraphViewModelSelection.ContinueWithSelection,
                is PresentationSelectionGraphViewModelSelection.SelectRequiredCredentialSetQueryOption,
                is PresentationSelectionGraphViewModelSelection.SelectSubmissions -> {
                    // noop
                }

                is PresentationSelectionGraphViewModelSelection.SelectOptionalCredentialSetQueryOption -> {
                    set(it.credentialSetQueryIndex, it.credentialSetQueryOptionIndex)
                }
            }
        }
    }.toMap()

private fun List<PresentationSelectionGraphViewModelSelection>.toSubmissionIndices() =
    mutableMapOf<String, Set<UInt>>().apply {
        this@toSubmissionIndices.forEach {
            when (it) {
                PresentationSelectionGraphViewModelSelection.ContinueWithSelection,
                is PresentationSelectionGraphViewModelSelection.SelectRequiredCredentialSetQueryOption,
                is PresentationSelectionGraphViewModelSelection.SelectOptionalCredentialSetQueryOption -> {
                    // noop
                }

                is PresentationSelectionGraphViewModelSelection.SelectSubmissions -> {
                    set(it.queryIdentifier, it.submissionIndices)
                }
            }
        }
    }.toMap()

