package at.asitplus.wallet.app

import App
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import at.asitplus.catchingUnwrapped
import at.asitplus.openid.OidcUserInfo
import at.asitplus.openid.OidcUserInfoExtended
import at.asitplus.openid.dcql.DCQLClaimsPathPointer
import at.asitplus.signum.indispensable.io.Base64Strict
import at.asitplus.valera.resources.Res
import at.asitplus.valera.resources.button_label_continue
import at.asitplus.valera.resources.button_label_open_url
import at.asitplus.valera.resources.button_label_start
import at.asitplus.valera.resources.button_label_submit
import at.asitplus.valera.resources.content_description_portrait
import at.asitplus.valera.resources.heading_label_authentication_success
import at.asitplus.valera.resources.prompt_send_above_data
import at.asitplus.wallet.app.common.BuildContext
import at.asitplus.wallet.app.common.BuildType
import at.asitplus.wallet.app.common.CapabilitiesData
import at.asitplus.wallet.app.common.CapabilitiesService
import at.asitplus.wallet.app.common.dcapi.DigitalCredentialsPermission
import at.asitplus.wallet.app.common.IntentState
import at.asitplus.wallet.app.common.KeystoreCapabilitiesChecker
import at.asitplus.wallet.app.common.PlatformAdapter
import at.asitplus.wallet.app.common.SESSION_NAME
import at.asitplus.wallet.app.common.SessionHandle
import at.asitplus.wallet.app.common.SessionService
import at.asitplus.wallet.app.common.WalletDependencyProvider
import at.asitplus.wallet.app.common.WalletSessionBindings
import at.asitplus.wallet.app.common.di.appModule
import at.asitplus.wallet.app.common.keys.HolderKeyManager
import at.asitplus.wallet.app.common.keys.InMemoryHolderKeyFactory
import at.asitplus.wallet.app.common.validation.ValidationPolicies
import at.asitplus.wallet.app.common.validation.describeProblems
import at.asitplus.wallet.eupidsdjwt.EU_PID_SD_JWT_VCT
import at.asitplus.wallet.eupidsdjwt.EuPidSdJwtDataElements
import at.asitplus.wallet.lib.RequestOptionsCredential
import at.asitplus.wallet.lib.agent.ClaimToBeIssued
import at.asitplus.wallet.lib.agent.CredentialToBeIssued
import at.asitplus.wallet.lib.agent.EphemeralKeyWithoutCert
import at.asitplus.wallet.lib.agent.HolderAgent
import at.asitplus.wallet.lib.agent.Issuer
import at.asitplus.wallet.lib.agent.IssuerAgent
import at.asitplus.wallet.lib.data.ConstantIndex.CredentialRepresentation.SD_JWT
import at.asitplus.wallet.lib.data.SdJwtCredentialScheme
import at.asitplus.wallet.lib.data.SdJwtFallbackCredentialScheme
import at.asitplus.wallet.lib.data.rfc3986.toUri
import at.asitplus.wallet.lib.openid.AuthnResponseResult
import at.asitplus.wallet.lib.openid.ClientIdScheme
import at.asitplus.wallet.lib.openid.CreationOptions
import at.asitplus.wallet.lib.openid.CredentialPresentationRequestBuilder
import at.asitplus.wallet.lib.openid.OpenId4VpRequestOptions
import at.asitplus.wallet.lib.openid.OpenId4VpVerifier
import at.asitplus.wallet.lib.validation.CredentialValidationInput
import data.storage.AntilogAdapter
import data.storage.DummyDataStoreService
import io.matthewnelson.encoding.core.Decoder.Companion.decodeToByteArray
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.jetbrains.compose.resources.getString
import org.koin.compose.KoinApplication
import org.koin.compose.koinInject
import org.koin.core.module.dsl.scopedOf
import org.koin.core.qualifier.named
import org.koin.dsl.binds
import org.koin.dsl.koinConfiguration
import org.koin.dsl.module
import org.koin.mp.KoinPlatform
import org.multipaz.prompt.PromptModel
import org.multipaz.prompt.Reason
import ui.navigation.routes.RoutePrerequisites

/**
 * How long to wait for steps that issue, decode, or validate credentials, or exchange a presentation. A freshly
 * booted emulator still busy with post-boot work needed more than 10 seconds to show a stored credential.
 */
private const val SLOW_STEP_TIMEOUT_MILLIS = 30_000L

