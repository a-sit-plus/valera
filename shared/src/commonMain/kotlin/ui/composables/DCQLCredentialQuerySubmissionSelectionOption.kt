package ui.composables

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import at.asitplus.catchingUnwrapped
import at.asitplus.iso.DocRequestSubmissionOption
import at.asitplus.openid.dcql.DCQLClaimsPathPointer
import at.asitplus.openid.dcql.DCQLClaimsQueryResult
import at.asitplus.openid.dcql.DCQLCredentialQueryMatchingResult
import at.asitplus.openid.dcql.DCQLCredentialSubmissionOption
import at.asitplus.wallet.app.common.TrustListService
import at.asitplus.openid.dcql.DCQLCredentialQueryMatchingResult.*
import at.asitplus.wallet.app.common.ZkMode
import at.asitplus.wallet.app.common.domain.platform.ImageDecoder
import at.asitplus.wallet.app.common.thirdParty.kotlinx.serialization.json.leafClaims
import at.asitplus.wallet.lib.agent.SdJwtDecoded
import at.asitplus.wallet.lib.agent.SubjectCredentialStore
import at.asitplus.wallet.lib.data.CredentialToJsonConverter.toJsonElement
import at.asitplus.wallet.lib.jws.SdJwtSigned
import data.credentials.labeledDisclosedAttributes
import data.credentials.labeledPresentationAttributes
import data.credentials.toCredentialAdapter
import data.credentials.CredentialAdapter
import data.Attribute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.buildJsonObject
import org.koin.compose.koinInject
import ui.composables.credentials.CredentialSelectionCardHeader
import ui.composables.credentials.CredentialSelectionCardLayout
import ui.composables.credentials.CredentialSummaryCardContent
import ui.models.CredentialFreshnessValidationStateUiModel
import ui.models.ResolvedCredential
import ui.models.toFallbackResolvedCredential
import ui.models.toResolvedCredential

/** A credential for a DCQL credential query, showing the claims it discloses, which [option] matches. */
@Composable
fun DCQLCredentialQuerySubmissionSelectionOption(
    isSelected: Boolean,
    onToggleSelection: (() -> Unit)?,
    modifier: Modifier = Modifier,
    allowMultiSelection: Boolean,
    option: DCQLCredentialSubmissionOption<SubjectCredentialStore.StoreEntry>,
    freshnessState: StateFlow<CredentialFreshnessValidationStateUiModel>,
    trustListService: TrustListService,
    onLoadingChanged: (Boolean) -> Unit = {},
    onError: (Throwable) -> Unit = {},
    /** How the verifier asks for the credential, shown in the card unless [ZkMode.UNKNOWN]. */
    zkMode: ZkMode = ZkMode.UNKNOWN,
) = CredentialSubmissionSelectionOption(
    isSelected = isSelected,
    onToggleSelection = onToggleSelection,
    modifier = modifier,
    allowMultiSelection = allowMultiSelection,
    credential = option.credential,
    disclosure = option.matchingResult,
    labelAttributes = { adapter ->
        adapter.labeledPresentationAttributes(
            option.credential.presentationAttributes(option.matchingResult)
        )
    },
    freshnessState = freshnessState,
    trustListService = trustListService,
    onLoadingChanged = onLoadingChanged,
    onError = onError,
    zkMode = zkMode,
)

