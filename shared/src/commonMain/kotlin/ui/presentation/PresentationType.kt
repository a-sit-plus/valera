package ui.presentation

import at.asitplus.openid.RequestParametersFrom
import at.asitplus.signum.indispensable.pki.CertificateChain
import at.asitplus.wallet.app.common.TrustListService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import ui.composables.TrustState

/**
 * How the wallet received a presentation request, which decides how the presentation pages address the relying party
 * and where they take its trust from, if no validation report of the relying party covers it.
 */
sealed interface PresentationType {

    /** The user authenticates at the relying party, e.g. logs in online, rather than showing data to a third party. */
    val authenticatesAtRelyingParty: Boolean

    /** Whether the pages can show how the relying party asks for each credential, e.g. as a zero-knowledge proof. */
    val showsZkMode: Boolean
        get() = true

    /** Whether [observeRelyingPartyTrust] is decided before the request is validated, so it may change. */
    val isRelyingPartyTrustPreliminary: Boolean
        get() = false

    /** The trust of the relying party, by the Lists of Trusted Entities. */
    fun observeRelyingPartyTrust(trustListService: TrustListService): Flow<TrustState>

    /** To a reader nearby, over BLE or NFC (ISO/IEC 18013-5), which authenticates with [readerCertificateChain]. */
    data class Proximity(val readerCertificateChain: CertificateChain?) : PresentationType {
        override val authenticatesAtRelyingParty get() = false

        override fun observeRelyingPartyTrust(trustListService: TrustListService) =
            trustListService.observeTrustStateForCertChain(flowOf(readerCertificateChain))
    }

    /** To a relying party online that sent [request], over OpenID4VP or the Digital Credentials API. */
    data class Remote(val request: RequestParametersFrom<*>) : PresentationType {
        override val authenticatesAtRelyingParty get() = true

        override fun observeRelyingPartyTrust(trustListService: TrustListService) =
            trustListService.observeTrustStateForRelyingParty(flowOf(request))
    }

    /**
     * To a relying party over the Digital Credentials API on iOS, before the request is available to validate:
     * Apple's parsed request names the calling [origin], if any, and the certificate chain of the reader, if any, but
     * not how it asks for each credential, which only the full request after continuing tells.
     */
    data class IosDcApiPreRequest(
        val origin: String?,
        val readerCertificateChain: CertificateChain?,
    ) : PresentationType {
        override val authenticatesAtRelyingParty get() = !origin.isNullOrBlank()
        override val showsZkMode get() = false
        override val isRelyingPartyTrustPreliminary get() = true

        override fun observeRelyingPartyTrust(trustListService: TrustListService) =
            readerCertificateChain?.let { trustListService.observeTrustStateForCertChain(flowOf(it)) }
                ?: flowOf(TrustState.UNKNOWN)
    }
}
