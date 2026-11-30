package ui.presentation

data class CredentialQueryUiModelAttributeLabels(
    val attributesLocalized: List<String>,
    val otherAttributes: Int,
    val allowedAttributes: Map<String, Boolean>? = null
)