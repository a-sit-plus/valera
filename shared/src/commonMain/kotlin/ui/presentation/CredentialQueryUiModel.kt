package ui.presentation

import at.asitplus.wallet.app.common.ZkMode

data class CredentialQueryUiModel(
    val credentialRepresentationLocalized: String?,
    val credentialSchemeLocalized: String,
    val requestedAttributesLocalized: CredentialQueryUiModelAttributeLabels?,
    val zkMode: ZkMode = ZkMode.UNKNOWN,
)

