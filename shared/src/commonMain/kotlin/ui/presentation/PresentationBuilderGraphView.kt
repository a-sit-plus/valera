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
import at.asitplus.iso.DocRequestId
import at.asitplus.iso.DocRequestSubmissionOption
import at.asitplus.iso.ElementReference
import at.asitplus.iso.ItemsRequest
import at.asitplus.iso.checkUseCaseRequirements
import at.asitplus.iso.itemsRequest
import at.asitplus.openid.dcql.DCQLCredentialQueryIdentifier
import at.asitplus.openid.dcql.DCQLCredentialSubmissionOption
import at.asitplus.valera.resources.Res
import at.asitplus.valera.resources.unexpected_screen_text
import at.asitplus.wallet.app.common.LoadingMessageKey
import at.asitplus.wallet.app.common.TrustListService
import at.asitplus.wallet.app.common.ZkMode
import at.asitplus.wallet.app.common.dcapi.DCAPICredentialQuerySelection
import at.asitplus.wallet.app.common.zkMode
import at.asitplus.wallet.lib.agent.DCQLMatchingResult
import at.asitplus.wallet.lib.agent.HolderDCQLQueryMatchingResult
import at.asitplus.wallet.lib.agent.IsoDeviceRetrievalMatchingResult
import at.asitplus.wallet.app.common.relyingParty.RelyingPartyValidationUi
import at.asitplus.wallet.lib.agent.SubjectCredentialStore
import io.github.aakira.napier.Napier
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
    /** The query the system selected each credential for, see both [toFixedDcApiSubmissions] */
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
                    LaunchedEffect(queryMatchingResult) {
                        queryMatchingResult.logNonMatchingCredentials()
                    }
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
                        PresentationSelectionFinalizationPageContent(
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
                        val selectableCredentialSubmissionCards = remember(
                            selectionProvider.value,
                            trustListService,
                        ) {
                            queryMatchingResult.matchingResult.credentialQueryMatches
                                .toSelectableCredentialSubmissionCards(
                                    selectionProvider = selectionProvider.value,
                                    trustListService = trustListService,
                                )
                                .mapKeys { it.key.string }
                        }
                        PresentationSelectionGraphView(
                            title = title,
                            type = type,
                            serviceProviderLocalizedLocation = serviceProviderLocalizedLocation,
                            serviceProviderLocalizedName = serviceProviderLocalizedName,
                            onClickLogo = onClickLogo,
                            presentationRequest = presentationRequest,
                            onError = onError,
                            onNavigateUp = onNavigateToPresentationStart,
                            selectableCredentialSubmissionCards = selectableCredentialSubmissionCards,
                            onSubmit = { selection ->
                                queryMatchingResult.matchingResult.toSubmission(selection)
                                    .onSuccess { onSubmit(DCQLCredentialSubmissions(it)) }
                                    .onFailure(onError)
                            },
                            trustListService = trustListService,
                            relyingPartyValidation = relyingPartyValidation,
                            submissionError = { selection ->
                                queryMatchingResult.matchingResult.toSubmission(selection).exceptionOrNull()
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
                        val fixedSubmissionsResult = queryMatchingResult.toFixedDcApiSubmissions(
                            credentialQuerySelections = fixedCredentialQuerySelections,
                            dcApiId = { it.getDcApiId() },
                            issuerSignedElements = { it.issuerSignedElements() },
                        )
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

/**
 * Submits the ISO documents the system selected through the DC API.
 *
 * The matcher asks the system for an ISO device request as for a DCQL query, whose credential query
 * `cred<i>` is the document request at position i, see `Request.cpp`, so that the system reports each document
 * request it selected a credential for, see [credentialQuerySelections], as it showed the data elements of that
 * document request, and the choice of use cases and document sets this makes. Each selected credential discloses the
 * data elements the system showed for it, see [dataElementsShownByAndroidMatcher], of its [issuerSignedElements].
 * Without [credentialQuerySelections], the default submission of VC-K is presented.
 */
internal fun <Credential : Any> IsoDeviceRetrievalMatchingResult<Credential>.toFixedDcApiSubmissions(
    credentialQuerySelections: List<DCAPICredentialQuerySelection>,
    dcApiId: (Credential) -> String,
    issuerSignedElements: (Credential) -> Set<ElementReference>,
): KmmResult<Map<DocRequestId, List<DocRequestSubmissionOption<Credential>>>> = catching {
    if (credentialQuerySelections.isEmpty()) {
        return@catching matchingResult.toDefaultSubmission().getOrThrow()
    }
    val deviceRequest = presentationRequest.deviceRequest
    val submissions = credentialQuerySelections.distinct().groupBy(
        keySelector = { it.toDocRequestId() },
    ).mapValues { (id, selections) ->
        require(selections.size == 1 || deviceRequest.itemsRequest(id).requestInfo?.uniqueDocSetRequired == false) {
            "The system selected several credentials for document request $id, which allows only one"
        }
        selections.map { selection ->
            require(matchingResult.credentials.any { dcApiId(it) == selection.credentialId }) {
                "The selected credential ${selection.credentialId} is not available"
            }
            val match = matchingResult.docRequestMatches[id].orEmpty()
                .firstOrNull { dcApiId(it.credential) == selection.credentialId }
                ?: throw IllegalArgumentException(
                    "The selected credential ${selection.credentialId} does not satisfy document request $id"
                )
            match.copy(
                disclosedElements = deviceRequest.itemsRequest(id)
                    .dataElementsShownByAndroidMatcher(issuerSignedElements(match.credential)),
            )
        }
    }
    deviceRequest.checkUseCaseRequirements(submissions.keys).getOrThrow()
    submissions
}

/**
 * The data elements of [available] the Android matcher shows for this document request: for each requested data
 * element, in the order of the request, the element itself or else the first of its alternative element sets
 * (ISO/IEC DIS 18013-5:2026, 10.2.4) whose data elements are all [available], each data element once.
 *
 * The matcher offers the combinations of these choices as DCQL claim sets, those of earlier choices first, see
 * `generatePermutations` in `Request.cpp`, and the system shows the first claim set the credential satisfies, see
 * `dcql.cpp`. As each choice is available or not on its own, this is the combination of the first available choice of
 * each requested data element. VC-K's [at.asitplus.iso.match] may choose another combination, as it prefers one that
 * does not contain all data elements of another, e.g. for `A` with the alternative `[B]` and `B` with the alternative
 * `[C]`, `A` and `C` instead of the `A` and `B` the system showed, and the user agreed to.
 *
 * Fails if a requested data element is missing without an available alternative.
 */
internal fun ItemsRequest.dataElementsShownByAndroidMatcher(available: Set<ElementReference>): List<ElementReference> {
    val alternatives = requestInfo?.alternativeDataElements.orEmpty()
    return namespaces.flatMap { (namespace, requested) ->
        requested.entries.map { ElementReference(namespace, it.dataElementIdentifier) }
    }.flatMapTo(linkedSetOf()) { element ->
        val choices = listOf(listOf(element)) + alternatives.filter { it.requestedElement == element }
            .flatMap { it.alternativeElementSets }
        choices.firstOrNull { available.containsAll(it) }
            ?: throw IllegalArgumentException("The credential has neither the requested $element nor an alternative")
    }.toList()
}

/** The data elements this credential has issuer-signed, by name space, as VC-K matches ISO device requests. */
internal fun SubjectCredentialStore.StoreEntry.issuerSignedElements(): Set<ElementReference> =
    (this as? SubjectCredentialStore.StoreEntry.Iso)?.issuerSigned?.namespaces.orEmpty()
        .flatMap { (namespace, items) -> items.entries.map { ElementReference(namespace, it.value.elementIdentifier) } }
        .toSet()

/** The document request of an ISO device request the matcher names as credential query `cred<i>`. */
private fun DCAPICredentialQuerySelection.toDocRequestId(): DocRequestId =
    credentialQueryId.takeIf { it.startsWith(ISO_DOC_REQUEST_QUERY_ID_PREFIX) }
        ?.removePrefix(ISO_DOC_REQUEST_QUERY_ID_PREFIX)
        ?.toIntOrNull()
        ?.takeIf { it >= 0 }
        ?.let { DocRequestId(it) }
        ?: throw IllegalArgumentException("The system selected a credential for the unknown query $credentialQueryId")

private const val ISO_DOC_REQUEST_QUERY_ID_PREFIX = "cred"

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

/**
 * Logs why stored credentials do not match each credential query, as the selection only shows the matching ones, see
 * [HolderDCQLQueryMatchingResult.credentialQueryMatches].
 */
private fun DCQLMatchingResult<SubjectCredentialStore.StoreEntry>.logNonMatchingCredentials() {
    matchingResult.dcqlQueryMatchingResult.credentialMatchingResults.forEach { (queryId, results) ->
        results.forEachIndexed { index, result ->
            result.exceptionOrNull()?.let {
                Napier.d("Credential at $index does not match credential query $queryId: ${it.message}")
            }
        }
    }
}

/** Cards of the credentials matching each credential query, see [HolderDCQLQueryMatchingResult.credentialQueryMatches]. */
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
                option = submission,
                freshnessState = freshnessState,
                trustListService = trustListService,
            )
        }
    }
}

private fun dcqlCredentialSubmissionCard(
    option: DCQLCredentialSubmissionOption<SubjectCredentialStore.StoreEntry>,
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
        DCQLCredentialQuerySubmissionSelectionOption(
            allowMultiSelection = allowMultiSelection,
            isSelected = isSelected,
            onToggleSelection = onToggleSelection,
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
