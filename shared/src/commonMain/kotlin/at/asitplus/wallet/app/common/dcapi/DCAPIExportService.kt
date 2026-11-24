package at.asitplus.wallet.app.common.dcapi

import androidx.compose.ui.graphics.ImageBitmap
import at.asitplus.catchingUnwrapped
import at.asitplus.valera.resources.Res
import at.asitplus.valera.resources.app_display_name
import at.asitplus.valera.resources.text_label_mandatory_attributes
import at.asitplus.wallet.app.common.PlatformAdapter
import at.asitplus.wallet.app.common.dcapi.data.export.CredentialEntry
import at.asitplus.wallet.app.common.dcapi.data.export.CredentialRegistry
import at.asitplus.wallet.app.common.dcapi.data.export.IsoMdocEntry
import at.asitplus.wallet.app.common.dcapi.data.export.SdJwtEntry
import at.asitplus.wallet.app.common.decodeImage
import at.asitplus.wallet.app.common.thirdParty.at.asitplus.wallet.lib.data.isEuPid
import at.asitplus.wallet.app.common.thirdParty.at.asitplus.wallet.lib.data.isMdl
import at.asitplus.wallet.app.common.thirdParty.at.asitplus.wallet.lib.data.uiLabelNonCompose
import at.asitplus.wallet.lib.agent.SubjectCredentialStore
import at.asitplus.wallet.lib.agent.SubjectCredentialStore.StoreEntry.*
import at.asitplus.wallet.lib.data.CredentialScheme
import at.asitplus.wallet.lib.data.IsoMdocFallbackCredentialScheme
import at.asitplus.wallet.lib.data.SdJwtFallbackCredentialScheme
import at.asitplus.wallet.lib.openid.calcDcApiId
import data.credentials.CredentialAdapter.Companion.toComplexJson
import data.credentials.CredentialAdapter.Companion.toNamespaceAttributeMap
import data.credentials.EuPidCredentialAdapter
import data.credentials.MobileDrivingLicenceCredentialAdapter
import data.credentials.metadataLabel
import data.storage.StoreContainer
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import org.jetbrains.compose.resources.getString

class DCAPIExportService(private val platformAdapter: PlatformAdapter) {
    private val imageDecoder: (ByteArray) -> Result<ImageBitmap> = { platformAdapter.decodeImage(it) }

    suspend fun registerCredentialWithSystem(
        container: StoreContainer,
        scope: CoroutineScope
    ): DCAPIRegistrationResult {
        Napier.d("DC API: Preparing registration of updated credentials with the system")

        val credentialListEntries = container.credentials.mapNotNull { (_, storeEntry) ->
            catchingUnwrapped { storeEntry.toCredentialEntry() }
                .onFailure { Napier.w("Failed to convert credential to DC API entry", it) }
                .getOrNull()
        }

        val credentialRegistry = CredentialRegistry.create(credentialListEntries)
        return platformAdapter.registerWithDigitalCredentialsAPI(credentialRegistry, scope).also {
            Napier.d("DC API: Registering ${credentialRegistry.credentials.size} credentials with the system: $it")
        }
    }

    private suspend fun SubjectCredentialStore.StoreEntry.toCredentialEntry(): CredentialEntry? {
        if (this is Vc) return null

        val scheme = catchingUnwrapped { resolveScheme() }
            .onFailure {
                Napier.w("Failed to resolve credential metadata for DC API registration; using fallback", it)
            }
            .getOrElse { fallbackScheme() }

        return when (this) {
            is SdJwt -> CredentialEntry(
                title = scheme.uiLabelNonCompose(),
                subtitle = getString(Res.string.app_display_name),
                bitmap = extractPicture(scheme),
                sdJwtEntry = toSdJwtEntry(scheme),
                noClaimsRequestedText = getString(Res.string.text_label_mandatory_attributes),
            )

            is Iso -> CredentialEntry(
                title = scheme.uiLabelNonCompose(),
                subtitle = getString(Res.string.app_display_name),
                bitmap = extractPicture(scheme),
                isoEntry = toIsoEntry(scheme),
                noClaimsRequestedText = getString(Res.string.text_label_mandatory_attributes),
            )

            is Vc -> null
        }
    }

    private fun Iso.toIsoEntry(
        scheme: CredentialScheme,
    ): IsoMdocEntry = IsoMdocEntry(
        id = calcDcApiId(),
        docType = schemeIdentifier,
        isoNamespaces = toNamespaceAttributeMap()?.let {
            IsoMdocEntry.isoNamespacesFromNamespaceAttributeMap(it) { path -> scheme.metadataLabel(path) }
        } ?: mapOf()
    )

    private fun SdJwt.toSdJwtEntry(
        scheme: CredentialScheme,
    ): SdJwtEntry = SdJwtEntry.fromJson(
        jwtId = calcDcApiId(),
        verifiableCredentialType = schemeIdentifier,
        claims = requireNotNull(toComplexJson()) { "Unable to reconstruct SD-JWT claims for DC API export" },
        // VC-K's definition, so the picker agrees with VC-K's DCQL matching: a cnf whose key can't be read binds as well
        holderBound = isHolderBound(),
        attributeLabel = { path -> scheme.metadataLabel(path) },
    )

    private fun SubjectCredentialStore.StoreEntry.extractPicture(scheme: CredentialScheme) = scheme.let { s ->
        when {
            s.isMdl -> MobileDrivingLicenceCredentialAdapter.createFromStoreEntry(this, s, imageDecoder).portraitRaw
            s.isEuPid -> EuPidCredentialAdapter.createFromStoreEntry(this, s, imageDecoder).portraitRaw

            else -> null
        }
    }

    private fun SubjectCredentialStore.StoreEntry.fallbackScheme(): CredentialScheme = when (this) {
        is SdJwt -> SdJwtFallbackCredentialScheme(schemeIdentifier)
        is Iso -> IsoMdocFallbackCredentialScheme(schemeIdentifier)
        is Vc -> error("JWT VC credentials are not registered with the DC API")
    }
}
