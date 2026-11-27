package ui.viewmodels.authentication

import at.asitplus.iso.DocRequestId
import at.asitplus.iso.DocRequestSubmissionOption
import at.asitplus.openid.dcql.DCQLCredentialQueryIdentifier
import at.asitplus.openid.dcql.DCQLCredentialSubmissionOption

sealed interface CredentialPresentationSubmissions<Credential: Any>

data class DCQLCredentialSubmissions<Credential: Any>(
    val credentialQuerySubmissions: Map<DCQLCredentialQueryIdentifier, List<DCQLCredentialSubmissionOption<Credential>>>?,
) : CredentialPresentationSubmissions<Credential>

data class IsoDeviceRequestCredentialSubmissions<Credential: Any>(
    val docRequestSubmissions: Map<DocRequestId, List<DocRequestSubmissionOption<Credential>>>,
) : CredentialPresentationSubmissions<Credential>
