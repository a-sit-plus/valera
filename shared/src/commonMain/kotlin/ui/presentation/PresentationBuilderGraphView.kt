package ui.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import at.asitplus.KmmResult
import at.asitplus.catching
import at.asitplus.openid.dcql.DCQLCredentialQueryIdentifier
import at.asitplus.openid.dcql.DCQLCredentialQueryMatchingResult
import at.asitplus.openid.dcql.DCQLCredentialSubmissionOption
import at.asitplus.valera.resources.Res
import at.asitplus.valera.resources.unexpected_screen_text
import at.asitplus.wallet.app.common.LoadingMessageKey
import at.asitplus.wallet.app.common.TrustListService
import at.asitplus.wallet.app.common.dcapi.DCAPICredentialQuerySelection
import at.asitplus.wallet.app.common.zkMode
import at.asitplus.wallet.lib.agent.DCQLMatchingResult
import at.asitplus.wallet.lib.agent.IsoDeviceRetrievalMatchingResult
import at.asitplus.wallet.app.common.relyingParty.RelyingPartyValidationUi
import at.asitplus.wallet.lib.agent.SubjectCredentialStore
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.stringResource
import ui.composables.DCQLCredentialQuerySubmissionSelectionOption
import ui.composables.DelayedComposable
import ui.models.CredentialFreshnessValidationStateUiModel
import ui.viewmodels.authentication.AuthenticationNoCredentialViewModel
import ui.viewmodels.authentication.CredentialPresentationSubmissions
import ui.viewmodels.authentication.DCQLCredentialSubmissions
import ui.views.LoadingView
import ui.views.authentication.AuthenticationNoCredentialView
import kotlin.time.Duration.Companion.seconds

internal typealias FixedDcApiSubmissions<Credential> = Map<
    DCQLCredentialQueryIdentifier,
    List<DCQLCredentialSubmissionOption<Credential>>,
>

