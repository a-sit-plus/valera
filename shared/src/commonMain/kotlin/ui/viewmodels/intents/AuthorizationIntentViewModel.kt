package ui.viewmodels.intents

import at.asitplus.wallet.app.common.WalletMain
import domain.BuildAuthenticationConsentPageFromAuthenticationRequestUriUseCase
import io.github.aakira.napier.Napier
import ui.navigation.routes.Route
import kotlin.time.TimeSource

class AuthorizationIntentViewModel(
    val walletMain: WalletMain,
    val uri: String,
    val onSuccess: (Route) -> Unit,
    val onFailure: (Throwable) -> Unit
) {

    suspend fun process() {
        val consentPageBuilder =
            BuildAuthenticationConsentPageFromAuthenticationRequestUriUseCase(
                presentationService = walletMain.presentationService,
            )
        // Logs how long loading and validating the request takes, e.g. to tell where a request stays loading
        val started = TimeSource.Monotonic.markNow()
        Napier.d("AuthorizationIntentViewModel: loading the request")
        consentPageBuilder(uri).unwrap().onSuccess {
            Napier.d("AuthorizationIntentViewModel: loaded the request in ${started.elapsedNow()}")
            onSuccess(it)
        }.onFailure {
            Napier.d("AuthorizationIntentViewModel: failed to load the request in ${started.elapsedNow()}")
            onFailure(it)
        }
    }
}
