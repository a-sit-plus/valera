package ui.presentation

import androidx.compose.runtime.Composable
import at.asitplus.wallet.app.common.ZkMode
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
        /**
         * How the verifier asks for the credential, to show in the card, or [ZkMode.UNKNOWN] where the page shows it
         * elsewhere, e.g. with the query on a selection page.
         */
        zkMode: ZkMode = ZkMode.UNKNOWN,
    )

    val credentialFreshnessSummary: StateFlow<CredentialFreshnessValidationStateUiModel>
}
