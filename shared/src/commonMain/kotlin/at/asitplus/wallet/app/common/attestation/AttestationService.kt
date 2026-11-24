package at.asitplus.wallet.app.common.attestation

import at.asitplus.catching
import at.asitplus.catchingUnwrapped
import at.asitplus.openid.ClientNonceResponse
import at.asitplus.signum.indispensable.josef.JsonWebToken
import at.asitplus.signum.indispensable.josef.JwsCompactTyped
import at.asitplus.signum.indispensable.josef.KeyAttestationJwt
import at.asitplus.wallet.app.common.BuildContext
import at.asitplus.wallet.app.common.HttpService
import at.asitplus.wallet.app.common.data.SettingsRepository
import at.asitplus.wallet.app.common.keys.HolderKeyFactory
import at.asitplus.wallet.lib.oauth2.OAuth2ProtocolClient.LoadInstanceAttestationInput
import at.asitplus.wallet.lib.oidvci.OpenId4VciClient.KeyAttestationInput
import io.github.aakira.napier.Napier
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.http.URLBuilder
import io.ktor.http.appendEncodedPathSegments
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class AttestationService(
    private val config: SettingsRepository,
    buildContext: BuildContext,
    httpService: HttpService,
    holderKeyFactory: HolderKeyFactory,
) {
    private val scope = CoroutineScope(Dispatchers.IO)
    private val httpClient = httpService.buildHttpClient()

    private fun challengeEndpoint() = config.walletProviderHost.map {
        URLBuilder(it).apply {
            appendEncodedPathSegments(PATH_NONCE)
        }
    }

    private val instanceAttestationHelper = InstanceAttestationHelper(
        config = config,
        httpClient = httpClient,
        buildContext = buildContext,
    )

    private val keyAttestationHelper = KeyAttestationHelper(config, httpClient, holderKeyFactory)
    suspend fun reset() {
        instanceAttestationHelper.reset()
    }

    suspend fun getInstanceAttestationKeyMaterial() = instanceAttestationHelper.keyMaterial()

    fun currentInstanceAttestation() = instanceAttestationHelper.currentInstanceAttestation()

    suspend fun restoreInstanceAttestation(attestation: JwsCompactTyped<JsonWebToken>) {
        instanceAttestationHelper.restoreInstanceAttestation(attestation)
    }

    suspend fun loadInstanceAttestation(input: LoadInstanceAttestationInput) = catching {
        ensureWalletProviderAttestationEnabled()
        requestInstanceAttestation(input)
    }

    /** Loads a key attestation of the keys of [input]. VC-K's proof creators check the attested keys. */
    suspend fun loadKeyAttestation(input: KeyAttestationInput) = catching {
        ensureWalletProviderAttestationEnabled()
        fetchKeyAttestation(input)
    }

    fun getWalletProviderHost() = config.walletProviderHost
    fun setWalletProviderHost(host: String) = scope.launch {
        config.set(walletProviderHost = host)
        reset()
    }

    private suspend fun requestInstanceAttestation(
        input: LoadInstanceAttestationInput,
    ): JwsCompactTyped<JsonWebToken> {
        Napier.d("AttestationService: Request new instance attestation")
        return instanceAttestationHelper.instanceAttestation(input.preferredClientStatusPeriod ?: PREFERRED_DEFAULT_TTL)
    }

    private suspend fun fetchKeyAttestation(
        input: KeyAttestationInput,
    ): JwsCompactTyped<KeyAttestationJwt> {
        require(input.keys.isNotEmpty()) { "No keys to attest" }
        Napier.d("AttestationService: Request new key attestation")
        val instanceAttestation = requestInstanceAttestation(
            LoadInstanceAttestationInput(
                authorizationServer = "",
                credentialIssuer = input.credentialIssuer ?: "",
                preferredClientStatusPeriod = PREFERRED_DEFAULT_TTL
            )
        )

        val pop = instanceAttestationHelper.buildProofOfPossession(
            audience = config.walletProviderHost.first(), nonce = getChallenge()
        )

        return keyAttestationHelper.requestKeyAttestation(
            keys = input.keys,
            instanceAttestation = instanceAttestation,
            pop = pop,
            nonce = input.clientNonce,
            preferredKeyStorageStatusPeriod = input.requirements?.preferredTtl,
            supportedAlgorithms = input.supportedAlgorithms
        )
    }


    private suspend fun getChallenge() = catchingUnwrapped {
        httpClient.get(challengeEndpoint().first().build()) {}.body<ClientNonceResponse>().clientNonce
    }.onFailure {
        Napier.e("AttestationService: Error receiving challenge. $it")
    }.getOrNull()

    private suspend fun ensureWalletProviderAttestationEnabled() {
        if (!config.walletProviderAttestationEnabled.first()) {
            throw WalletProviderAttestationDisabledException()
        }
    }

}

class WalletProviderAttestationDisabledException : IllegalStateException(
    "The issuing service requires wallet provider attestation, but wallet provider attestation is disabled in settings."
)
