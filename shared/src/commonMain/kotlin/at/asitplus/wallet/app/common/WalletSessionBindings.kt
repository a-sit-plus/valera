package at.asitplus.wallet.app.common

import data.storage.DataStoreService
import at.asitplus.wallet.app.common.keys.HolderKeyFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import org.multipaz.prompt.PromptModel

/**
 * Session-local dependencies supplied by the hosting activity.
 */
data class WalletSessionBindings(
    val intentState: IntentState,
    val sessionService: SessionService,
    val buildContext: BuildContext,
    val promptModel: PromptModel,
    val platformAdapter: PlatformAdapter,
    val dataStoreService: DataStoreService,
    val keystoreDispatcher: CoroutineDispatcher,
    val holderKeyFactory: HolderKeyFactory,
    val keystoreCapabilitiesChecker: KeystoreCapabilitiesChecker,
    /** Whether this process only resolves holder keys, see [at.asitplus.wallet.app.common.keys.HolderKeyManager]. */
    val resolveHolderKeysOnly: Boolean,
    /** Cancelled via [SessionHandle.onClose] when the session scope is replaced or closed. */
    val sessionCoroutineScope: CoroutineScope,
)
