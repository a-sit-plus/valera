package data.credentials

import at.asitplus.openid.dcql.DCQLClaimsPathPointer
import at.asitplus.wallet.app.common.thirdParty.at.asitplus.wallet.lib.data.isEuPidIso
import at.asitplus.wallet.app.common.thirdParty.at.asitplus.wallet.lib.data.isEuPidSdJwt
import at.asitplus.wallet.app.common.thirdParty.at.asitplus.wallet.lib.data.isMdl
import at.asitplus.wallet.lib.data.ConstantIndex
import at.asitplus.wallet.lib.data.CredentialScheme
import data.PersonalDataCategory

/**
 * The type, `List<AttributeUnpackingInformation>`, is there to
 *  separate between the attribute to be requested (which is the first entry in the pair)
 *  and the subfields (e.g. if the field itself is an encoded json object) to be displayed in the generic data view (if any, otherwise null)
 */
typealias AttributeUnpackingInformation = Pair<DCQLClaimsPathPointer, List<DCQLClaimsPathPointer>?>

@Suppress("DEPRECATION")
interface CredentialAttributeCategorization {
    companion object {
        fun load(
            scheme: CredentialScheme?,
            representation: ConstantIndex.CredentialRepresentation
        ): Template = when {
            scheme.isEuPidSdJwt -> EuPidSdJwtCredentialAttributeCategorization
            scheme.isEuPidIso -> EuPidCredentialAttributeCategorization
            scheme.isMdl -> MobileDrivingLicenceCredentialAttributeCategorization
            else -> EmptyCredentialAttributeCategorization
        }
    }

    operator fun get(personalDataCategory: PersonalDataCategory): List<AttributeUnpackingInformation>?

    abstract class Template(
        categorization: Map<PersonalDataCategory, List<AttributeUnpackingInformation>>,
        allAttributes: Collection<DCQLClaimsPathPointer>,
    ) : CredentialAttributeCategorization {
        private val categorization by lazy {
            categorization.withOthersFrom(allAttributes)
        }

        override operator fun get(personalDataCategory: PersonalDataCategory): List<AttributeUnpackingInformation>? {
            return categorization[personalDataCategory]
        }

        private fun Map<PersonalDataCategory, List<Pair<DCQLClaimsPathPointer, List<DCQLClaimsPathPointer>?>>>.withOthersFrom(
            allAttributes: Collection<DCQLClaimsPathPointer>
        ): Map<PersonalDataCategory, List<Pair<DCQLClaimsPathPointer, List<DCQLClaimsPathPointer>?>>> {
            val categorization = this
            val categorizedAttributes =
                categorization.map { it.value.map { it.first } }.flatten()
            val otherAttributes = allAttributes.filterNot { it in categorizedAttributes }.map {
                it to (null as List<DCQLClaimsPathPointer>?)
            }
            return categorization + (if (otherAttributes.isEmpty()) listOf() else listOf(
                PersonalDataCategory.OtherData to otherAttributes,
            ))
        }
    }
}