@OptIn(ExperimentalUuidApi::class, ExperimentalTestApi::class)
@ExperimentalMaterial3Api
fun ComposeUiTest.endToEndTest() {
    try {
        runEndToEndTest()
    } catch (cause: Throwable) {
        throw AssertionError("${cause.message}\n${onRoot(useUnmergedTree = true).printToString()}", cause)
    }
}

@OptIn(ExperimentalUuidApi::class, ExperimentalTestApi::class)
@ExperimentalMaterial3Api
private fun ComposeUiTest.runEndToEndTest() {
    val startText = runBlocking { getString(Res.string.button_label_start) }
    val portraitText = runBlocking { getString(Res.string.content_description_portrait) }
    val continueText = runBlocking { getString(Res.string.button_label_continue) }
    val submitText = runBlocking { getString(Res.string.button_label_submit) }
    val openUrlText = runBlocking { getString(Res.string.button_label_open_url) }
    val authenticationSuccessText = runBlocking { getString(Res.string.heading_label_authentication_success) }
    val sendDataPromptText = runBlocking { getString(Res.string.prompt_send_above_data) }
    val redirectUrl = CompletableDeferred<String>()
    val credentialIssued = CompletableDeferred<Unit>()
    val intentState = IntentState()

    setContent {
        val platformAdapter = getPlatformAdapter()

        val walletDependencyProvider = remember(platformAdapter) {
            createWalletDependencyProvider(
                RecordingPlatformAdapter(platformAdapter) {
                    redirectUrl.complete(it)
                }
            )
        }

        val capabilitiesModule = remember {
            module {
                scope(named(SESSION_NAME)) {
                    scopedOf(::DummyCapabilitiesService) binds arrayOf(CapabilitiesService::class)
                }
            }
        }

        KoinApplication(
            configuration = koinConfiguration {
                modules(appModule(), capabilitiesModule, module { single { walletDependencyProvider.buildContext } })
            }
        ) {
            val sessionService = remember(walletDependencyProvider, intentState) {
                SessionService().apply {
                    initialize {
                        val sessionCoroutineScope = CoroutineScope(
                            SupervisorJob() + Dispatchers.Default
                        )
                        val scope = KoinPlatform.getKoin().createScope(
                            "test-session:${Uuid.random()}",
                            named(SESSION_NAME)
                        )
                        scope.declare(
                            WalletSessionBindings(
                                intentState = intentState,
                                sessionService = this,
                                buildContext = walletDependencyProvider.buildContext,
                                promptModel = walletDependencyProvider.promptModel,
                                platformAdapter = walletDependencyProvider.platformAdapter,
                                dataStoreService = walletDependencyProvider.dataStoreService,
                                keystoreDispatcher = walletDependencyProvider.keystoreDispatcher,
                                holderKeyFactory = walletDependencyProvider.holderKeyFactory,
                                keystoreCapabilitiesChecker = walletDependencyProvider.keystoreCapabilitiesChecker,
                                resolveHolderKeysOnly = false,
                                sessionCoroutineScope = sessionCoroutineScope
                            )
                        )
                        SessionHandle(scope = scope) {
                            sessionCoroutineScope.cancel()
                        }
                    }
                }
            }

            DisposableEffect(sessionService) {
                onDispose {
                    // runComposeUiTest waits for composition-owned work to finish. The session
                    // and prompt model intentionally outlive individual routes, so the test must
                    // close them when its composition is torn down.
                    sessionService.close()
                    walletDependencyProvider.promptModel.promptModelScope.cancel()
                }
            }

            CompositionLocalProvider(
                LocalLifecycleOwner provides TestLifecycleOwner()
            ) {
                App(
                    sessionService = sessionService,
                    intentState = intentState
                )
            }

            val holderAgent: HolderAgent = koinInject(scope = sessionService.scope.value)
            // The app's holder keys, in memory instead of the platform keystore, see createWalletDependencyProvider
            val holderKeyManager: HolderKeyManager = koinInject(scope = sessionService.scope.value)

            LaunchedEffect(Unit) {
                println("InstrumentedTests: starting credential issuance setup")
                val issuer = IssuerAgent(
                    keyMaterial = EphemeralKeyWithoutCert(),
                    identifier = "https://issuer.example.com/".toUri(),
                    statusListAgent = null,
                )
                catchingUnwrapped {
                    // A new holder key, as for a credential request, so presenting resolves it like any other
                    val holderKey = holderKeyManager.allocateForIssuance(keyAttestationRequired = null)
                    val issued = issuer.issueCredential(
                        CredentialToBeIssued.VcSd(
                            getAttributes(),
                            Clock.System.now().plus(60.minutes),
                            pidSdJwtScheme(),
                            holderKey.publicKey,
                            OidcUserInfoExtended(userInfo = OidcUserInfo(subject = ""))
                        )
                    ).getOrThrow() as Issuer.IssuedCredential.VcSdJwt
                    // The ephemeral issuer has no certificate, so the credential is stored like one the user kept
                    // although its issuer is not trusted
                    val prepared = holderAgent.prepareCredentialStorageBoundTo(
                        input = CredentialValidationInput.SdJwtVc(issued.signedSdJwtVc.serialize()),
                        scheme = pidSdJwtScheme(),
                        policy = ValidationPolicies.lenient,
                        expectedHolderKeys = setOf(holderKey.publicKey),
                    ).getOrThrow()
                    val result = holderAgent.storeAccepted(prepared).getOrThrow()
                    checkNotNull(result.storedEntry) { result.validation.report.describeProblems() }
                }.onSuccess {
                    println("InstrumentedTests: credential issuance setup completed")
                    credentialIssued.complete(Unit)
                }.onFailure {
                    println("InstrumentedTests: credential issuance setup failed: ${it::class.simpleName}: ${it.message}")
                    credentialIssued.completeExceptionally(it)
                    throw it
                }
            }
        }
    }

    waitUntil(timeoutMillis = SLOW_STEP_TIMEOUT_MILLIS) { credentialIssued.isCompleted }
    runBlocking { credentialIssued.await() }

    waitUntilExactlyOneExists(hasText(startText))
    onNodeWithText(startText).performClick()
    onNodeWithText(continueText).performClick()
    waitUntilDoesNotExist(hasText(continueText), SLOW_STEP_TIMEOUT_MILLIS)

    waitUntilExactlyOneExists(hasContentDescription(portraitText), SLOW_STEP_TIMEOUT_MILLIS)
    onNodeWithContentDescription(portraitText).assertHeightIsAtLeast(1.dp)
    onNodeWithText("XXXÉliás XXXTörőcsik").assertExists()
    onNodeWithText("11.10.1965").assertExists()

    val localPresentationRequest = runBlocking { createLocalPresentationRequest() }
    runOnIdle {
        intentState.appLink.value = localPresentationRequest.url
    }

    waitUntilExactlyOneExists(hasText(continueText), SLOW_STEP_TIMEOUT_MILLIS)
    onNodeWithText(continueText).performClick()

    waitUntilExactlyOneExists(hasText("XXXÉliás XXXTörőcsik"), 5000)
    onNodeWithText("XXXÉliás XXXTörőcsik").performClick()

    waitUntilExactlyOneExists(hasText(continueText), 5000)
    onNodeWithText(continueText).performClick()

    waitUntilExactlyOneExists(hasText(sendDataPromptText), 5000)
    waitUntilExactlyOneExists(hasText(submitText) and isEnabled(), SLOW_STEP_TIMEOUT_MILLIS)
    onNodeWithText(submitText).performClick()

    waitUntilExactlyOneExists(hasText(authenticationSuccessText), SLOW_STEP_TIMEOUT_MILLIS)
    onNodeWithText(openUrlText).performClick()

    val validationResult = runBlocking {
        localPresentationRequest.verifier.validateAuthnResponse(
            withTimeout(SLOW_STEP_TIMEOUT_MILLIS.milliseconds) { redirectUrl.await() }
        ).getOrThrow()
    }
    val presentationValidations = assertIs<AuthnResponseResult.Success>(validationResult)
        .presentationValidations.values.flatten()
    assertTrue(presentationValidations.isNotEmpty(), "response should contain a presentation")
    presentationValidations.forEach { it.presentation ?: throw it.rejection() ?: IllegalStateException("Presentation rejected") }
}