/** An ISO mdoc for a document request, showing the data elements of [option] it discloses. */
@Composable
fun IsoDocRequestSubmissionSelectionOption(
    isSelected: Boolean,
    onToggleSelection: (() -> Unit)?,
    modifier: Modifier = Modifier,
    decodeToBitmap: ImageDecoder = koinInject(),
    allowMultiSelection: Boolean,
    option: DocRequestSubmissionOption<SubjectCredentialStore.StoreEntry>,
    freshnessState: StateFlow<CredentialFreshnessValidationStateUiModel>,
    trustListService: TrustListService,
    onLoadingChanged: (Boolean) -> Unit = {},
    onError: (Throwable) -> Unit = {},
    /** How the verifier asks for the credential, shown in the card unless [ZkMode.UNKNOWN]. */
    zkMode: ZkMode = ZkMode.UNKNOWN,
) = CredentialSubmissionSelectionOption(
    isSelected = isSelected,
    onToggleSelection = onToggleSelection,
    modifier = modifier,
    allowMultiSelection = allowMultiSelection,
    credential = option.credential,
    disclosure = option.disclosedElements,
    labelAttributes = { adapter ->
        option.credential.labeledDisclosedAttributes(
            scheme = adapter.scheme,
            disclosedAttributes = option.disclosedElements.map {
                DCQLClaimsPathPointer(it.namespace, it.dataElementIdentifier)
            },
            decodeImage = { decodeToBitmap(it) },
        )
    },
    freshnessState = freshnessState,
    trustListService = trustListService,
    onLoadingChanged = onLoadingChanged,
    onError = onError,
    zkMode = zkMode,
)

/**
 * A credential that matches a query, to choose for it, showing what [labelAttributes] finds it discloses, which
 * [disclosure] determines.
 */
@Composable
private fun CredentialSubmissionSelectionOption(
    isSelected: Boolean,
    onToggleSelection: (() -> Unit)?,
    modifier: Modifier,
    decodeToBitmap: ImageDecoder = koinInject(),
    allowMultiSelection: Boolean,
    credential: SubjectCredentialStore.StoreEntry,
    disclosure: Any,
    labelAttributes: (CredentialAdapter) -> List<Pair<String, Attribute?>>,
    freshnessState: StateFlow<CredentialFreshnessValidationStateUiModel>,
    trustListService: TrustListService,
    onLoadingChanged: (Boolean) -> Unit,
    onError: (Throwable) -> Unit,
    zkMode: ZkMode,
) {
    val credentialFreshnessValidationState by freshnessState.collectAsState()
    val previewState by produceState<CredentialPreviewState>(
        CredentialPreviewState.Loading,
        credential,
        disclosure,
    ) {
        value = withContext(Dispatchers.Default) {
            catchingUnwrapped {
                val resolutionResult = catchingUnwrapped { credential.toResolvedCredential() }
                val resolvedCredential = resolutionResult
                    .getOrElse { credential.toFallbackResolvedCredential() }
                val credentialAdapter = credential.toCredentialAdapter(resolvedCredential.scheme) {
                    decodeToBitmap(it)
                }
                CredentialPreviewState.Ready(
                    resolvedCredential = resolvedCredential,
                    credentialAdapter = credentialAdapter,
                    labeledAttributes = labelAttributes(credentialAdapter),
                    loadingError = resolutionResult.exceptionOrNull(),
                )
            }.fold(
                onSuccess = { it },
                onFailure = { CredentialPreviewState.Error(it) },
            )
        }
    }
    LaunchedEffect(previewState) {
        onLoadingChanged(previewState is CredentialPreviewState.Loading)
        when (val state = previewState) {
            CredentialPreviewState.Loading -> Unit
            is CredentialPreviewState.Ready -> state.loadingError?.let(onError)
            is CredentialPreviewState.Error -> onError(state.throwable)
        }
    }
    val preview = previewState as? CredentialPreviewState.Ready ?: return
    val displayCredential = preview.resolvedCredential

    val trustState by trustListService
        .observeTrustStateForEntry(flowOf(displayCredential))
        .collectAsState(initial = TrustState.EVALUATING)

    CredentialSelectionCardLayout(
        isError = when (val it = credentialFreshnessValidationState) {
            is CredentialFreshnessValidationStateUiModel.Done -> !it.credentialFreshnessSummary.isNotBad
            CredentialFreshnessValidationStateUiModel.Loading -> false
        },
        onClick = onToggleSelection ?: {}.takeIf {
            isSelected // make it look like it is enabled as long as it is selected
        },
        isSelected = isSelected,
        modifier = modifier,
    ) {
        CredentialSelectionCardHeader(
            credentialFreshnessValidationState = credentialFreshnessValidationState,
            credential = displayCredential,
            modifier = Modifier.fillMaxWidth(),
            allowMultiSelection = allowMultiSelection,
        )

        TrustStatusBanner(
            trustState = trustState,
            modifier = Modifier.padding(vertical = 12.dp)
        )
        ZkModeBanner(zkMode, Modifier.padding(bottom = 12.dp))

        CredentialSummaryCardContent(preview.credentialAdapter)
        HorizontalDivider(modifier = Modifier.fillMaxWidth())
        AnimatedVisibility(!isSelected) {
            Text(preview.labeledAttributes.joinToString(", ") { it.first })
        }
        AnimatedVisibility(isSelected) {
            Column(
                modifier = Modifier.padding(8.dp).fillMaxWidth().align(Alignment.Start),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                preview.labeledAttributes.forEach { (label, attribute) ->
                    DisclosedAttribute(
                        label = label,
                        attribute = attribute,
                    )
                }
            }

        }
    }
}

