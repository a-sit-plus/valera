package ui.presentation

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import at.asitplus.data.NonEmptyList

@ExperimentalMaterial3Api
@Composable
fun DCQLPresentationOptionalCredentialSetQueryOptionSelectionPageContent(
    subtitle: String?,
    credentialSetQueryOptionUiModels: NonEmptyList<CredentialSetQueryOptionUiModel>,
    onAbort: () -> Unit,
    onContinue: (() -> Unit)?,
    selectedOptionIndex: UInt?,
    isAnySelected: Boolean,
    onSetSelectedOptionIndex: (UInt?) -> Unit,
    /** Shown below the heading, e.g. the details of the relying party on the first page of the flow. */
    header: @Composable ColumnScope.() -> Unit = {},
) {
    DCQLPresentationCredentialSetQueryOptionSelectionPageContent(
        isCredentialSetQueryRequired = false,
        subtitle = subtitle,
        selectedOptionIndex = selectedOptionIndex?.plus(1u) ?: 0u.takeIf {
            isAnySelected
        },
        credentialSetQueryOptionUiModels = credentialSetQueryOptionUiModels,
        onSelectCredentialSetQueryOptionAtIndex = {
            onSetSelectedOptionIndex(it.takeIf {
                it > 0u
            }?.minus(1u))
        },
        onAbort = onAbort,
        onContinue = onContinue.takeIf {
            isAnySelected
        },
        header = header,
    )
}