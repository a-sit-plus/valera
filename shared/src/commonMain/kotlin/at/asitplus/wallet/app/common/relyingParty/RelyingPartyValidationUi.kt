package at.asitplus.wallet.app.common.relyingParty

import at.asitplus.etsi.relyingParty.WrpLangString
import at.asitplus.etsi.relyingParty.WrpPayload
import at.asitplus.wallet.app.common.validation.ArtifactKind
import at.asitplus.wallet.app.common.validation.CheckState
import at.asitplus.wallet.app.common.validation.FindingUi
import at.asitplus.wallet.app.common.validation.UnregisteredRequestUi
import at.asitplus.wallet.app.common.validation.ValidationOutcomeUi
import at.asitplus.wallet.app.common.validation.flatten
import at.asitplus.wallet.app.common.validation.toUi
import at.asitplus.wallet.lib.validation.RelyingPartyValidationResult
import at.asitplus.wallet.lib.validation.ValidationReport
import kotlinx.serialization.Serializable

/**
 * The validation of the relying party of a presentation request, as shown to the user: the report of the request,
 * with its access certificate (WRPAC) and registration certificates (WRPRC), and what the relying party is registered
 * for.
 */
@Serializable
data class RelyingPartyValidationUi(
    /** `null` if the request has no report, e.g. an ISO mdoc request over the DC API without a WRPRC. */
    val outcome: ValidationOutcomeUi?,
    /** What the registration certificate of the relying party says, whether or not it is valid. */
    val registration: WrpDisplayInfo?,
) {
    private val registrationCertificates
        get() = outcome?.root?.flatten()?.filter { it.kind == ArtifactKind.REGISTRATION_CERTIFICATE }.orEmpty()

    /** Whether the request carries no registration certificate. */
    val registrationMissing: Boolean
        get() = registrationCertificates.none()

    /** Whether every registration certificate of the request has been accepted. */
    val registrationVerified: Boolean
        get() = !registrationMissing && registrationCertificates.all { it.accepted }

    /**
     * The name the registration certificate gives the relying party: its trade name, or else its legal name, whether
     * or not the certificate has been verified, see [accepted].
     */
    val registeredName: String?
        get() = registration?.let { it.name ?: it.subjectName }

    /** Whether the report has been accepted, which verifies the registration of the relying party too. */
    val accepted: Boolean
        get() = outcome?.accepted == true

    /** Whether the request is not signed, so that its sender could not be authenticated. */
    val unsigned: Boolean
        get() = outcome?.root?.takeIf { it.kind == ArtifactKind.REQUEST_OBJECT }
            ?.checks?.any { it.name == "signature" && it.state == CheckState.NOT_APPLICABLE } == true

    /** The requests of the relying party its registration does not cover, with what of them is registered. */
    val unregisteredRequests: List<UnregisteredRequestUi>
        get() = registrationCertificates
            .flatMap { it.checks.asSequence() }
            .mapNotNull { it.finding as? FindingUi.Unregistered }
            .flatMap { it.requests.asSequence() }
            .toList()

    companion object {
        /**
         * The validation of the relying party of a request with its [report], and the result for its [relyingParty],
         * which carries what its WRPRCs say, see [RelyingPartyValidationResult.untrustedRegistrations].
         */
        fun of(report: ValidationReport?, relyingParty: RelyingPartyValidationResult?) = RelyingPartyValidationUi(
            outcome = report?.toUi(),
            registration = relyingParty?.untrustedRegistrations?.firstOrNull()?.toDisplayInfo(),
        )

        /** The validation of the relying party of a proximity request, whose report is the one of [result]. */
        fun of(result: RelyingPartyValidationResult) = of(result.report, result)
    }
}

@Serializable
data class WrpDisplayInfo(
    /** The trade name, common name, or service name of the relying party. */
    val name: String?,
    val purpose: List<WrpLangString>?,
    val country: String?,
    val infoUri: String?,
    val supportUri: String?,
    /** The legal name of the relying party, or the given and family name of a natural person. */
    val subjectName: String? = null,
)

private fun WrpPayload.toDisplayInfo() = WrpDisplayInfo(
    name = name?.takeIf { it.isNotBlank() },
    purpose = purpose,
    country = country,
    infoUri = infoUri,
    supportUri = supportUri,
    subjectName = subjectLegalNames?.firstOrNull { it.isNotBlank() }
        ?: listOfNotNull(subjectGivenName, subjectFamilyName).joinToString(" ").takeIf { it.isNotBlank() },
)
