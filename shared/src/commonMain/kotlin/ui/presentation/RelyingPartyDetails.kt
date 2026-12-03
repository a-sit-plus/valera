package ui.presentation

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import at.asitplus.valera.resources.Res
import at.asitplus.valera.resources.label_registration_cert_request
import at.asitplus.valera.resources.section_heading_data_recipient
import at.asitplus.valera.resources.text_label_recipient_unverified
import at.asitplus.valera.resources.trust_status_title
import at.asitplus.valera.resources.trust_status_title_preliminary
import at.asitplus.wallet.app.common.relyingParty.RelyingPartyValidationUi
import at.asitplus.wallet.app.common.relyingParty.ui.RelyingPartyValidationView
import org.jetbrains.compose.resources.stringResource
import ui.composables.DataDisplaySection
import ui.composables.LabeledText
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
        relyingPartyValidation = relyingPartyValidation,
    )
    relyingPartyValidation?.let {
        DataDisplaySection(title = stringResource(Res.string.label_registration_cert_request)) {
            RelyingPartyValidationView(it)
        }
    }
}

/**
 * Who receives the data of a presentation, as every page that sums it up shows it: the logo, the name, preferably from
 * its registration certificate, and the location of the relying party, and its trust if no validation report covers it.
 */
@Composable
fun DataRecipientDetails(
    type: PresentationType,
    serviceProviderLogo: ImageBitmap?,
    serviceProviderLocalizedName: String?,
    serviceProviderLocalizedLocation: String?,
    /** The trust of the relying party, `null` if a validation report covers it. */
    relyingPartyTrustState: TrustState?,
    /** The validation of the relying party, whose registration certificate may name it. */
    relyingPartyValidation: RelyingPartyValidationUi?,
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

    // The registration names the relying party itself, e.g. instead of the app that passes on its DC API request
    val registeredName = relyingPartyValidation?.registeredName
    val name = registeredName ?: serviceProviderLocalizedName?.takeIf { it.isNotBlank() }
    val isNameUnverified = registeredName != null && !relyingPartyValidation.accepted
    val location = serviceProviderLocalizedLocation?.takeIf { it.isNotBlank() }
    // The heading already says it is the recipient, so its name, address, and details need no labels: the address goes
    // below the name, or stands in for a missing name, and the details below it in grey. Over the DC API, the address
    // is the whole origin, and the details the app that passed on the request, e.g. a browser; otherwise, the address
    // is the host of the client identifier, and the details the whole client identifier
    val clientId = location?.takeUnless { type.locatesByOrigin }?.let { RecipientLocation.parse(it) }
    val address = if (type.locatesByOrigin) location else clientId?.host
    val title = name ?: address ?: location
    val details = if (type.locatesByOrigin) {
        type.callingApp?.takeIf { it.isNotBlank() }
    } else {
        clientId?.takeIf { it.value != title }?.technicalDetails
    }
    if (title == null && relyingPartyTrustState == null) return
    DataDisplaySection(title = stringResource(Res.string.section_heading_data_recipient)) {
        // Boxed like the other sections of the pages, e.g. the requested data
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                title?.let {
                    Column {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        // On a line of its own, so that it is not cut off with a long name
                        if (isNameUnverified) {
                            Text(
                                text = stringResource(Res.string.text_label_recipient_unverified),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        address?.takeIf { name != null }?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        details?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                relyingPartyTrustState?.let { trustState ->
                    val trustTitle = if (type.isRelyingPartyTrustPreliminary) {
                        Res.string.trust_status_title_preliminary
                    } else {
                        Res.string.trust_status_title
                    }
                    LabeledText(text = stringResource(trustState.displayVerifierText), label = stringResource(trustTitle))
                }
            }
        }
    }
}
