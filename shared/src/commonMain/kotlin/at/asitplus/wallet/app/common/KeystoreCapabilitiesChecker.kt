package at.asitplus.wallet.app.common

import at.asitplus.catchingUnwrapped
import at.asitplus.signum.supreme.os.PlatformSigningProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** Checks platform keystore capabilities. Calls use the session's shared keystore dispatcher. */
class KeystoreCapabilitiesChecker(
    private val dispatcher: CoroutineDispatcher,
) {
    suspend fun testSigner(): Boolean = withContext(dispatcher) {
        catchingUnwrapped {
            PlatformSigningProvider.let { provider ->
                // Best effort, there may be no key to delete yet
                val _ = provider.deleteSigningKey(Configuration.KS_CAPABILITY_ALIAS)
                provider.createSigningKey(Configuration.KS_CAPABILITY_ALIAS)
            }
        }.isSuccess
    }

    suspend fun testAttestation(): Boolean = withContext(dispatcher) {
        catchingUnwrapped {
            // Best effort, there may be no key to delete yet
            val _ = PlatformSigningProvider.deleteSigningKey(Configuration.KS_CAPABILITY_ALIAS)
            PlatformSigningProvider.createSigningKey(Configuration.KS_CAPABILITY_ALIAS) {
                ec {}
                hardware {
                    attestation {
                        this.challenge = "CHALLENGE".encodeToByteArray()
                    }
                }
            }.getOrThrow()
        }.isSuccess
    }
}
