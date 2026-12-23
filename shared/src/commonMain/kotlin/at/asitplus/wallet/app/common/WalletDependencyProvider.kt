package at.asitplus.wallet.app.common

import at.asitplus.wallet.app.common.keys.HolderKeyFactory
import at.asitplus.wallet.app.common.keys.PlatformHolderKeyFactory
import data.storage.DataStoreService
import data.storage.PersistentSubjectCredentialStore
import data.storage.PersistentTrustListStore
import io.github.aakira.napier.Antilog
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import org.multipaz.prompt.PromptModel

data class WalletDependencyProvider(
    val keystoreDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
    val holderKeyFactory: HolderKeyFactory = PlatformHolderKeyFactory(keystoreDispatcher),
    val keystoreCapabilitiesChecker: KeystoreCapabilitiesChecker = KeystoreCapabilitiesChecker(keystoreDispatcher, holderKeyFactory),
    val dataStoreService: DataStoreService,
    val platformAdapter: PlatformAdapter,
    var subjectCredentialStore: PersistentSubjectCredentialStore =
        PersistentSubjectCredentialStore(dataStoreService),
    var trustListStore: PersistentTrustListStore =
        PersistentTrustListStore(dataStoreService),
    val buildContext: BuildContext,
    val promptModel: PromptModel,
    val antilog: Antilog,
) {
    init {
        registerCredentialMetadata(buildContext, dataStoreService)

        Napier.takeLogarithm()
        Napier.base(antilog)
    }
}
