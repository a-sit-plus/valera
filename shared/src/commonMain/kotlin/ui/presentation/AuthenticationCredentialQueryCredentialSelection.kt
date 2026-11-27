package ui.presentation

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable

@ExperimentalMaterial3Api
@Composable
fun AuthenticationCredentialQueryCredentialSelection(
    credentialQueryUiModel: DCQLCredentialQueryUiModel,
    allowMultiSelection: Boolean,
    selectableCredentialSubmissionCards: List<SelectableCredentialSubmissionCard>,
    onAbort: () -> Unit,
    onContinue: (() -> Unit)?,
    selectedIndices: Set<UInt>,
    onSelectIndices: (Set<UInt>) -> Unit,
    /** Shown below the heading, e.g. the details of the relying party on the first page of the flow. */
    header: @Composable ColumnScope.() -> Unit = {},
) {
    AuthenticationCredentialQueryCredentialSelectionPageContent(
        credentialQueryUiModel = credentialQueryUiModel,
        selectableCredentialSubmissionCards = selectableCredentialSubmissionCards,
        allowMultiSelection = allowMultiSelection,
        onToggleCredentialOptionSelectedAtIndex = {
            if (allowMultiSelection) {
                if (it in selectedIndices) {
                    onSelectIndices(selectedIndices - it)
                } else {
                    onSelectIndices(selectedIndices + it)
                }
            } else {
                onSelectIndices(setOf(it))
            }
        },
        isCredentialOptionAtIndexSelected = {
            it in selectedIndices
        },
        onAbort = onAbort,
        onContinue = onContinue,
        header = header,
    )
}