package ui.presentation

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import at.asitplus.openid.RequestParametersFrom
import at.asitplus.wallet.lib.agent.DCQLMatchingResult
import at.asitplus.wallet.lib.agent.IsoDeviceRetrievalMatchingResult
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.scope.Scope

@OptIn(ExperimentalComposeUiApi::class)
@ExperimentalMaterial3Api
@Composable
fun DCAPIPresentationGraphView(
    onNavigateUp: () -> Unit,
    errorAction: (Throwable) -> Unit,
    onClickLogo: () -> Unit,
    koinScope: Scope,
    showStartRoute: Boolean = true,
    viewModel: DCAPIPresentationGraphViewModel = koinViewModel(scope = koinScope),
) {
    // The flow ends with any error, which is to be sent to the caller instead of a presentation
    val onError: (Throwable) -> Unit = { errorAction(viewModel.withErrorResponse(it)) }
    val dcApiRequest = try {
        viewModel.dcApiWalletRequest.getOrThrow()
    } catch (it: Throwable) {
        return onError(it)
    }
    val credentialQuerySelections = try {
        viewModel.credentialQuerySelections.getOrThrow()
    } catch (it: Throwable) {
        return onError(it)
    }

    val spLocation = dcApiRequest.callingOrigin

    val matchingResult by viewModel.selectionProvider.collectAsState()
    val isSubmitting by viewModel.isSubmitting.collectAsState()
    val queryMatchingResult = (matchingResult as? UiStateSuccess)?.value
        ?.selectionProvider?.queryMatchingResult
    // The queries of the selection flow, see PresentationBuilderRequest, the system selected credentials for
    val selectedQueryKeys = if (dcApiRequest.credentialIds?.isNotEmpty() == true) {
        when (queryMatchingResult) {
            is DCQLMatchingResult -> queryMatchingResult
                .toFixedDcApiSubmissions(credentialQuerySelections) { it.getDcApiId() }
                .getOrNull()?.keys?.map { it.string }

            is IsoDeviceRetrievalMatchingResult -> queryMatchingResult
                .toFixedDcApiSubmissions(
                    credentialQuerySelections = credentialQuerySelections,
                    dcApiId = { it.getDcApiId() },
                    issuerSignedElements = { it.issuerSignedElements() },
                )
                .getOrNull()?.keys?.map { it.toQueryKey() }

            null -> null
        }.orEmpty().toSet()
    } else {
        emptySet()
    }
    PresentationGraphView(
        koinScope = koinScope,
        serviceProviderLogo = null,
        // The calling app, e.g. a browser, is no name of the relying party, see PresentationType.callingApp
        serviceProviderNameLocalized = null,
        serviceProviderLocationLocalized = spLocation,
        onNavigateUp = onNavigateUp,
        onError = onError,
        onClickLogo = onClickLogo,
        navigateUpIsClose = true,
        selectionProvider = matchingResult.map {
            it.selectionProvider
        },
        isSubmitting = isSubmitting,
        submitPresentation = { it, navigate ->
            viewModel.confirmSelection(
                credentialPresentationSubmissions = it,
                onFailure = onError,
                onSuccess = {
                    navigate(
                        PresentationSuccessRoute(
                            redirectUrl = null,
                            isCrossDeviceFlow = false,
                        )
                    )
                }
            )
        },
        transactionData = when (dcApiRequest) {
            is RequestParametersFrom.OpenId4VpDcApiUnsigned,
            is RequestParametersFrom.OpenId4VpDcApiSigned,
            is RequestParametersFrom.OpenId4VpDcApiMultiSigned -> dcApiRequest.parameters.transactionData?.firstOrNull()

            is RequestParametersFrom.IsoMdocDcApi -> null
        },
        presentationRequest = queryMatchingResult?.presentationRequest,
        queryKeysSelectedForPresentation = selectedQueryKeys,
        showStartRoute = showStartRoute,
        // a request parameters object, as the exhaustive check of its variants above tells
        type = PresentationType.Remote(dcApiRequest),
        fixedCredentialSelection = dcApiRequest.credentialIds?.isNotEmpty() == true,
        fixedCredentialQuerySelections = credentialQuerySelections,
        trustListService = viewModel.trustListService,
        relyingPartyValidation = (matchingResult as? UiStateSuccess)?.value?.relyingPartyValidation,
    )
}
