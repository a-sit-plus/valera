package ui.presentation

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import at.asitplus.valera.resources.Res
import at.asitplus.valera.resources.attribute_friendly_name_data_recipient_location
import at.asitplus.valera.resources.attribute_friendly_name_data_recipient_name
import at.asitplus.valera.resources.label_registration_cert_request
import at.asitplus.valera.resources.section_heading_data_recipient
import at.asitplus.valera.resources.trust_status_title
import at.asitplus.valera.resources.trust_status_title_preliminary
import at.asitplus.wallet.app.common.relyingParty.RelyingPartyValidationUi
import at.asitplus.wallet.app.common.relyingParty.ui.RelyingPartyValidationView
import org.jetbrains.compose.resources.stringResource
import ui.composables.DataDisplaySection
import ui.composables.TrustState
import ui.composables.displayVerifierText

/**
 * The relying party of a presentation, as the first page of the presentation shows it: the [DataRecipientDetails],
 * and its validation.
 */
@Composable
fun RelyingPartyDetails(
    type: PresentationType,
    serviceProviderLogo: ImageBitmap?,
    serviceProviderLocalizedName: String?,
    serviceProviderLocalizedLocation: String?,
    /** The trust of the relying party, `null` if a validation report covers it. */
    relyingPartyTrustState: TrustState?,
    relyingPartyValidation: RelyingPartyValidationUi?,
) {
    DataRecipientDetails(
        type = type,
        serviceProviderLogo = serviceProviderLogo,
        serviceProviderLocalizedName = serviceProviderLocalizedName,
        serviceProviderLocalizedLocation = serviceProviderLocalizedLocation,
        relyingPartyTrustState = relyingPartyTrustState,
    )
    relyingPartyValidation?.let {
        DataDisplaySection(title = stringResource(Res.string.label_registration_cert_request)) {
            RelyingPartyValidationView(it)
        }
    }
}

/**
 * Who receives the data of a presentation, as every page that sums it up shows it: the logo, name, and location of
 * the relying party, and its trust if no validation report covers it.
 */
@Composable
fun DataRecipientDetails(
    type: PresentationType,
    serviceProviderLogo: ImageBitmap?,
    serviceProviderLocalizedName: String?,
    serviceProviderLocalizedLocation: String?,
    /** The trust of the relying party, `null` if a validation report covers it. */
    relyingPartyTrustState: TrustState?,
) {
    if (serviceProviderLogo != null) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Image(
                bitmap = serviceProviderLogo,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.height(64.dp),
            )
        }
    }

    DataDisplaySection(
        title = stringResource(Res.string.section_heading_data_recipient),
        data = listOfNotNull(
            serviceProviderLocalizedName?.let {
                stringResource(Res.string.attribute_friendly_name_data_recipient_name) to it
            },
            serviceProviderLocalizedLocation?.takeIf { value -> value.isNotBlank() }?.let {
                stringResource(Res.string.attribute_friendly_name_data_recipient_location) to it
            },
            relyingPartyTrustState?.let { trustState ->
                val trustTitle = if (type.isRelyingPartyTrustPreliminary) {
                    Res.string.trust_status_title_preliminary
                } else {
                    Res.string.trust_status_title
                }
                stringResource(trustTitle) to stringResource(trustState.displayVerifierText)
            },
        ),
    )
}