@ExperimentalMaterial3Api
@Composable
fun PresentationBuilderGraphView(
    title: String,
    /** How the wallet received the request, e.g. from a reader nearby or a relying party online. */
    type: PresentationType,
    serviceProviderLocalizedName: String?,
    serviceProviderLocalizedLocation: String,
    selectionProvider: UiState<CredentialSelectionProvider<SubjectCredentialStore.StoreEntry>>,
    onClickLogo: () -> Unit,
    onError: (Throwable) -> Unit,
    onNavigateUp: () -> Unit,
    onNavigateToPresentationStart: () -> Unit,
    onSubmit: (CredentialPresentationSubmissions<SubjectCredentialStore.StoreEntry>) -> Unit,
    trustListService: TrustListService,
    fixedCredentialSelection: Boolean = false,
    /** The DCQL credential query the system selected each credential for, see [toFixedDcApiSubmissions] */
    fixedCredentialQuerySelections: List<DCAPICredentialQuerySelection> = emptyList(),
    relyingPartyValidation: RelyingPartyValidationUi? = null,
    /** Whether the selection shows the relying party on its first page, as no start page has shown it. */
    showRelyingPartyOnSelection: Boolean = false,
) {
    when (selectionProvider) {
        is UiStateError -> CommonPresentationPageScaffold(
            title = title,
            onClickLogo = onClickLogo,
            onNavigateUp = onNavigateToPresentationStart,
        ) {
            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DelayedComposable(1.seconds) {
                    // parent should've redirected to error page in this case
                    Text(stringResource(Res.string.unexpected_screen_text))
                }
            }
        }

        UiStateLoading -> CommonPresentationPageScaffold(
            title = title,
            onClickLogo = onClickLogo,
            onNavigateUp = onNavigateToPresentationStart,
        ) {
            LoadingView(ui.views.loadingMessageString(LoadingMessageKey.CheckingRequestedCredentials))
        }

        is UiStateSuccess -> {
            when (val queryMatchingResult = selectionProvider.value.queryMatchingResult) {
                is DCQLMatchingResult -> {
                    val selectableCredentialSubmissionCards = queryMatchingResult.toSelectableCredentialSubmissionCards(
                        credentialFreshnessProviders = selectionProvider.value.credentialFreshnessProviders,
                        trustListService = trustListService,
                    )
                    if (fixedCredentialSelection) {
                        val fixedSubmissionsResult = queryMatchingResult.toFixedDcApiSubmissions(
                            credentialQuerySelections = fixedCredentialQuerySelections,
                            dcApiId = { it.getDcApiId() },
                        )
                        fixedSubmissionsResult.exceptionOrNull()?.let { throwable ->
                            LaunchedEffect(throwable.message) {
                                onError(throwable)
                            }
                            return
                        }
                        val fixedSubmissions = fixedSubmissionsResult.getOrThrow()
                        val fixedSubmissionCards = try {
                            fixedSubmissions.toSelectableCredentialSubmissionCards(
                                selectionProvider = selectionProvider.value,
                                trustListService = trustListService,
                            )
                        } catch (throwable: Throwable) {
                            LaunchedEffect(throwable.message) {
                                onError(throwable)
                            }
                            return
                        }
                        DCQLPresentationFinalizationPageContent(
                            type = type,
                            serviceProviderLocalizedName = serviceProviderLocalizedName,
                            serviceProviderLocalizedLocation = serviceProviderLocalizedLocation,
                            trustListService = trustListService,
                            relyingPartyValidation = relyingPartyValidation,
                            selections = queryMatchingResult.presentationRequest.dcqlQuery.credentials
                                .flatMap { query ->
                                    fixedSubmissionCards[query.id].orEmpty().map { it to query.zkMode() }
                                },
                            onError = onError,
                            onAbort = onNavigateToPresentationStart,
                            onSubmit = {
                                onSubmit(DCQLCredentialSubmissions(fixedSubmissions))
                            },
                        )
                    } else {
                        val presentationRequest = remember(queryMatchingResult, relyingPartyValidation) {
                            queryMatchingResult.toPresentationBuilderRequest(relyingPartyValidation)
                        }
                        DCQLPresentationBuilderGraphView(
                            title = title,
                            type = type,
                            serviceProviderLocalizedLocation = serviceProviderLocalizedLocation,
                            serviceProviderLocalizedName = serviceProviderLocalizedName,
                            onClickLogo = onClickLogo,
                            presentationRequest = presentationRequest,
                            onError = onError,
                            onNavigateUp = onNavigateToPresentationStart,
                            selectableCredentialSubmissionCards = selectableCredentialSubmissionCards.mapKeys {
                                it.key.string
                            },
                            onSubmit = { selection ->
                                queryMatchingResult.matchingResult.checkSelection(selection).onFailure {
                                    return@DCQLPresentationBuilderGraphView onError(it)
                                }
                                val submissions = selection.submissionIndices.mapKeys { (key, _) ->
                                    DCQLCredentialQueryIdentifier(key)
                                }.mapValues { (queryId, submissionIndices) ->
                                    val matches =
                                        selectionProvider.value.queryMatchingResult.matchingResult.dcqlQueryMatchingResult.credentialMatchingResults[queryId]
                                            ?: return@DCQLPresentationBuilderGraphView onError(IllegalStateException("Failed to find submission options for unknown credential query identifier $queryId"))
                                    submissionIndices.map {
                                        val credentialMatchingResult = matches.getOrNull(it.toInt())?.getOrNull()
                                            ?: return@DCQLPresentationBuilderGraphView onError(
                                                IllegalStateException("Failed to find submission option index $it for credential query identifier $queryId")
                                            )
                                        val credential =
                                            selectionProvider.value.queryMatchingResult.matchingResult.credentials.getOrNull(
                                                it.toInt()
                                            ) ?: return@DCQLPresentationBuilderGraphView onError(
                                                IllegalStateException("Failed to find credential at index $it")
                                            )
                                        DCQLCredentialSubmissionOption(
                                            credential = credential,
                                            matchingResult = credentialMatchingResult,
                                        )
                                    }
                                }

                                onSubmit(DCQLCredentialSubmissions(submissions))
                            },
                            trustListService = trustListService,
                            relyingPartyValidation = relyingPartyValidation,
                            submissionError = { selection ->
                                queryMatchingResult.matchingResult.checkSelection(selection).exceptionOrNull()
                            },
                            showRelyingPartyOnFirstPage = showRelyingPartyOnSelection,
                        )
                    }
                }

                is IsoDeviceRetrievalMatchingResult -> if (
                    queryMatchingResult.matchingResult.cannotBeSatisfied()
                ) {
                    AuthenticationNoCredentialView(
                        AuthenticationNoCredentialViewModel(
                            navigateToHomeScreen = onNavigateUp,
                        )
                    )
                } else {
                    if (fixedCredentialSelection) {
                        val fixedSubmissionsResult = queryMatchingResult.matchingResult.toDefaultSubmission()
                        val fixedSubmissions = fixedSubmissionsResult.getOrNull()
                        if (fixedSubmissions == null) {
                            LaunchedEffect(Unit) { onError(requireNotNull(fixedSubmissionsResult.exceptionOrNull())) }
                            return
                        }
                        IsoDeviceRequestFinalizationPageContent(
                            matchingResult = queryMatchingResult,
                            credentialFreshnessProviders = selectionProvider.value.credentialFreshnessProviders,
                            submissions = fixedSubmissions,
                            trustListService = trustListService,
                            type = type,
                            serviceProviderLocalizedName = serviceProviderLocalizedName,
                            serviceProviderLocalizedLocation = serviceProviderLocalizedLocation,
                            onAbort = onNavigateToPresentationStart,
                            onSubmit = onSubmit,
                            relyingPartyValidation = relyingPartyValidation,
                        )
                    } else {
                        IsoPresentationBuilderGraphView(
                            title = title,
                            type = type,
                            serviceProviderLocalizedName = serviceProviderLocalizedName,
                            serviceProviderLocalizedLocation = serviceProviderLocalizedLocation,
                            matchingResult = queryMatchingResult,
                            credentialFreshnessProviders = selectionProvider.value.credentialFreshnessProviders,
                            onClickLogo = onClickLogo,
                            onError = onError,
                            onNavigateUp = onNavigateToPresentationStart,
                            onSubmit = onSubmit,
                            trustListService = trustListService,
                            relyingPartyValidation = relyingPartyValidation,
                            showRelyingPartyOnFirstPage = showRelyingPartyOnSelection,
                        )
                    }
                }

            }
        }
    }
}

