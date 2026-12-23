package ui.presentation

import androidx.compose.runtime.Composable
import at.asitplus.iso.UseCase
import at.asitplus.valera.resources.Res
import at.asitplus.valera.resources.text_label_use_case_position
import at.asitplus.valera.resources.text_label_use_case_purpose_age_verification
import at.asitplus.valera.resources.text_label_use_case_purpose_driving_privilege_verification
import at.asitplus.valera.resources.text_label_use_case_purpose_identity_verification
import org.jetbrains.compose.resources.stringResource

/**
 * The subtitle of the page of this set, the [index]-th of [count]: for an ISO use case its purpose hints, which "help
 * the user to distinguish the different UseCase in the request" (ISO/IEC DIS 18013-5:2026, 10.2.5), or its position
 * if it has none; `null` for a DCQL credential set, which has no purpose.
 */
@Composable
fun PresentationBuilderCredentialSet.subtitle(index: Int, count: Int): String? {
    val hints = purposeHints ?: return null
    if (hints.isEmpty()) return stringResource(Res.string.text_label_use_case_position, index + 1, count)
    return hints.entries.map { (controller, code) -> purposeLabel(controller, code) }.joinToString(", ")
}

@Composable
private fun purposeLabel(controller: String, code: Int): String = when {
    controller != UseCase.PURPOSE_CONTROLLER_ISO -> null
    code == UseCase.PURPOSE_IDENTITY_VERIFICATION ->
        stringResource(Res.string.text_label_use_case_purpose_identity_verification)

    code == UseCase.PURPOSE_DRIVING_PRIVILEGE_VERIFICATION ->
        stringResource(Res.string.text_label_use_case_purpose_driving_privilege_verification)

    code == UseCase.PURPOSE_AGE_VERIFICATION ->
        stringResource(Res.string.text_label_use_case_purpose_age_verification)

    else -> null
} ?: "$controller: $code"