private sealed interface CredentialPreviewState {
    data object Loading : CredentialPreviewState

    data class Ready(
        val resolvedCredential: ResolvedCredential,
        val credentialAdapter: CredentialAdapter,
        val labeledAttributes: List<Pair<String, Attribute?>>,
        val loadingError: Throwable?,
    ) : CredentialPreviewState

    data class Error(val throwable: Throwable) : CredentialPreviewState
}

private fun SubjectCredentialStore.StoreEntry.presentationAttributes(
    matchingResult: DCQLCredentialQueryMatchingResult,
): List<Pair<DCQLClaimsPathPointer, Any>> = when (val result = matchingResult) {
    AllClaimsMatchingResult -> allClaims().leafClaims()

    // only claims that are not selectively disclosable will be presented
    AllMandatoryClaimsMatchingResult -> mandatoryClaims().leafClaims()

    // each claim once, also if several claims queries select it, e.g. one of its path and one with a wildcard, as it is
    // presented once: an mdoc returns a data element once, and SD-JWT disclosures are a set
    is ClaimsQueryResults -> result.claimsQueryResults.flatMap {
        when (it) {
            is DCQLClaimsQueryResult.IsoMdocResult -> listOf(
                DCQLClaimsPathPointer(it.namespace, it.claimName) to it.claimValue,
            )

            // selected claims have concrete paths of names and indices only
            is DCQLClaimsQueryResult.JsonResult -> it.selectedClaims.map { claim -> claim.path to claim.value }
        }
    }.distinctBy { (path, _) -> path }
}

/** Claims that are presented even without being requested, because they are not selectively disclosable. */
private fun SubjectCredentialStore.StoreEntry.mandatoryClaims() = when (this) {
    // every mdoc data element is selectively disclosable
    is SubjectCredentialStore.StoreEntry.Iso -> buildJsonObject { }

    is SubjectCredentialStore.StoreEntry.SdJwt -> SdJwtSigned.parseCatching(vcSerialized).getOrNull()
        ?.jws?.getPayload<JsonObject>()?.getOrNull()?.withoutSdMachinery()
        ?: buildJsonObject { }

    is SubjectCredentialStore.StoreEntry.Vc -> allClaims()
}

private fun JsonObject.withoutSdMachinery(): JsonObject = JsonObject(
    filterKeys { it != "_sd" && it != "_sd_alg" }.mapValues { (_, value) ->
        (value as? JsonObject)?.withoutSdMachinery() ?: value
    }
)

private fun SubjectCredentialStore.StoreEntry.allClaims() = when (this) {
    is SubjectCredentialStore.StoreEntry.Iso -> buildJsonObject {
        issuerSigned.namespaces?.forEach {
            put(it.key, buildJsonObject {
                it.value.entries.map { it.value }.forEach {
                    put(it.elementIdentifier, it.elementValue.toJsonElement())
                }
            })
        }
    }

    is SubjectCredentialStore.StoreEntry.SdJwt -> SdJwtSigned.parseCatching(vcSerialized).getOrNull()
        ?.let { SdJwtDecoded(it).reconstructedJsonObject } ?: buildJsonObject {
        disclosures.forEach { disclosure ->
            disclosure.value?.claimValue?.let { put(disclosure.key, it) }
        }
    }

    is SubjectCredentialStore.StoreEntry.Vc -> vc.vc.credentialSubject
}
