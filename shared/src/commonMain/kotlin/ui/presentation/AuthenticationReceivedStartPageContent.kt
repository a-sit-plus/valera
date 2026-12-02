package ui.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import at.asitplus.iso.DocRequestId
import at.asitplus.openid.dcql.DCQLCredentialQueryIdentifier
import at.asitplus.valera.resources.Res
import at.asitplus.valera.resources.heading_label_presentation_request
import at.asitplus.valera.resources.prompt_send_above_data
import at.asitplus.valera.resources.section_heading_requested_data
import at.asitplus.valera.resources.text_label_credential_request_and
import at.asitplus.valera.resources.text_label_credential_request_or
import at.asitplus.valera.resources.text_label_mandatory_dataset
import at.asitplus.valera.resources.text_label_optional_dataset
import at.asitplus.wallet.app.common.DcqlConsentData
import at.asitplus.wallet.app.common.IsoDeviceRequestConsentData
import at.asitplus.wallet.app.common.catchingUnlessCancelled
import at.asitplus.wallet.app.common.extractConsentData
import at.asitplus.wallet.app.common.toCredentialQueryUiModel
import at.asitplus.wallet.lib.data.CredentialPresentationRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import ui.composables.DataDisplaySection
import ui.composables.PresentationRequestLoadingIndicator
import ui.composables.ScreenHeading
import ui.composables.TrustState
import ui.composables.toCredentialQueryUiModel
import ui.viewmodels.authentication.AuthenticationReceivedStartPageViewModel
import ui.views.authentication.TransactionDataView

/** Shows the first page of a presentation, see [AuthenticationReceivedStartPageViewModel]. */
@Composable
fun AuthenticationReceivedStartPageContent(
    vm: AuthenticationReceivedStartPageViewModel,
    errorAction: (Throwable) -> Unit,
) {
    val relyingPartyTrustState = vm.relyingPartyTrust?.collectAsState(initial = TrustState.EVALUATING)?.value

    Scaffold(
        bottomBar = {
            CommonBottomButtonsAbortContinue(
                text = stringResource(Res.string.prompt_send_above_data),
                onAbort = vm.onAbort,
                onContinue = vm.onContinue,
            )
        }
    ) {
        Column(modifier = Modifier.padding(it)) {
            // The progress of the following pages, of which none is done yet
            val credentialSetCount = remember(vm.presentationRequest) {
                when (val request = vm.presentationRequest) {
                    is CredentialPresentationRequest.DCQLRequest ->
                        request.dcqlQuery.toPresentationBuilderCredentialSets().size

                    is CredentialPresentationRequest.IsoDeviceRetrieval ->
                        request.deviceRequest.toPresentationBuilderCredentialSets().size

                    null -> 0
                }
            }
            PresentationProgressIndicator(completedSteps = 0, credentialSetCount = credentialSetCount)
            Column(
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // The top bar already says whether the user authenticates or shows data
                ScreenHeading(stringResource(Res.string.heading_label_presentation_request))

                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(state = rememberScrollState())
                        .padding(bottom = 8.dp),
                ) {
                    RelyingPartyDetails(
                        type = vm.type,
                        serviceProviderLogo = vm.serviceProviderLogo,
                        serviceProviderLocalizedName = vm.serviceProviderLocalizedName,
                        serviceProviderLocalizedLocation = vm.serviceProviderLocalizedLocation,
                        relyingPartyTrustState = relyingPartyTrustState,
                        relyingPartyValidation = vm.relyingPartyValidation,
                    )

                    DataDisplaySection(
                        title = stringResource(Res.string.section_heading_requested_data),
                    ) {
                        when (val presentationRequest = vm.presentationRequest) {
                            is CredentialPresentationRequest.DCQLRequest -> Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Resolved in a coroutine: scheme resolution may fetch type metadata
                                // when the in-memory scheme index is still cold (fresh process).
                                val consentData by produceState<Map<DCQLCredentialQueryIdentifier, DcqlConsentData>?>(
                                    null,
                                    presentationRequest,
                                ) {
                                    value = withContext(Dispatchers.Default) {
                                        catchingUnlessCancelled {
                                            presentationRequest.dcqlQuery.credentials.associate {
                                                it.id to it.extractConsentData()
                                            }
                                        }
                                    }.onFailure(errorAction).getOrNull()
                                }
                                if (consentData == null) {
                                    PresentationRequestLoadingIndicator()
                                }
                                consentData?.mapValues { it.value.toCredentialQueryUiModel() }?.let { uiModels ->
                                    RequestedCredentialSets(
                                        credentialSets = presentationRequest.dcqlQuery
                                            .toPresentationBuilderCredentialSets(),
                                        credentialUiModels = uiModels.mapKeys { it.key.string },
                                        selectedQueryKeys = vm.queryKeysSelectedForPresentation,
                                    )
                                }
                            }

                            is CredentialPresentationRequest.IsoDeviceRetrieval -> Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Resolved per document request, as scheme resolution may fetch type metadata: one
                                // unresolvable document type reports its own error, and leaves out its document only
                                val consentData by produceState<Map<String, IsoDeviceRequestConsentData>?>(
                                    null,
                                    presentationRequest,
                                ) {
                                    value = presentationRequest.deviceRequest.docRequests.withIndex()
                                        .mapNotNull { (index, docRequest) ->
                                            withContext(Dispatchers.Default) {
                                                catchingUnlessCancelled { docRequest.extractConsentData() }
                                            }.onFailure(errorAction).getOrNull()
                                                ?.let { DocRequestId(index).toQueryKey() to it }
                                        }.toMap()
                                }
                                if (consentData == null) {
                                    PresentationRequestLoadingIndicator()
                                }
                                consentData?.mapValues { it.value.toCredentialQueryUiModel(vm.type.showsZkMode) }
                                    ?.let { uiModels ->
                                        RequestedCredentialSets(
                                            credentialSets = presentationRequest.deviceRequest
                                                .toPresentationBuilderCredentialSets(),
                                            credentialUiModels = uiModels,
                                            selectedQueryKeys = vm.queryKeysSelectedForPresentation,
                                        )
                                    }
                            }

                            null -> PresentationRequestLoadingIndicator()
                        }
                    }

                    vm.transactionData?.let {
                        Spacer(modifier = Modifier.height(32.dp))
                        TransactionDataView(it)
                    }
                }
            }
        }
    }
}

