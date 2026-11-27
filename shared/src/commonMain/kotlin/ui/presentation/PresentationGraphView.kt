package ui.presentation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import at.asitplus.openid.TransactionDataBase64Url
import at.asitplus.openid.dcql.DCQLCredentialQueryIdentifier
import at.asitplus.valera.resources.Res
import at.asitplus.valera.resources.heading_label_authenticate_at_device_title
import at.asitplus.valera.resources.heading_label_select_data
import at.asitplus.valera.resources.heading_label_show_data
import at.asitplus.wallet.app.common.LoadingMessageKey
import at.asitplus.wallet.app.common.TrustListService
import at.asitplus.wallet.app.common.dcapi.DCAPICredentialQuerySelection
import at.asitplus.wallet.app.common.relyingParty.RelyingPartyValidationUi
import at.asitplus.wallet.lib.agent.SubjectCredentialStore
import at.asitplus.wallet.lib.data.CredentialPresentationRequest
import org.jetbrains.compose.resources.stringResource
import org.koin.core.scope.Scope
import ui.viewmodels.authentication.AuthenticationReceivedStartPageViewModel
import ui.views.LoadingView
import ui.views.authentication.AuthenticationSuccessView
import ui.views.loadingMessageString

@ExperimentalMaterial3Api
@Composable
fun PresentationGraphView(
    koinScope: Scope,
    serviceProviderLogo: ImageBitmap?,
    serviceProviderNameLocalized: String?,
    serviceProviderLocationLocalized: String,
    /** How the wallet received the request, e.g. from a relying party online. */
    type: PresentationType,
    onNavigateUp: () -> Unit,
    onError: (Throwable) -> Unit,
    onClickLogo: () -> Unit,
    selectionProvider: UiState<CredentialSelectionProvider<SubjectCredentialStore.StoreEntry>>,
    submitPresentation: SubmitPresentation,
    isSubmitting: Boolean = false,
    navController: NavHostController = rememberNavController(),
    transactionData: TransactionDataBase64Url?,
    presentationRequest: CredentialPresentationRequest?,
    credentialQueryIdsSelectedForPresentation: Set<DCQLCredentialQueryIdentifier> = emptySet(),
    navigateUpIsClose: Boolean = false,
    showStartRoute: Boolean = true,
    trustListService: TrustListService,
    fixedCredentialSelection: Boolean = false,
    fixedCredentialQuerySelections: List<DCAPICredentialQuerySelection> = emptyList(),
    relyingPartyValidation: RelyingPartyValidationUi? = null,
) {
    LaunchedEffect(selectionProvider) {
        selectionProvider.let {
            if (it is UiStateError) {
                onError(it.throwable)
            }
        }
    }
    val startPageTitle = if (type.authenticatesAtRelyingParty) {
        stringResource(Res.string.heading_label_authenticate_at_device_title)
    } else {
        stringResource(Res.string.heading_label_show_data)
    }
    val selectionPageTitle = stringResource(Res.string.heading_label_select_data)

    NavHost(
        navController = navController,
        startDestination = if (showStartRoute) PresentationStartRoute::class else PresentationBuilderGraphRoute::class,
        popEnterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
            )
        },
        popExitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
            )
        },
        enterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
            )
        },
        exitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
            )
        },
    ) {
        composable<PresentationStartRoute> {
            CommonPresentationPageScaffold(
                title = startPageTitle,
                onClickLogo = onClickLogo,
                onNavigateUp = onNavigateUp,
                navigateUpIsClose = navigateUpIsClose,
            ) {
                val startPageViewModel = remember(
                    type,
                    presentationRequest,
                    credentialQueryIdsSelectedForPresentation,
                    relyingPartyValidation,
                    transactionData,
                ) {
                    AuthenticationReceivedStartPageViewModel(
                        type = type,
                        serviceProviderLogo = serviceProviderLogo,
                        serviceProviderLocalizedName = serviceProviderNameLocalized,
                        serviceProviderLocalizedLocation = serviceProviderLocationLocalized,
                        presentationRequest = presentationRequest,
                        credentialQueryIdsSelectedForPresentation = credentialQueryIdsSelectedForPresentation,
                        relyingPartyValidation = relyingPartyValidation,
                        transactionData = transactionData,
                        onAbort = onNavigateUp,
                        onContinue = {
                            navController.navigate(PresentationBuilderGraphRoute) {
                                popUpTo(PresentationStartRoute) {
                                    inclusive = false
                                }
                                restoreState = true
                            }
                        },
                        trustListService = trustListService,
                    )
                }
                AuthenticationReceivedStartPageContent(vm = startPageViewModel, errorAction = onError)
            }
        }

        composable<PresentationBuilderGraphRoute> {
            // The selection stays composed below the loading view to keep its state if the submission fails
            Box {
                PresentationBuilderGraphView(
                    title = selectionPageTitle,
                    type = type,
                    serviceProviderLocalizedName = serviceProviderNameLocalized,
                    serviceProviderLocalizedLocation = serviceProviderLocationLocalized,
                    selectionProvider = selectionProvider,
                    onClickLogo = onClickLogo,
                    onError = onError,
                    onNavigateUp = onNavigateUp,
                    onNavigateToPresentationStart = {
                        navController.navigate(PresentationStartRoute) {
                            popUpTo(PresentationStartRoute) {
                                saveState = true
                                inclusive = false
                            }
                            // for some reason this is needed to make the popEnter animation for the start route
                            launchSingleTop = true
                        }
                    },
                    onSubmit = {
                        submitPresentation(it) {
                            navController.navigate(it) {
                                popUpTo(PresentationStartRoute::class) {
                                    inclusive = true
                                }
                            }
                        }
                    },
                    trustListService = trustListService,
                    fixedCredentialSelection = fixedCredentialSelection,
                    fixedCredentialQuerySelections = fixedCredentialQuerySelections,
                    relyingPartyValidation = relyingPartyValidation,
                    showRelyingPartyOnSelection = !showStartRoute,
                )
                if (isSubmitting) {
                    PresentationSubmittingView()
                }
            }
        }

        composable<PresentationSuccessRoute> {
            val backState = rememberNavigationEventState(NavigationEventInfo.None)
            NavigationBackHandler(state = backState) { onNavigateUp() }
            AuthenticationSuccessView(
                koinScope = koinScope,
                navigateUp = onNavigateUp,
                onClickLogo = onClickLogo,
                navigateUpIsClose = navigateUpIsClose,
            )
        }
    }
}

@Composable
private fun PresentationSubmittingView() {
    // Back would change the selection below while the presentation is being submitted
    val backState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(state = backState) { }
    LoadingView(loadingMessageString(LoadingMessageKey.SubmittingPresentation))
}
