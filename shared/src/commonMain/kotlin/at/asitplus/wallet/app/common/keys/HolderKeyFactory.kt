package at.asitplus.wallet.app.common.keys

import at.asitplus.openid.KeyAttestationRequired
import at.asitplus.signum.indispensable.ECCurve
import at.asitplus.signum.supreme.dsl.REQUIRED
import at.asitplus.signum.supreme.os.PlatformSigningProvider
import at.asitplus.signum.supreme.sign.Signer
import at.asitplus.wallet.app.common.Configuration
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/** The storage profile this backend declares in key attestations. */
data class HolderKeyStorageProfile(
    val keyStorage: Set<String>,
    val userAuthentication: Set<String>,
) {
    /** Whether the issuer accepts this backend's declared storage and user-authentication values. */
    fun compliesWith(required: KeyAttestationRequired?): Boolean =
        required?.keyStorage?.containsAll(keyStorage) != false &&
            required?.userAuthentication?.containsAll(userAuthentication) != false

    /** Fails with [KeyStorageNotCompliantException] unless [compliesWith]. */
    fun requireCompliance(required: KeyAttestationRequired?) {
        if (!compliesWith(required)) throw KeyStorageNotCompliantException(
            "The keystore ($keyStorage, user authentication $userAuthentication) does not meet the key storage " +
                "requirements of the issuer (key storage ${required?.keyStorage}, " +
                "user authentication ${required?.userAuthentication})"
        )
    }
}

/** Creates, loads and deletes holder keys by alias, and declares its key attestation profile. */
interface HolderKeyFactory {
    val attestationProfile: HolderKeyStorageProfile
    suspend fun create(alias: String): Signer

    /** `null` if there is no key under [alias]. */
    suspend fun load(alias: String): Signer?

    /** Deletes by [alias], also if its signer cannot be loaded; succeeds if the key is already absent. */
    suspend fun delete(alias: String)
}

/**
 * [HolderKeyFactory] on the platform keystore: EC P-256 keys bound to biometry, in secure hardware only, so creation
 * fails without it, e.g. on an Android emulator.
 */
class PlatformHolderKeyFactory(
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
) : HolderKeyFactory {

    override val attestationProfile = HolderKeyStorageProfile(
        keyStorage = setOf("iso_18045_moderate"),
        userAuthentication = setOf("iso_18045_moderate"),
    )

    override suspend fun create(alias: String): Signer = withContext(dispatcher) {
        PlatformSigningProvider.createSigningKey(alias = alias) {
            ec {
                curve = ECCurve.SECP_256_R_1
                purposes {
                    keyAgreement = true
                    signing = true
                }
            }
            hardware {
                backing = REQUIRED
                protection {
                    factors {
                        biometry = true
                    }
                    timeout = Configuration.BIOMETRIC_TIMEOUT
                }
            }
        }.getOrThrow()
    }

    override suspend fun load(alias: String): Signer? = withContext(dispatcher) {
        PlatformSigningProvider.getSignerForKey(alias).onFailure {
            Napier.e("HolderKeyFactory: getSignerForKey failed!", it)
        }.getOrNull()
    }

    override suspend fun delete(alias: String): Unit = withContext(dispatcher) {
        PlatformSigningProvider.deleteSigningKey(alias).getOrThrow()
    }
}

/** The keystore's declared key profile does not meet the issuer's requirements (ARF WUA_05a). */
class KeyStorageNotCompliantException(message: String) : IllegalStateException(message)
