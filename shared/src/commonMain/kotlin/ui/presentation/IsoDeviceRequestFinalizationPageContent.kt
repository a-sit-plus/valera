package ui.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import at.asitplus.iso.DocRequestId
import at.asitplus.iso.DocRequestSubmissionOption
import at.asitplus.openid.dcql.DCQLClaimsPathPointer
import at.asitplus.wallet.app.common.TrustListService
import at.asitplus.wallet.app.common.ZkMode
import at.asitplus.wallet.app.common.catchingUnlessCancelled
import at.asitplus.wallet.app.common.domain.platform.ImageDecoder
import at.asitplus.wallet.app.common.relyingParty.RelyingPartyValidationUi
import at.asitplus.wallet.app.common.zkMode
import at.asitplus.wallet.lib.agent.IsoDeviceRetrievalMatchingResult
import at.asitplus.wallet.lib.agent.SubjectCredentialStore
import data.credentials.labeledDisclosedAttributes
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import org.koin.compose.koinInject
import ui.composables.DisclosedAttribute
import ui.composables.TrustState
import ui.composables.TrustStatusBanner
import ui.composables.ZkModeBanner
import ui.composables.credentials.CredentialSelectionCardHeader
import ui.composables.credentials.CredentialSelectionCardLayout
import ui.composables.credentials.CredentialSummaryCardContent
import ui.models.CredentialFreshnessValidationStateUiModel
import ui.models.ResolvedCredential
import ui.models.toFallbackResolvedCredential
import ui.models.toResolvedCredential
import ui.viewmodels.authentication.IsoDeviceRequestCredentialSubmissions

@Composable
fun IsoDeviceRequestFinalizationPageContent(
    matchingResult: IsoDeviceRetrievalMatchingResult<SubjectCredentialStore.StoreEntry>,
    credentialFreshnessProviders: List<StateFlow<CredentialFreshnessValidationStateUiModel>>,
    submissions: Map<DocRequestId, List<DocRequestSubmissionOption<SubjectCredentialStore.StoreEntry>>>,
    trustListService: TrustListService,
    /** How the wallet received the request, e.g. from a reader nearby or a relying party online. */
    type: PresentationType,
    serviceProviderLocalizedName: String?,
    serviceProviderLocalizedLocation: String,
    onAbort: () -> Unit,
    onSubmit: (IsoDeviceRequestCredentialSubmissions<SubjectCredentialStore.StoreEntry>) -> Unit,
    relyingPartyValidation: RelyingPartyValidationUi? = null,
) {
    val freshnessByCredential = matchingResult.matchingResult.credentials.zip(credentialFreshnessProviders).toMap()

    PresentationFinalizationPageContent(
        type = type,
        serviceProviderLocalizedName = serviceProviderLocalizedName,
        serviceProviderLocalizedLocation = serviceProviderLocalizedLocation,
        trustListService = trustListService,
        relyingPartyValidation = relyingPartyValidation,
        onAbort = onAbort,
        onSubmit = { onSubmit(IsoDeviceRequestCredentialSubmissions(submissions)) },
    ) {
        submissions.entries.sortedBy { it.key.index }.forEach { (docRequestId, options) ->
            options.forEach { disclosure ->
                Spacer(Modifier.height(8.dp))
                IsoSubmissionSummaryCard(
                    disclosure,
                    requireNotNull(freshnessByCredential[disclosure.credential]),
                    trustListService,
                    matchingResult.presentationRequest.deviceRequest.docRequests[docRequestId.index].zkMode(),
                )
            }
        }
    }
}

@Composable
private fun IsoSubmissionSummaryCard(
    disclosure: DocRequestSubmissionOption<SubjectCredentialStore.StoreEntry>,
    freshnessProvider: StateFlow<CredentialFreshnessValidationStateUiModel>,
    trustListService: TrustListService,
    zkMode: ZkMode,
    decodeToBitmap: ImageDecoder = koinInject(),
) {
    val freshness by freshnessProvider.collectAsState()
    val resolvedCredential by produceState<ResolvedCredential?>(null, disclosure.credential) {
        value = catchingUnlessCancelled { disclosure.credential.toResolvedCredential() }
            .getOrElse { disclosure.credential.toFallbackResolvedCredential() }
    }
    val displayCredential = resolvedCredential ?: return
    val trustState by trustListService.observeTrustStateForEntry(flowOf(resolvedCredential))
        .collectAsState(initial = TrustState.EVALUATING)
    val labeledAttributes = disclosure.credential.labeledDisclosedAttributes(
        scheme = displayCredential.scheme,
        disclosedAttributes = disclosure.disclosedElements.map {
            DCQLClaimsPathPointer(it.namespace, it.dataElementIdentifier)
        },
        decodeImage = { decodeToBitmap(it) },
    )

    CredentialSelectionCardLayout(
        isError = (freshness as? CredentialFreshnessValidationStateUiModel.Done)
            ?.credentialFreshnessSummary?.isNotBad == false,
        onClick = {},
        isSelected = true,
        modifier = Modifier,
    ) {
        CredentialSelectionCardHeader(
            credentialFreshnessValidationState = freshness,
            credential = displayCredential,
            modifier = Modifier.fillMaxWidth(),
            allowMultiSelection = false,
        )
        TrustStatusBanner(trustState, Modifier.fillMaxWidth().padding(vertical = 12.dp))
        ZkModeBanner(zkMode, Modifier.padding(bottom = 12.dp))
        CredentialSummaryCardContent(displayCredential) { decodeToBitmap(it) }
        HorizontalDivider(Modifier.fillMaxWidth())
        Column(Modifier.padding(8.dp).fillMaxWidth()) {
            labeledAttributes.forEach { (label, attribute) ->
                DisclosedAttribute(label, attribute, Modifier.padding(bottom = 8.dp))
            }
        }
    }
}
