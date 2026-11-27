package ui.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import at.asitplus.data.NonEmptyList
import at.asitplus.valera.resources.Res
import at.asitplus.valera.resources.section_heading_requested_data
import at.asitplus.valera.resources.text_label_mandatory_dataset
import at.asitplus.valera.resources.text_label_mandatory_dataset_description
import at.asitplus.valera.resources.text_label_optional_dataset
import at.asitplus.valera.resources.text_label_optional_dataset_description
import at.asitplus.valera.resources.text_label_select_no_optional_credential_set_query_option
import org.jetbrains.compose.resources.stringResource
import ui.composables.ScreenHeading

@ExperimentalMaterial3Api
@Composable
fun DCQLPresentationCredentialSetQueryOptionSelectionPageContent(
    isCredentialSetQueryRequired: Boolean,
    /** Tells this set apart from others, e.g. by the purpose of an ISO use case. */
    subtitle: String?,
    selectedOptionIndex: UInt?,
    credentialSetQueryOptionUiModels: NonEmptyList<CredentialSetQueryOptionUiModel>,
    onSelectCredentialSetQueryOptionAtIndex: (UInt) -> Unit,
    onAbort: () -> Unit,
    onContinue: (() -> Unit)?,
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
            ScreenHeading(stringResource(Res.string.section_heading_requested_data))
            header()

            val (datasetLabel, datasetLabelDescription) = if (isCredentialSetQueryRequired) {
                Res.string.text_label_mandatory_dataset to Res.string.text_label_mandatory_dataset_description
            } else {
                Res.string.text_label_optional_dataset to Res.string.text_label_optional_dataset_description
            }

            Text(
                // truncated due to selection semantics - only showing unsatisfied
                stringResource(datasetLabel), //  + " #$currentCredentialSetQueryIndexPlus1/$totalCredentialSetQueries",
                fontWeight = FontWeight.Companion.Bold
            )
            subtitle?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
            Text(stringResource(datasetLabelDescription))

            if (!isCredentialSetQueryRequired) {
                ElevatedCard(
                    onClick = { onSelectCredentialSetQueryOptionAtIndex(0u) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(start = 8.dp)
                    ) {
                        BoldCredentialSchemeText(
                            stringResource(Res.string.text_label_select_no_optional_credential_set_query_option),
                            modifier = Modifier.weight(1f),
                        )
                        RadioButton(
                            selected = selectedOptionIndex == 0u,
                            onClick = { onSelectCredentialSetQueryOptionAtIndex(0u) },
                            modifier = Modifier.padding(end = 4.dp),
                        )
                    }
                }
            }

            for ((index, credentialSetQueryOption) in credentialSetQueryOptionUiModels.withIndex().sortedBy {
                !it.value.isSatisfiable
            }) {
                val virtualIndexWithOptional = index.toUInt() + if(isCredentialSetQueryRequired) {
                    0u
                } else {
                    1u
                }
                DCQLCredentialSetQueryOptionSelectionCard(
                    isSatisfiable = credentialSetQueryOption.isSatisfiable,
                    credentialQueryUiModels = credentialSetQueryOption.credentialQueries,
                    isSelected = virtualIndexWithOptional == selectedOptionIndex,
                ) {
                    onSelectCredentialSetQueryOptionAtIndex(virtualIndexWithOptional)
                }
            }
        }
    }
}
