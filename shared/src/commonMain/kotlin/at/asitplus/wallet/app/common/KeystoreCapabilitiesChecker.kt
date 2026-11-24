package at.asitplus.wallet.app.common

import at.asitplus.catchingUnwrapped
import at.asitplus.signum.supreme.os.PlatformSigningProvider
import at.asitplus.wallet.app.common.keys.HolderKeyFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Checks platform keystore capabilities. Calls use the session's shared keystore dispatcher. */
class KeystoreCapabilitiesChecker(
    private val dispatcher: CoroutineDispatcher,
    private val holderKeyFactory: HolderKeyFactory,
) {
    private val capabilityKeyMutex = Mutex()

    /** Whether a key with the holder key profile can be created on this device. */
    suspend fun testSigner(): Boolean = capabilityKeyMutex.withLock {
        catchingUnwrapped {
            // Best effort, there may be no key to delete yet
            catchingUnwrapped { holderKeyFactory.delete(Configuration.KS_CAPABILITY_ALIAS) }
            holderKeyFactory.create(Configuration.KS_CAPABILITY_ALIAS)
        }.isSuccess
    }

    suspend fun testAttestation(): Boolean = capabilityKeyMutex.withLock {
        withContext(dispatcher) {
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
}
