package ui.views.authentication

import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import at.asitplus.catching
import at.asitplus.openid.Base64URLTransactionDataSerializer
import at.asitplus.openid.QCertCreationAcceptance
import at.asitplus.openid.QesAuthorization
import at.asitplus.openid.TransactionDataBase64Url
import at.asitplus.signum.indispensable.io.Base64UrlStrict
import at.asitplus.signum.indispensable.josef.io.joseCompliantSerializer
import at.asitplus.valera.resources.Res
import at.asitplus.valera.resources.section_heading_transaction_data
import io.github.aakira.napier.Napier
import io.matthewnelson.encoding.core.Encoder.Companion.encodeToString
import org.jetbrains.compose.resources.stringResource
import ui.composables.LabeledText

@Composable
fun TransactionDataView(transactionData: TransactionDataBase64Url) {
    Column(modifier = Modifier) {
        var showContent by remember { mutableStateOf(false) }

        val density = LocalDensity.current
        val parsedTransactionData = catching {
            joseCompliantSerializer.decodeFromJsonElement(
                Base64URLTransactionDataSerializer,
                transactionData
            )
        }.onFailure { Napier.e("transactionData: error", it) }
            .getOrNull()
        Text(
            text = stringResource(Res.string.section_heading_transaction_data),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.SemiBold,
        )
        val typeProperty = when (parsedTransactionData) {
            is QCertCreationAcceptance -> "qcert_creation_acceptance"
            is QesAuthorization -> "qes_authorization"
            else -> null
        }
        Spacer(modifier = Modifier.height(8.dp))
        Column(modifier = Modifier.padding(start = 32.dp)) {
            Row {
                val paddingModifier = Modifier.padding(bottom = 16.dp)
                typeProperty?.let {
                    LabeledText(
                        label = "type",
                        text = it,
                        modifier = paddingModifier,
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.clickable(onClick = { showContent = !showContent })) {
                    Icon(
                        imageVector = when (showContent) {
                            true -> Icons.Outlined.ArrowUpward
                            else -> Icons.Outlined.ArrowDownward
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }

        }
        androidx.compose.animation.AnimatedVisibility(
            visible = showContent,
            enter = slideInVertically {
                with(density) { -20.dp.roundToPx() }
            } + expandVertically(
                expandFrom = Alignment.Top
            ) + fadeIn(
                initialAlpha = 0.3f
            ),
            exit = slideOutVertically {
                with(density) { 20.dp.roundToPx() }
            } + shrinkVertically(
                shrinkTowards = Alignment.Bottom
            ) + fadeOut(
                targetAlpha = 0f
            )
        ) {
            val paddingModifier = Modifier.padding(bottom = 16.dp)
            Column(modifier = Modifier.padding(start = 32.dp)) {
                when (parsedTransactionData) {
                    is QCertCreationAcceptance -> {
                        LabeledText(
                            label = "QC_terms_conditions_uri",
                            text = parsedTransactionData.qcTermsConditionsUri,
                            modifier = paddingModifier,
                        )
                        LabeledText(
                            label = "QC_hash",
                            text = parsedTransactionData.qcHash.encodeToString(Base64UrlStrict),
                            modifier = paddingModifier,
                        )
                        LabeledText(
                            label = "QC_hashAlgorithmOID",
                            text = parsedTransactionData.qcHashAlgorithmOid.toString(),
                            modifier = paddingModifier,
                        )
                    }

                    is QesAuthorization -> {
                        parsedTransactionData.processID?.let {
                            LabeledText(
                                label = "processID",
                                text = it,
                                modifier = paddingModifier,
                            )
                        }
                        parsedTransactionData.credentialID?.let {
                            LabeledText(
                                label = "credentialID",
                                text = it,
                                modifier = paddingModifier,
                            )
                        }
                        parsedTransactionData.signatureQualifier?.let {
                            LabeledText(
                                label = "signatureQualifier",
                                text = it.toString(),
                                modifier = paddingModifier,
                            )
                        }
                    }

                    else -> {
                        // can't show anything
                    }
                }
                parsedTransactionData?.transactionDataHashAlgorithms?.let {
                    LabeledText(
                        label = "transaction_data_hashes_alg",
                        text = it.toString(),
                        modifier = paddingModifier,
                    )
                }
                parsedTransactionData?.credentialIds?.let {
                    LabeledText(
                        label = "credential_ids",
                        text = it.toString(),
                        modifier = paddingModifier,
                    )
                }
            }
        }
    }
}
