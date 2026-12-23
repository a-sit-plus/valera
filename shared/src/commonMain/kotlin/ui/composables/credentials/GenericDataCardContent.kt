package ui.composables.credentials

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import at.asitplus.openid.dcql.DCQLClaimsPathPointer
import at.asitplus.wallet.app.common.toDisplayString
import at.asitplus.wallet.lib.data.CredentialScheme
import data.PersonalDataCategory
import data.credentials.CredentialAdapter
import data.credentials.CredentialAttributeCategorization
import data.credentials.metadataLabel
import ui.composables.AttributeRepresentation
import ui.composables.LabeledContent


@Composable
fun GenericDataCardContent(
    credentialScheme: CredentialScheme,
    attributes: List<Pair<DCQLClaimsPathPointer, @Composable () -> Unit>>,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        attributes.mapIndexed { index, it ->
            LabeledContent(
                label = credentialScheme.metadataLabel(it.first) ?: it.first.toDisplayString(),
                content = it.second,
                modifier = if (index == attributes.lastIndex) {
                    Modifier
                } else {
                    Modifier.padding(bottom = 8.dp)
                }
            )
        }
    }
}

fun getGenericAttributeRepresentations(
    credentialScheme: CredentialScheme,
    personalDataCategory: PersonalDataCategory,
    credentialAdapter: CredentialAdapter,
): List<Pair<DCQLClaimsPathPointer, @Composable () -> Unit>> {
    val attributeCategorization = CredentialAttributeCategorization.load(
        credentialScheme,
        credentialAdapter.representation
    )[personalDataCategory]
        ?: throw IllegalStateException("credentialAttributeCategorization")

    val attributes = attributeCategorization.flatMap { virtualCategory ->
        virtualCategory.second?.map { virtualCategory.first + it } ?: listOf(virtualCategory.first)
    }

    return attributes.mapNotNull { attributeName ->
        credentialAdapter.getAttribute(attributeName)?.let { attribute ->
            attributeName to {
                AttributeRepresentation(attribute)
            }
        }
    }
}
