package ui.composables.credentials

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import at.asitplus.openid.dcql.DCQLClaimsPathPointer
import at.asitplus.wallet.app.common.memberName
import at.asitplus.wallet.app.common.toDisplayString
import at.asitplus.wallet.lib.agent.SubjectCredentialStore
import data.Attribute
import data.credentials.HIDDEN_TOP_LEVEL_CLAIMS
import data.credentials.genericLabel
import data.credentials.metadataLabel
import data.credentials.toGenericAttributeList
import ui.composables.AttributeRepresentation
import ui.composables.LabeledContent
import ui.composables.PersonAttributeDetailCardHeading
import ui.models.ResolvedCredential

/**
 * Renders a credential that has no bespoke view by listing its disclosed claims, labelled from the resolved
 * scheme's SD-JWT VC Type Metadata where available, grouped by the first claim-path segment.
 */
@Composable
fun GenericMetadataCredentialView(
    credential: ResolvedCredential,
) {
    val storeEntry = credential.entry
    val grouped = remember(storeEntry) {
        storeEntry.toGenericAttributeList()
            // status and cnf are shown in their own cards (see GenericCredentialSummaryCardContent).
            .filterNot { it.first.memberName(0) in HIDDEN_TOP_LEVEL_CLAIMS }
            .sortedBy { it.first.toDisplayString() }
            .groupBy { it.first.memberName(0) ?: it.first.toDisplayString() }
    }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        grouped.forEach { (groupKey, items) ->
            // Show a group header only when there are multiple groups and this one has nested sub-claims
            // (e.g. address.region, address.locality). A single group would just duplicate the credential heading.
            if (grouped.size > 1 && items.any { it.first.size > 1 }) {
                val groupLabel = credential.scheme.metadataLabel(DCQLClaimsPathPointer(groupKey)) ?: groupKey
                PersonAttributeDetailCardHeading(
                    title = groupLabel,
                    iconText = groupLabel.take(2).uppercase(),
                )
            }
            items.forEach { (path, value) ->
                Attribute.fromValue(value)?.let { attribute ->
                    LabeledContent(
                        label = credential.scheme.metadataLabel(path) ?: path.genericLabel(),
                        modifier = Modifier.padding(bottom = 8.dp),
                    ) {
                        AttributeRepresentation(attribute)
                    }
                }
            }
        }
    }
}
