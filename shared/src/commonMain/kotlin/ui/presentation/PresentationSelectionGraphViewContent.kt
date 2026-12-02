package ui.presentation

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import at.asitplus.data.NonEmptyList.Companion.toNonEmptyList
import at.asitplus.wallet.app.common.DcqlConsentData
import at.asitplus.wallet.app.common.IsoDeviceRequestConsentData
import at.asitplus.wallet.app.common.QueryConsentData
import at.asitplus.wallet.app.common.TrustListService
import at.asitplus.wallet.app.common.catchingUnlessCancelled
import at.asitplus.wallet.app.common.relyingParty.RelyingPartyValidationUi
import at.asitplus.wallet.app.common.toCredentialQueryUiModel
import ui.composables.toCredentialQueryUiModel
import ui.composables.TrustState

/**
 * This composable displays an appropriate presentation selection view depending on current selections, for DCQL
 * queries and ISO device requests alike, see [PresentationBuilderRequest].
 * The primary goal is to have a simple UI for the user in simple cases - i.e. only ask for credential if there are no
 * credential sets.
 * The secondary goal is to properly deal with the case where a credential query is present in two credential sets.
 *  -> We can only select one credential per credential query, so we probably shouldn't ask the user a second time.
 */
@ExperimentalMaterial3Api
@Composable
fun PresentationSelectionGraphViewContent(
    /** How the wallet received the request, e.g. from a reader nearby or a relying party online. */
    type: PresentationType,
    serviceProviderLocalizedName: String?,
    serviceProviderLocalizedLocation: String,
    presentationRequest: PresentationBuilderRequest,
    /**
     * This delegates to library users how to display the credential cards, by query key.
     * A library user may also include credentials that did not match and simply not invoke the selection function.
     */
    selectableCredentialSubmissionCards: Map<String, List<SelectableCredentialSubmissionCard>>,
    onNavigateUp: () -> Unit,
    errorAction: (Throwable) -> Unit,
    onContinueWithSelection: () -> Unit,
    onSelectSubmissions: (String, Set<UInt>) -> Unit,
    onSelectRequiredCredentialSetQueryOption: (UInt, UInt) -> Unit,
    onSelectOptionalCredentialSetQueryOption: (UInt, UInt?) -> Unit,
    selectedSubmissionIndices: Map<String, Set<UInt>>,
    selectedRequiredCredentialSetQueryOptions: Map<UInt, UInt?>,
    confirmedRequiredCredentialSetQueryOptions: Map<UInt, UInt>,
    confirmedSubmissionIndices: Map<String, Set<UInt>>,
    /** Submits the confirmed selection, which the final page shows. */
    onSubmit: (PresentationBuilderSelection) -> Unit,
    selectedOptionalCredentialSetQueryOptions: Map<UInt, UInt?>,
    confirmedOptionalCredentialSetQueryOptions: Map<UInt, UInt?>,
    trustListService: TrustListService,
    relyingPartyValidation: RelyingPartyValidationUi? = null,
    /** Why the protocol rejects the confirmed selection, shown on the final page instead of submitting it. */
    submissionError: (PresentationBuilderSelection) -> Throwable? = { null },
    /** Whether the first page shows the relying party, see [RelyingPartyDetails], as no start page has shown it. */
    showRelyingPartyOnFirstPage: Boolean = false,
) {
    val credentialSetQueries = presentationRequest.credentialSets
    val satisfiableCredentialQueries = presentationRequest.satisfiableQueries
    val progressCredentialSetQueries = credentialSetQueries.count {
        it.options.any {
            it.all {
                confirmedSubmissionIndices[it]?.isNotEmpty() == true
            }
        }
    }

    PresentationProgressIndicator(
        completedSteps = 1 + progressCredentialSetQueries, // the start page is done, shown or not
        credentialSetCount = credentialSetQueries.size,
    )

    val requiredCredentialQueries = credentialSetQueries.mapIndexedNotNull { index, it ->
        it.takeIf {
            it.required
        }?.options?.reduce { acc, it ->
            acc.intersect(it).toList()
        }
    }.flatten()

    // credentials that are required or chosen through selected credential set queries
    val requestedCredentialQueries = requiredCredentialQueries + credentialSetQueries.mapIndexedNotNull { index, it ->
        confirmedRequiredCredentialSetQueryOptions[index.toUInt()]?.let { selectedOptionIndex ->
            it.options.getOrNull(selectedOptionIndex.toInt())
        } ?: confirmedOptionalCredentialSetQueryOptions[index.toUInt()]?.let { selectedOptionIndex ->
            it.options.getOrNull(selectedOptionIndex.toInt())
        } ?: listOf()
    }.flatten()

    // Resolved in a coroutine: scheme resolution may fetch type metadata when the in-memory
    // scheme index is still cold (fresh process); the progress indicator above bridges the gap.
    val consentData by produceState<Map<String, QueryConsentData>?>(null, presentationRequest) {
        value = catchingUnlessCancelled {
            presentationRequest.queries.mapValues { it.value.loadConsentData() }
        }.onFailure(errorAction).getOrNull()
    }
    // The first page, before anything is confirmed, is the first screen of the presentation if it has no start page
    val isFirstPage = confirmedSubmissionIndices.isEmpty() && confirmedRequiredCredentialSetQueryOptions.isEmpty() &&
        confirmedOptionalCredentialSetQueryOptions.isEmpty()
    val header: @Composable ColumnScope.() -> Unit = if (showRelyingPartyOnFirstPage && isFirstPage) {
        {
            val relyingPartyTrustState = remember(trustListService, type, relyingPartyValidation) {
                type.observeRelyingPartyTrust(trustListService).takeIf { relyingPartyValidation?.outcome == null }
            }?.collectAsState(initial = TrustState.EVALUATING)?.value
            RelyingPartyDetails(
                type = type,
                serviceProviderLogo = null,
                serviceProviderLocalizedName = serviceProviderLocalizedName,
                serviceProviderLocalizedLocation = serviceProviderLocalizedLocation,
                relyingPartyTrustState = relyingPartyTrustState,
                relyingPartyValidation = relyingPartyValidation,
            )
        }
    } else {
        {}
    }

    val credentialQueryUiModels = consentData?.mapValues { (key, data) ->
        // Only requests the registration of the relying party does not cover are marked
        val allowedAttributes = presentationRequest.queries[key]?.allowedAttributes
        when (data) {
            is DcqlConsentData -> data.toCredentialQueryUiModel(allowedAttributes)
            // as the start page shows it, with alternative data elements
            is IsoDeviceRequestConsentData -> data.toCredentialQueryUiModel(type.showsZkMode, allowedAttributes)
        }
    } ?: return

    requestedCredentialQueries.firstOrNull {
        confirmedSubmissionIndices[it]?.isEmpty() ?: true
    }?.let { unconfirmedRequestedCredentialQuery ->
        val credentialQuery = presentationRequest.queries[unconfirmedRequestedCredentialQuery]
            ?: return LaunchedEffect(Unit) {
                errorAction(IllegalStateException("Query `$unconfirmedRequestedCredentialQuery` not found"))
            }
        val credentialQueryUiModel = credentialQueryUiModels[unconfirmedRequestedCredentialQuery]
            ?: return LaunchedEffect(Unit) {
                errorAction(IllegalStateException("No labels for query `$unconfirmedRequestedCredentialQuery`"))
            }
        val selectedIndices = selectedSubmissionIndices[unconfirmedRequestedCredentialQuery] ?: setOf()

        return AuthenticationCredentialQueryCredentialSelection(
            credentialQueryUiModel = credentialQueryUiModel,
            allowMultiSelection = credentialQuery.allowsMultiple,
            selectableCredentialSubmissionCards = selectableCredentialSubmissionCards[unconfirmedRequestedCredentialQuery] ?: listOf(),
            onAbort = onNavigateUp,
            onContinue = onContinueWithSelection.takeIf {
                selectedIndices.isNotEmpty()
            },
            selectedIndices = selectedIndices,
            header = header,
            onSelectIndices = {
                onSelectSubmissions(
                    unconfirmedRequestedCredentialQuery,
                    it,
                )
            }
        )
    }

    credentialSetQueries.withIndex().firstOrNull { (_, it) ->
        it.required && it.options.all {
            it.any {
                confirmedSubmissionIndices[it]?.isNotEmpty() != true
            }
        }
    }?.let { unsatisfiedRequiredCredentialSetQuery ->
        val missingQueriesPerOption = unsatisfiedRequiredCredentialSetQuery.value.options.map {
            it - confirmedSubmissionIndices.filter {
                it.value.isNotEmpty()
            }.keys
        }.toNonEmptyList()

        val selectedOptionIndex =
            selectedRequiredCredentialSetQueryOptions[unsatisfiedRequiredCredentialSetQuery.index.toUInt()]

        return RequiredCredentialSetOptionSelectionPageContent(
            subtitle = unsatisfiedRequiredCredentialSetQuery.value.subtitle(
                index = unsatisfiedRequiredCredentialSetQuery.index,
                count = credentialSetQueries.size,
            ),
            credentialSetQueryOptionUiModels = missingQueriesPerOption.map {
                CredentialSetQueryOptionUiModel(
                    isSatisfiable = it.all {
                        it in satisfiableCredentialQueries
                    },
                    credentialQueries = it.map { identifier ->
                        credentialQueryUiModels[identifier] ?: return LaunchedEffect(Unit) {
                            errorAction(
                                IllegalStateException("Unable to find credential query ui model for id `$identifier`")
                            )
                        }
                    }
                )
            }.toNonEmptyList(),
            onAbort = onNavigateUp,
            onContinue = onContinueWithSelection.takeIf {
                selectedOptionIndex != null
            },
            selectedOptionIndex = selectedOptionIndex,
            onSetSelectedOptionIndex = {
                onSelectRequiredCredentialSetQueryOption(
                    unsatisfiedRequiredCredentialSetQuery.index.toUInt(),
                    it,
                )
            },
            header = header,
        )
    }

    credentialSetQueries.withIndex().firstOrNull { (index, it) ->
        !it.required && it.options.all {
            it.any {
                it !in confirmedSubmissionIndices
            }
        } && index.toUInt() !in confirmedOptionalCredentialSetQueryOptions
    }?.let { nonSelectedOptionalCredentialSetQuery ->
        val missingQueriesPerOption = nonSelectedOptionalCredentialSetQuery.value.options.map {
            it - confirmedSubmissionIndices.filter {
                it.value.isNotEmpty()
            }.keys
        }

        val isAnySelected = nonSelectedOptionalCredentialSetQuery.index.toUInt() in selectedOptionalCredentialSetQueryOptions
        val selectedOptionIndex = selectedOptionalCredentialSetQueryOptions[nonSelectedOptionalCredentialSetQuery.index.toUInt()]

        return OptionalCredentialSetOptionSelectionPageContent(
            subtitle = nonSelectedOptionalCredentialSetQuery.value.subtitle(
                index = nonSelectedOptionalCredentialSetQuery.index,
                count = credentialSetQueries.size,
            ),
            credentialSetQueryOptionUiModels = missingQueriesPerOption.map {
                CredentialSetQueryOptionUiModel(
                    isSatisfiable = it.all {
                        it in satisfiableCredentialQueries
                    },
                    credentialQueries = it.map { identifier ->
                        credentialQueryUiModels[identifier] ?: return LaunchedEffect(Unit) {
                            errorAction(
                                IllegalStateException("Unable to find credential query ui model for id `$identifier`")
                            )
                        }
                    }
                )
            }.toNonEmptyList(),
            onAbort = onNavigateUp,
            onContinue = onContinueWithSelection,
            selectedOptionIndex = selectedOptionIndex,
            onSetSelectedOptionIndex = {
                onSelectOptionalCredentialSetQueryOption(
                    nonSelectedOptionalCredentialSetQuery.index.toUInt(),
                    it,
                )
            },
            isAnySelected = isAnySelected,
            header = header,
        )
    }

    // the final page shows, checks, and submits the same selection
    val confirmedSelection = PresentationBuilderSelection(
        submissionIndices = confirmedSubmissionIndices,
        credentialSetOptions = confirmedRequiredCredentialSetQueryOptions + confirmedOptionalCredentialSetQueryOptions,
    )
    PresentationSelectionFinalizationPageContent(
        type = type,
        serviceProviderLocalizedName = serviceProviderLocalizedName,
        serviceProviderLocalizedLocation = serviceProviderLocalizedLocation,
        trustListService = trustListService,
        relyingPartyValidation = relyingPartyValidation,
        selections = presentationRequest.queries.flatMap { (key, query) ->
            val submissionCards = selectableCredentialSubmissionCards[key].orEmpty()
            confirmedSubmissionIndices[key].orEmpty().mapNotNull { submissionCards.getOrNull(it.toInt()) }
                .map { it to query.zkMode }
        },
        submissionError = remember(confirmedSelection) { submissionError(confirmedSelection) },
        onError = errorAction,
        onAbort = onNavigateUp,
        onSubmit = { onSubmit(confirmedSelection) },
    )
}

/**
 * How far the user is in a presentation, the same on every page: of the start page, a page for each of the
 * [credentialSetCount] sets of the request, and the final page, [completedSteps] are done.
 */
@Composable
fun PresentationProgressIndicator(completedSteps: Int, credentialSetCount: Int) {
    val steps = 1 + credentialSetCount + 1 // one step for final submission or selecting optionals
    LinearProgressIndicator(
        progress = { completedSteps.toFloat() / steps },
        modifier = Modifier.fillMaxWidth(),
    )
}
