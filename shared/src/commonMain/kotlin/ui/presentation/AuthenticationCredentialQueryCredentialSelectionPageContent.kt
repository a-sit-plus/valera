package ui.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import at.asitplus.valera.resources.Res
import at.asitplus.valera.resources.heading_label_credential_selection
import at.asitplus.valera.resources.info_text_available_credentials
import at.asitplus.valera.resources.info_text_no_credentials_available
import at.asitplus.valera.resources.info_text_requested_credentials
import org.jetbrains.compose.resources.stringResource
import ui.composables.DataDisplaySection
import ui.composables.ScreenHeading
import ui.models.CredentialFreshnessValidationStateUiModel
import ui.theme.LocalExtendedColors

@ExperimentalMaterial3Api
@Composable
fun AuthenticationCredentialQueryCredentialSelectionPageContent(
    selectableCredentialSubmissionCards: List<SelectableCredentialSubmissionCard>,
    allowMultiSelection: Boolean,
    onToggleCredentialOptionSelectedAtIndex: (UInt) -> Unit,
    isCredentialOptionAtIndexSelected: (UInt) -> Boolean,
    onAbort: () -> Unit,
    onContinue: (() -> Unit)?,
    credentialQueryUiModel: CredentialQueryUiModel,
    /** Shown below the heading, e.g. the details of the relying party on the first page of the flow. */
    header: @Composable ColumnScope.() -> Unit = {},
) {
    Scaffold(
        bottomBar = {
            CommonBottomButtonsAbortContinue(
                text = null,
                onAbort = onAbort,
                onContinue = onContinue,
                useBackButton = true,
            )
        }
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(it).fillMaxSize().verticalScroll(state = rememberScrollState()).padding(16.dp),
        ) {
            ScreenHeading(stringResource(Res.string.heading_label_credential_selection))
            header()

            // Titled like the sections of the first page, see AuthenticationReceivedStartPageContent
            DataDisplaySection(title = stringResource(Res.string.info_text_requested_credentials)) {
                CredentialSetQueryOptionSelectionCard(
                    credentialRepresentationLocalized = credentialQueryUiModel.credentialRepresentationLocalized,
                    credentialSchemeLocalized = credentialQueryUiModel.credentialSchemeLocalized,
                    credentialAttributesLocalized = credentialQueryUiModel.requestedAttributesLocalized?.let {
                        it.attributesLocalized to it.otherAttributes
                    },
                    credentialAllowedAttributes = credentialQueryUiModel.requestedAttributesLocalized?.allowedAttributes,
                    zkMode = credentialQueryUiModel.zkMode,
                    colors = if (selectableCredentialSubmissionCards.isEmpty()) {
                        CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    } else {
                        CardDefaults.elevatedCardColors(
                            containerColor = LocalExtendedColors.current.successContainer,
                            contentColor = LocalExtendedColors.current.onSuccessContainer
                        )
                    }
                )
            }
            if (selectableCredentialSubmissionCards.isNotEmpty()) {
                DataDisplaySection(title = stringResource(Res.string.info_text_available_credentials)) {
                    val sortedValidTimelyFirstThenUntimely =
                        selectableCredentialSubmissionCards.withIndex().sortedBy {
                            when (val uiState = it.value.credentialFreshnessSummary.value) {
                                is CredentialFreshnessValidationStateUiModel.Done ->
                                    if (uiState.credentialFreshnessSummary.isNotBad) 0 else 2

                                CredentialFreshnessValidationStateUiModel.Loading -> 1
                            }
                        }
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        sortedValidTimelyFirstThenUntimely.forEach { (index, credentialCard) ->
                            credentialCard(
                                isSelected = isCredentialOptionAtIndexSelected(index.toUInt()),
                                allowMultiSelection = allowMultiSelection,
                                onToggleSelection = {
                                    onToggleCredentialOptionSelectedAtIndex(index.toUInt())
                                },
                            )
                        }
                    }
                }
            } else {
                Text(stringResource(Res.string.info_text_no_credentials_available))
            }
        }
    }
}