@Composable
/**
 * The sets of a request, i.e. DCQL credential sets or ISO use cases, each with its options and their queries, see
 * [PresentationBuilderRequest]; the queries of [selectedQueryKeys] are highlighted, and the others faded, if any are.
 */
private fun RequestedCredentialSets(
    credentialSets: List<PresentationBuilderCredentialSet>,
    credentialUiModels: Map<String, CredentialQueryUiModel>,
    selectedQueryKeys: Set<String>,
) {
    credentialSets.forEachIndexed { setIndex, credentialSet ->
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(
                        if (credentialSet.required) {
                            Res.string.text_label_mandatory_dataset
                        } else {
                            Res.string.text_label_optional_dataset
                        }
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary,
                )
                credentialSet.subtitle(index = setIndex, count = credentialSets.size)?.let {
                    Text(text = it, style = MaterialTheme.typography.titleSmall)
                }

                credentialSet.options.forEachIndexed { optionIndex, option ->
                    if (optionIndex > 0) {
                        CredentialRequestRelation(Res.string.text_label_credential_request_or)
                    }
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            option.forEachIndexed { queryIndex, queryIdentifier ->
                                credentialUiModels[queryIdentifier]?.let { credentialQueryUiModel ->
                                    CredentialSetQueryOptionSelectionCard(
                                        credentialRepresentationLocalized = credentialQueryUiModel.credentialRepresentationLocalized,
                                        credentialSchemeLocalized = credentialQueryUiModel.credentialSchemeLocalized,
                                        credentialAttributesLocalized = credentialQueryUiModel.requestedAttributesLocalized?.let {
                                            it.attributesLocalized to it.otherAttributes
                                        },
                                        zkMode = credentialQueryUiModel.zkMode,
                                        isSelectedForPresentation = queryIdentifier in selectedQueryKeys,
                                        isFaded = selectedQueryKeys.isNotEmpty() &&
                                                queryIdentifier !in selectedQueryKeys,
                                    )
                                }
                                if (queryIndex < option.lastIndex) {
                                    CredentialRequestRelation(Res.string.text_label_credential_request_and)
                                }
                            }
                        }
                    }
                }
            }
        }

        val nextCredentialSet = credentialSets.elementAtOrNull(setIndex + 1)
        if (credentialSet.required && nextCredentialSet?.required == true) {
            CredentialRequestRelation(Res.string.text_label_credential_request_and)
        } else if (nextCredentialSet != null) {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CredentialRequestRelation(label: org.jetbrains.compose.resources.StringResource) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f))
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.secondary,
        )
        HorizontalDivider(modifier = Modifier.weight(1f))
    }
}
