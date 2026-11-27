package ui.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import at.asitplus.openid.dcql.DCQLCredentialQueryIdentifier
import at.asitplus.openid.dcql.DCQLCredentialSetQuery
import at.asitplus.valera.resources.Res
import at.asitplus.valera.resources.heading_label_authenticate_at_device_screen
import at.asitplus.valera.resources.heading_label_show_data_third_party
import at.asitplus.valera.resources.prompt_send_above_data
import at.asitplus.valera.resources.section_heading_requested_data
import at.asitplus.valera.resources.text_label_credential_request_and
import at.asitplus.valera.resources.text_label_credential_request_or
import at.asitplus.valera.resources.text_label_mandatory_dataset
import at.asitplus.valera.resources.text_label_optional_dataset
import at.asitplus.wallet.app.common.DcqlConsentData
import at.asitplus.wallet.app.common.catchingUnlessCancelled
import at.asitplus.wallet.app.common.extractConsentData
import at.asitplus.wallet.app.common.toCredentialQueryUiModel
import at.asitplus.wallet.lib.data.CredentialPresentationRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import ui.composables.DataDisplaySection
import ui.composables.IsoDeviceRequestPreview
import ui.composables.PresentationRequestLoadingIndicator
import ui.composables.ScreenHeading
import ui.composables.TrustState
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
        Box(modifier = Modifier.padding(it)) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(32.dp)
            ) {
                val title = if (vm.type.authenticatesAtRelyingParty) {
                    stringResource(Res.string.heading_label_authenticate_at_device_screen)
                } else {
                    stringResource(Res.string.heading_label_show_data_third_party)
                }
                ScreenHeading(title)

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
                                    RequestedDcqlCredentialSets(
                                        credentialSets = presentationRequest.dcqlQuery.requestedCredentialSetQueries,
                                        credentialUiModels = uiModels,
                                        selectedCredentialQueryIds = vm.credentialQueryIdsSelectedForPresentation,
                                    )
                                }
                            }

                            is CredentialPresentationRequest.IsoDeviceRetrieval -> IsoDeviceRequestPreview(
                                presentationRequest = presentationRequest,
                                errorAction = errorAction,
                                showZkMode = vm.type.showsZkMode,
                            )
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
private fun RequestedDcqlCredentialSets(
    credentialSets: Collection<DCQLCredentialSetQuery>,
    credentialUiModels: Map<DCQLCredentialQueryIdentifier, DCQLCredentialQueryUiModel>,
    selectedCredentialQueryIds: Set<DCQLCredentialQueryIdentifier>,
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
                                        isSelectedForPresentation = queryIdentifier in selectedCredentialQueryIds,
                                        isFaded = selectedCredentialQueryIds.isNotEmpty() &&
                                                queryIdentifier !in selectedCredentialQueryIds,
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