@Composable
expect fun getPlatformAdapter(): PlatformAdapter

private data class LocalPresentationRequest(
    val url: String,
    val verifier: OpenId4VpVerifier,
)

private suspend fun createLocalPresentationRequest(): LocalPresentationRequest {
    val verifier = OpenId4VpVerifier(
        keyMaterial = EphemeralKeyWithoutCert(),
        clientIdScheme = ClientIdScheme.RedirectUri("https://wallet.example.org/return"),
        // The test credentials are issued by ephemeral keys, which no trust anchor authorizes.
        presentationPolicy = ValidationPolicies.lenient,
    )
    val requestOptions = OpenId4VpRequestOptions(
        presentationRequest = CredentialPresentationRequestBuilder(
            RequestOptionsCredential(
                credentialScheme = pidSdJwtScheme(),
                representation = SD_JWT,
                attributePaths = setOf(
                    DCQLClaimsPathPointer(EuPidSdJwtDataElements.GIVEN_NAME),
                    DCQLClaimsPathPointer(EuPidSdJwtDataElements.FAMILY_NAME),
                    DCQLClaimsPathPointer(EuPidSdJwtDataElements.BIRTH_DATE),
                    DCQLClaimsPathPointer(EuPidSdJwtDataElements.PORTRAIT),
                ),
            ).toRequestedCredential()
        ).toDCQLRequest()
    )

    return LocalPresentationRequest(
        url = verifier.createAuthnRequest(
            requestOptions = requestOptions,
            creationOptions = CreationOptions.Query("https://wallet.example.org/authorize"),
        ).getOrThrow().url,
        verifier = verifier,
    )
}

