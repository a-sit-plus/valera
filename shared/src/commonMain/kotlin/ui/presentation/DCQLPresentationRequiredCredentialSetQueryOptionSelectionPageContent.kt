package ui.presentation

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import at.asitplus.data.NonEmptyList

@ExperimentalMaterial3Api
@Composable
fun DCQLPresentationRequiredCredentialSetQueryOptionSelectionPageContent(
    subtitle: String?,
    credentialSetQueryOptionUiModels: NonEmptyList<CredentialSetQueryOptionUiModel>,
    onAbort: () -> Unit,
    onContinue: (() -> Unit)?,
    selectedOptionIndex: UInt?,
    onSetSelectedOptionIndex: (UInt) -> Unit,
    /** Shown below the heading, e.g. the details of the relying party on the first page of the flow. */
    header: @Composable ColumnScope.() -> Unit = {},
) {
    DCQLPresentationCredentialSetQueryOptionSelectionPageContent(
        isCredentialSetQueryRequired = true,
        subtitle = subtitle,
        selectedOptionIndex = selectedOptionIndex,
        credentialSetQueryOptionUiModels = credentialSetQueryOptionUiModels,
        onSelectCredentialSetQueryOptionAtIndex = {
            onSetSelectedOptionIndex(it)
        },
        onAbort = onAbort,
        onContinue = onContinue,
        header = header,
    )
}