/**
 * Submits the credentials the system selected through the DC API.
 *
 * Each credential is presented for the credential query the system selected it for, see [credentialQuerySelections],
 * as the system showed the claims of that query to the user. The matching only determines the claims to disclose.
 * Without [credentialQuerySelections], the first option of each credential set the selected credentials satisfy is
 * submitted, so that a credential is not presented once per matching query.
 */
internal fun <Credential : Any> DCQLMatchingResult<Credential>.toFixedDcApiSubmissions(
    credentialQuerySelections: List<DCAPICredentialQuerySelection>,
    dcApiId: (Credential) -> String,
): KmmResult<FixedDcApiSubmissions<Credential>> =
    catching {
        val dcqlQuery = presentationRequest.dcqlQuery
        val submissions = if (credentialQuerySelections.isNotEmpty()) {
            toSelectedSubmissions(credentialQuerySelections, dcApiId)
        } else {
            toFirstSatisfiableOptionSubmissions()
        }

        require(submissions.isNotEmpty()) {
            "No credential matching the fixed DC API selection was found"
        }
        dcqlQuery.checkCredentialSetQueryRequirements(submissions.keys).getOrThrow()
        submissions
    }

private fun <Credential : Any> DCQLMatchingResult<Credential>.toSelectedSubmissions(
    credentialQuerySelections: List<DCAPICredentialQuerySelection>,
    dcApiId: (Credential) -> String,
): FixedDcApiSubmissions<Credential> {
    val dcqlQuery = presentationRequest.dcqlQuery
    val credentialMatchingResults = matchingResult.dcqlQueryMatchingResult.credentialMatchingResults
    return credentialQuerySelections.distinct().groupBy(
        keySelector = { DCQLCredentialQueryIdentifier(it.credentialQueryId) },
    ).mapValues { (queryId, selections) ->
        val query = dcqlQuery.credentials.firstOrNull { it.id == queryId }
            ?: throw IllegalArgumentException("The system selected a credential for the unknown credential query $queryId")
        require(selections.size == 1 || query.multiple) {
            "The system selected several credentials for credential query $queryId, which allows only one"
        }
        selections.map { selection ->
            val index = matchingResult.credentials.indexOfFirst { dcApiId(it) == selection.credentialId }
            require(index >= 0) { "The selected credential ${selection.credentialId} is not available" }
            val match = credentialMatchingResults[queryId]?.getOrNull(index)?.getOrElse {
                throw IllegalArgumentException(
                    "The selected credential ${selection.credentialId} does not satisfy credential query $queryId",
                    it,
                )
            } ?: throw IllegalStateException("Failed to find the matching result of credential query $queryId")
            DCQLCredentialSubmissionOption(
                credential = matchingResult.credentials[index],
                matchingResult = match,
            )
        }
    }
}