private class RecordingPlatformAdapter(
    private val delegate: PlatformAdapter,
    private val onOpenUrl: (String) -> Unit,
) : PlatformAdapter by delegate {
    override fun openUrl(url: String) {
        onOpenUrl(url)
    }
}

private fun getAttributes(): List<ClaimToBeIssued> = listOf(
    ClaimToBeIssued(EuPidSdJwtDataElements.GIVEN_NAME, "XXXÉliás"),
    ClaimToBeIssued(EuPidSdJwtDataElements.FAMILY_NAME, "XXXTörőcsik"),
    ClaimToBeIssued(EuPidSdJwtDataElements.BIRTH_DATE, "1965-10-11"),
    ClaimToBeIssued(
        EuPidSdJwtDataElements.PORTRAIT,
        TEST_PORTRAIT_PNG.decodeToByteArray(Base64Strict)
    ),
)

/**
 * A valid 16x16 RGB PNG: the chunk CRCs must be correct, since skia on Android verifies them when
 * decoding, and the image must be large enough to render at a height of at least 1.dp on the device
 */
private const val TEST_PORTRAIT_PNG =
    "iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAIAAACQkWg2AAAAF0lEQVR4nGM4w8BAEiJN9aiGUQ1DSgMAQWfMAdovJBMAAAAASUVORK5CYII="

private fun createWalletDependencyProvider(platformAdapter: PlatformAdapter): WalletDependencyProvider {
    val dummyDataStoreService = DummyDataStoreService()
    val keystoreDispatcher = Dispatchers.IO.limitedParallelism(1)
    val holderKeyFactory = InMemoryHolderKeyFactory()
    return WalletDependencyProvider(
        keystoreDispatcher = keystoreDispatcher,
        holderKeyFactory = holderKeyFactory,
        keystoreCapabilitiesChecker = KeystoreCapabilitiesChecker(keystoreDispatcher, holderKeyFactory),
        dataStoreService = dummyDataStoreService,
        platformAdapter = platformAdapter,
        buildContext = BuildContext(
            buildType = BuildType.DEBUG,
            packageName = "test",
            versionCode = 0,
            versionName = "0.0.0",
            osVersion = "Unit Test",
        ),
        promptModel = TestPromptModel(),
        antilog = AntilogAdapter(platformAdapter, "", BuildType.DEBUG),
    )
}
private fun pidSdJwtScheme(): SdJwtCredentialScheme = SdJwtFallbackCredentialScheme(EU_PID_SD_JWT_VCT)

class TestLifecycleOwner : LifecycleOwner {
    private val _lifecycle = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = _lifecycle
}

// Based on the identity-credential sample code
// https://github.com/openwallet-foundation-labs/identity-credential/tree/main/samples/testapp
class TestPromptModel private constructor(
    builder: Builder,
) : PromptModel(builder) {
    constructor() : this(Builder())

    override val promptModelScope = CoroutineScope(Dispatchers.Default + SupervisorJob() + this)

    private class Builder : PromptModel.Builder(
        toHumanReadable = { _, _ ->
            Reason.HumanReadable(
                title = "",
                subtitle = "",
                requireConfirmation = false
            )
        }
    ) {
        init {
            addCommonDialogs()
        }

        override fun build(): PromptModel = TestPromptModel(this)
    }
}

class DummyCapabilitiesService : CapabilitiesService {
    override val dcApiPermission: Flow<DigitalCredentialsPermission> =
        flow { emit(DigitalCredentialsPermission.GRANTED) }

    override fun getDeviceStatus(): Flow<CapabilitiesData?> =
        flow { emit(CapabilitiesData(true, true, true, true, true, true)) }

    override suspend fun refreshStatus() {
    }

    override suspend fun reset() {
    }

    override fun evaluatePrerequisites(list: Set<RoutePrerequisites>): Flow<Boolean> = flow { emit(true) }
}
