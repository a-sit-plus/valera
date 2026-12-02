package ui.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import at.asitplus.valera.resources.Res
import at.asitplus.valera.resources.button_label_submit
import at.asitplus.valera.resources.heading_label_authenticate_at_device_screen
import at.asitplus.valera.resources.heading_label_show_data_third_party
import at.asitplus.valera.resources.prompt_send_above_data
import at.asitplus.wallet.app.common.TrustListService
import at.asitplus.wallet.app.common.ZkMode
import at.asitplus.wallet.app.common.relyingParty.RelyingPartyValidationUi
import org.jetbrains.compose.resources.stringResource
import ui.composables.BigErrorText
import ui.composables.PresentationRequestLoadingIndicator
import ui.composables.ScreenHeading
import ui.composables.TrustState

@Composable
fun PresentationSelectionFinalizationPageContent(
    /** How the wallet received the request, e.g. from a reader nearby or a relying party online. */
    type: PresentationType,
    serviceProviderLocalizedName: String?,
    serviceProviderLocalizedLocation: String,
    serviceProviderLogo: ImageBitmap? = null,
    trustListService: TrustListService,
    /** The validation of the relying party, whose report, if any, covers its trust; the page does not show it. */
    relyingPartyValidation: RelyingPartyValidationUi? = null,
    /** The selected credentials, in the order of the request, each with how the verifier asks for it. */
    selections: List<Pair<SelectableCredentialSubmissionCard, ZkMode>>,
    onError: (Throwable) -> Unit,
    onAbort: () -> Unit,
    onSubmit: () -> Unit,
    /** Why the protocol rejects [selections], e.g. an ISO choice of document sets, shown instead of submitting it. */
    submissionError: Throwable? = null,
) {
    val cardsWithZkMode = selections
    val cards = remember(cardsWithZkMode) { cardsWithZkMode.map { it.first } }
    val loadingCards = remember(cards) {
        mutableStateMapOf<SelectableCredentialSubmissionCard, Boolean>().apply {
            cards.forEach { put(it, true) }
        }
    }
    var hasLoadingError by remember(cards) { mutableStateOf(false) }
    val isLoading = loadingCards.values.any { it }

    PresentationFinalizationPageContent(
        type = type,
        serviceProviderLocalizedName = serviceProviderLocalizedName,
        serviceProviderLocalizedLocation = serviceProviderLocalizedLocation,
        serviceProviderLogo = serviceProviderLogo,
        trustListService = trustListService,
        relyingPartyValidation = relyingPartyValidation,
        onAbort = onAbort,
        onSubmit = onSubmit,
        isContinueEnabled = !isLoading && !hasLoadingError && submissionError == null,
    ) {
        submissionError?.let {
            BigErrorText(it.message ?: it.toString())
        }
        if (isLoading) {
            PresentationRequestLoadingIndicator()
        }
        cardsWithZkMode.forEach { (card, zkMode) ->
            Spacer(modifier = Modifier.height(8.dp))
            // TODO: good enough or should we have separate cards for final submissions?
            //  - if these cards should be reused, then allowMultiSelection shouldn't be relevant with (isSelected, onToggleSelection) = (true, null)
            //  - Cards should therefore implicitly handle the case (true, *, null) to show the card without any selection specific semantics UI
            card(
                isSelected = true,
                allowMultiSelection = false,
                onToggleSelection = null,
                onLoadingChanged = { loadingCards[card] = it },
                onError = {
                    hasLoadingError = true
                    onError(it)
                },
                zkMode = zkMode,
            )
        }
    }
}

@Composable
fun PresentationFinalizationPageContent(
    /** How the wallet received the request, e.g. from a reader nearby or a relying party online. */
    type: PresentationType,
    serviceProviderLocalizedName: String?,
    serviceProviderLocalizedLocation: String,
    serviceProviderLogo: ImageBitmap? = null,
    trustListService: TrustListService,
    /** The validation of the relying party, whose report, if any, covers its trust; the page does not show it. */
    relyingPartyValidation: RelyingPartyValidationUi? = null,
    onAbort: () -> Unit,
    onSubmit: () -> Unit,
    isContinueEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    // A report of the relying party covers its trust, so it is evaluated separately only without one, e.g. for an
    // ISO mdoc request over the DC API without reader authentication
    val relyingPartyTrustState = remember(trustListService, type, relyingPartyValidation) {
        type.observeRelyingPartyTrust(trustListService).takeIf { relyingPartyValidation?.outcome == null }
    }?.collectAsState(initial = TrustState.EVALUATING)?.value
    Scaffold(
        bottomBar = {
            CommonBottomButtonsAbortContinue(
                text = stringResource(Res.string.prompt_send_above_data),
                onAbort = onAbort,
                onContinue = onSubmit.takeIf { isContinueEnabled },
                useBackButton = true,
                continueButtonLabel = Res.string.button_label_submit,
            )
        }
    ) {
        Column(
            modifier = Modifier.padding(it).fillMaxSize(),
        ) {
            val title = if (type.authenticatesAtRelyingParty) {
                stringResource(Res.string.heading_label_authenticate_at_device_screen)
            } else {
                stringResource(Res.string.heading_label_show_data_third_party)
            }
            ScreenHeading(title, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp))

            Column(
                modifier = Modifier.verticalScroll(state = rememberScrollState()).padding(16.dp),
            ) {
                DataRecipientDetails(
                    type = type,
                    serviceProviderLogo = serviceProviderLogo,
                    serviceProviderLocalizedName = serviceProviderLocalizedName,
                    serviceProviderLocalizedLocation = serviceProviderLocalizedLocation,
                    relyingPartyTrustState = relyingPartyTrustState,
                    relyingPartyValidation = relyingPartyValidation,
                )
                content()
            }
        }
    }
}
