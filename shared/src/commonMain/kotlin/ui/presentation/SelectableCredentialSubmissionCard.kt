package ui.presentation

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.StateFlow
import ui.models.CredentialFreshnessValidationStateUiModel

/** A credential that matches a query, to choose for it on the selection page of the query. */
interface SelectableCredentialSubmissionCard {
    @Composable
    operator fun invoke(
        isSelected: Boolean,
        allowMultiSelection: Boolean,
        onToggleSelection: (() -> Unit)?,
        onLoadingChanged: (Boolean) -> Unit = {},
        onError: (Throwable) -> Unit = {},
    )

    val credentialFreshnessSummary: StateFlow<CredentialFreshnessValidationStateUiModel>
}
