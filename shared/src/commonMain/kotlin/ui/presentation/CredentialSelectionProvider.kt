package ui.presentation

import at.asitplus.wallet.lib.agent.CredentialMatchingResult
import at.asitplus.wallet.lib.agent.HolderDCQLQueryMatchingResult
import at.asitplus.wallet.lib.agent.HolderIsoDeviceRetrievalQueryMatchingResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import ui.models.CredentialFreshnessSummaryUiModel
import ui.models.CredentialFreshnessValidationStateUiModel
import ui.models.CredentialFreshnessValidationStateUiModel.Done
import ui.models.CredentialFreshnessValidationStateUiModel.Loading

data class CredentialSelectionProvider<Credential : Any>(
    val queryMatchingResult: CredentialMatchingResult<Credential>,
    val credentialFreshnessProviders: List<StateFlow<CredentialFreshnessValidationStateUiModel>>
)

fun <Credential : Any> CredentialMatchingResult<Credential>.toCredentialSelectionProvider(
    scope: CoroutineScope,
    checkCredentialFreshness: suspend (Credential) -> CredentialFreshnessSummaryUiModel,
) = CredentialSelectionProvider(
    queryMatchingResult = this,
    credentialFreshnessProviders = this.matchingResult.credentials.map {
        flow {
            emit(Loading)
            emit(Done(checkCredentialFreshness(it)))
        }.stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(60_000),
            initialValue = Loading,
        )
    }
)

/**
 * True when the request cannot be answered at all, which routes to the no-credential screen: a mandatory use case has
 * no document set the wallet can satisfy, or no use case has one, or no choice of document sets is valid together
 * (ISO/IEC DIS 18013-5:2026, 10.2.5), which is when VC-K finds no default submission. A request without use cases has
 * one mandatory use case of all its document requests, so each of them needs a matching credential, as before.
 * A document request that only an optional use case asks for may lack one.
 */
internal fun HolderIsoDeviceRetrievalQueryMatchingResult<*>.cannotBeSatisfied() = toDefaultSubmission().isFailure

/**
 * True when the request cannot be answered at all, which routes to the no-credential screen: no option of a required
 * credential set, or, without credential sets, not every credential query has a matching credential (OpenID4VP 1.0,
 * 6.4.2), which is when VC-K finds no default submission. Matching itself succeeds for such a query, with no matches.
 */
internal fun HolderDCQLQueryMatchingResult<*>.cannotBeSatisfied() = toDefaultSubmission().isFailure
