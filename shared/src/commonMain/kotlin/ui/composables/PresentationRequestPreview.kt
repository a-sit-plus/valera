package ui.composables

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import at.asitplus.catchingUnwrapped
import at.asitplus.openid.dcql.DCQLClaimsPathPointer
import at.asitplus.valera.resources.Res
import at.asitplus.valera.resources.text_label_alternative_and
import at.asitplus.valera.resources.text_label_alternative_or
import at.asitplus.valera.resources.text_label_intent_to_retain
import at.asitplus.wallet.app.common.IsoDeviceRequestConsentData
import at.asitplus.wallet.app.common.ZkMode
import at.asitplus.wallet.app.common.thirdParty.at.asitplus.wallet.lib.data.getLocalization
import at.asitplus.wallet.app.common.thirdParty.at.asitplus.wallet.lib.data.uiLabel
import at.asitplus.wallet.app.common.toDisplayString
import at.asitplus.wallet.lib.data.ConstantIndex
import org.jetbrains.compose.resources.stringResource
import ui.presentation.DCQLCredentialQueryUiModel
import ui.presentation.DCQLCredentialQueryUiModelAttributeLabels

@Composable
internal fun PresentationRequestLoadingIndicator() {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}

/**
 * What an ISO document request asks for, as the start page shows it: each requested data element with its
 * alternatives, e.g. "Age over 18 or Birth date" (ISO/IEC DIS 18013-5:2026, 10.2.4), marked if the verifier intends
 * to retain it, and, if [showZkMode], whether it asks for a zero-knowledge proof.
 */
@Composable
fun IsoDeviceRequestConsentData.toCredentialQueryUiModel(showZkMode: Boolean): DCQLCredentialQueryUiModel {
    val or = stringResource(Res.string.text_label_alternative_or)
    val and = stringResource(Res.string.text_label_alternative_and)
    val intentToRetain = stringResource(Res.string.text_label_intent_to_retain)
    return DCQLCredentialQueryUiModel(
        credentialRepresentationLocalized = ConstantIndex.CredentialRepresentation.ISO_MDOC.uiLabel(),
        credentialSchemeLocalized = scheme.uiLabel(),
        requestedAttributesLocalized = DCQLCredentialQueryUiModelAttributeLabels(
            attributesLocalized = attributes.map { path ->
                val label = (listOf(listOf(path)) + alternatives[path].orEmpty()).joinToString(" $or ") { set ->
                    set.joinToString(" $and ") { attributeLabel(it) }
                }
                if (intendsToRetain(path)) "$label ($intentToRetain)" else label
            },
            otherAttributes = 0,
        ),
        zkMode = if (showZkMode) zkMode else ZkMode.UNKNOWN,
    )
}

private fun IsoDeviceRequestConsentData.attributeLabel(path: DCQLClaimsPathPointer): String =
    catchingUnwrapped { scheme.getLocalization(path) }.getOrNull() ?: path.toDisplayString()
