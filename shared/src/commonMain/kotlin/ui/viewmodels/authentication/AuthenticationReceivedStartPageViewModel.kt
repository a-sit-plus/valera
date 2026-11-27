package ui.viewmodels.authentication

import androidx.compose.ui.graphics.ImageBitmap
import at.asitplus.openid.TransactionDataBase64Url
import at.asitplus.openid.dcql.DCQLCredentialQueryIdentifier
import at.asitplus.wallet.app.common.TrustListService
import at.asitplus.wallet.app.common.relyingParty.RelyingPartyValidationUi
import at.asitplus.wallet.lib.data.CredentialPresentationRequest
import kotlinx.coroutines.flow.Flow
import ui.composables.TrustState
import ui.presentation.PresentationType

/**
 * The first page of a presentation, before any credential is chosen: who receives the data, how far the relying party
 * can be trusted, what it requests, and whether the user wants to continue, the same for every [type].
 */
class AuthenticationReceivedStartPageViewModel(
    val type: PresentationType,
    val serviceProviderLogo: ImageBitmap?,
    val serviceProviderLocalizedName: String?,
    val serviceProviderLocalizedLocation: String?,
    /** `null` while the request is being prepared. */
    val presentationRequest: CredentialPresentationRequest?,
    /** The DCQL credential queries the system already selected credentials for, e.g. in the DC API picker. */
    val credentialQueryIdsSelectedForPresentation: Set<DCQLCredentialQueryIdentifier> = emptySet(),
    /** The validation of the relying party, `null` if there is none yet, e.g. before the request is available. */
    val relyingPartyValidation: RelyingPartyValidationUi?,
    val transactionData: TransactionDataBase64Url? = null,
    val onAbort: () -> Unit,
    val onContinue: () -> Unit,
    trustListService: TrustListService,
) {
    /**
     * The trust of the relying party, only if no validation report covers it, e.g. for an ISO mdoc request over the
     * DC API without reader authentication, or before the request can be validated.
     */
    val relyingPartyTrust: Flow<TrustState>? = type.observeRelyingPartyTrust(trustListService)
        .takeIf { relyingPartyValidation?.outcome == null }
}