private fun <Credential : Any> DCQLMatchingResult<Credential>.toFirstSatisfiableOptionSubmissions():
    FixedDcApiSubmissions<Credential> {
    val dcqlQuery = presentationRequest.dcqlQuery
    val queriesAllowingMultiple = dcqlQuery.credentials
        .filter { it.multiple }
        .map { it.id }
        .toSet()
    val satisfiableQueries = matchingResult.credentialQueryMatches
        .filterValues { it.isNotEmpty() }
    val queriesToBePresented = dcqlQuery.requestedCredentialSetQueries.flatMap { credentialSet ->
        credentialSet.options.firstOrNull { option ->
            option.all { it in satisfiableQueries }
        }.orEmpty()
    }.toSet()
    return satisfiableQueries
        .filterKeys { it in queriesToBePresented }
        .mapValues { (queryId, matches) ->
            if (queryId in queriesAllowingMultiple) matches else matches.take(1)
        }
}

private fun DCQLMatchingResult<SubjectCredentialStore.StoreEntry>.toSelectableCredentialSubmissionCards(
    credentialFreshnessProviders: List<StateFlow<CredentialFreshnessValidationStateUiModel>>,
    trustListService: TrustListService,
): Map<DCQLCredentialQueryIdentifier, List<SelectableCredentialSubmissionCard>> {
    val credentials = matchingResult.credentials.zip(credentialFreshnessProviders)
    return matchingResult.dcqlQueryMatchingResult.credentialMatchingResults.mapValues {
        it.value.zip(credentials) { matchingResult, (credential, freshnessState) ->
            dcqlCredentialSubmissionCard(
                credential = credential,
                matchingResult = matchingResult,
                freshnessState = freshnessState,
                trustListService = trustListService,
            )
        }
    }
}

private fun Map<DCQLCredentialQueryIdentifier, List<DCQLCredentialSubmissionOption<SubjectCredentialStore.StoreEntry>>>.toSelectableCredentialSubmissionCards(
    selectionProvider: CredentialSelectionProvider<SubjectCredentialStore.StoreEntry>,
    trustListService: TrustListService,
): Map<DCQLCredentialQueryIdentifier, List<SelectableCredentialSubmissionCard>> {
    val freshnessProvidersByCredential =
        selectionProvider.queryMatchingResult.matchingResult.credentials
            .zip(selectionProvider.credentialFreshnessProviders)
            .toMap()

    return mapValues { (queryId, submissions) ->
        submissions.map { submission ->
            val freshnessState = freshnessProvidersByCredential[submission.credential]
                ?: throw IllegalStateException(
                    "Failed to find freshness provider for credential query identifier $queryId"
                )
            dcqlCredentialSubmissionCard(
                credential = submission.credential,
                matchingResult = KmmResult.success(submission.matchingResult),
                freshnessState = freshnessState,
                trustListService = trustListService,
            )
        }
    }
}

private fun dcqlCredentialSubmissionCard(
    credential: SubjectCredentialStore.StoreEntry,
    matchingResult: KmmResult<DCQLCredentialQueryMatchingResult>,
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
        DCQLCredentialQuerySubmissionSelectionOption(
            allowMultiSelection = allowMultiSelection,
            isSelected = isSelected,
            onToggleSelection = onToggleSelection,
            credential = credential,
            matchingResult = matchingResult,
            freshnessState = freshnessState,
            trustListService = trustListService,
            onLoadingChanged = onLoadingChanged,
            onError = onError,
        )
    }

    override val credentialFreshnessSummary = freshnessState
    override val matchingException = matchingResult.exceptionOrNull()
}
