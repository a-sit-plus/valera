package data.credentials

import at.asitplus.openid.dcql.DCQLClaimsPathPointer
import at.asitplus.wallet.mdl.MobileDrivingLicenceDataElements
import data.PersonalDataCategory

object MobileDrivingLicenceCredentialAttributeCategorization : CredentialAttributeCategorization.Template(
    mapOf(
        PersonalDataCategory.IdentityData to listOf(
            MobileDrivingLicenceDataElements.GIVEN_NAME,
            MobileDrivingLicenceDataElements.FAMILY_NAME,
            MobileDrivingLicenceDataElements.GIVEN_NAME_NATIONAL_CHARACTER,
            MobileDrivingLicenceDataElements.FAMILY_NAME_NATIONAL_CHARACTER,
            MobileDrivingLicenceDataElements.BIRTH_DATE,
            MobileDrivingLicenceDataElements.PORTRAIT,
            MobileDrivingLicenceDataElements.PORTRAIT_CAPTURE_DATE,
            MobileDrivingLicenceDataElements.NATIONALITY,
        ).map { DCQLClaimsPathPointer(it) to null },

        PersonalDataCategory.AgeData to listOf(
            MobileDrivingLicenceDataElements.AGE_OVER_12,
            MobileDrivingLicenceDataElements.AGE_OVER_13,
            MobileDrivingLicenceDataElements.AGE_OVER_14,
            MobileDrivingLicenceDataElements.AGE_OVER_16,
            MobileDrivingLicenceDataElements.AGE_OVER_18,
            MobileDrivingLicenceDataElements.AGE_OVER_21,
            MobileDrivingLicenceDataElements.AGE_OVER_25,
            MobileDrivingLicenceDataElements.AGE_OVER_60,
            MobileDrivingLicenceDataElements.AGE_OVER_62,
            MobileDrivingLicenceDataElements.AGE_OVER_65,
            MobileDrivingLicenceDataElements.AGE_OVER_68,
            MobileDrivingLicenceDataElements.AGE_BIRTH_YEAR,
            MobileDrivingLicenceDataElements.AGE_IN_YEARS,
        ).map { DCQLClaimsPathPointer(it) to null },

        PersonalDataCategory.BirthData to listOf(
            MobileDrivingLicenceDataElements.BIRTH_PLACE,
        ).map { DCQLClaimsPathPointer(it) to null },

        PersonalDataCategory.ResidenceData to listOf(
            MobileDrivingLicenceDataElements.RESIDENT_ADDRESS,
            MobileDrivingLicenceDataElements.RESIDENT_CITY,
            MobileDrivingLicenceDataElements.RESIDENT_POSTAL_CODE,
            MobileDrivingLicenceDataElements.RESIDENT_COUNTRY,
            MobileDrivingLicenceDataElements.RESIDENT_STATE,
        ).map { DCQLClaimsPathPointer(it) to null },

        PersonalDataCategory.AppearanceData to listOf(
            MobileDrivingLicenceDataElements.SEX,
            MobileDrivingLicenceDataElements.HEIGHT,
            MobileDrivingLicenceDataElements.WEIGHT,
            MobileDrivingLicenceDataElements.EYE_COLOUR,
            MobileDrivingLicenceDataElements.HAIR_COLOUR,
        ).map { DCQLClaimsPathPointer(it) to null },

        PersonalDataCategory.DrivingPermissions to listOf(
            MobileDrivingLicenceDataElements.DRIVING_PRIVILEGES, // TODO: extract data
        ).map { DCQLClaimsPathPointer(it) to null },

        PersonalDataCategory.BiometricData to listOf(
            MobileDrivingLicenceDataElements.SIGNATURE_USUAL_MARK,
            MobileDrivingLicenceDataElements.BIOMETRIC_TEMPLATE_FINGER,
            MobileDrivingLicenceDataElements.BIOMETRIC_TEMPLATE_FACE,
            MobileDrivingLicenceDataElements.BIOMETRIC_TEMPLATE_IRIS,
            MobileDrivingLicenceDataElements.BIOMETRIC_TEMPLATE_SIGNATURE_SIGN,
        ).map { DCQLClaimsPathPointer(it) to null },

        PersonalDataCategory.Metadata to listOf(
            MobileDrivingLicenceDataElements.DOCUMENT_NUMBER,
            MobileDrivingLicenceDataElements.ISSUE_DATE,
            MobileDrivingLicenceDataElements.EXPIRY_DATE,
            MobileDrivingLicenceDataElements.ISSUING_COUNTRY,
            MobileDrivingLicenceDataElements.ISSUING_AUTHORITY,
            MobileDrivingLicenceDataElements.ISSUING_JURISDICTION,
            MobileDrivingLicenceDataElements.ADMINISTRATIVE_NUMBER,
            MobileDrivingLicenceDataElements.UN_DISTINGUISHING_SIGN, // TODO: extract data
        ).map { DCQLClaimsPathPointer(it) to null },
    ),
    allAttributes = MobileDrivingLicenceDataElements.ALL_ELEMENTS.map {
        DCQLClaimsPathPointer(it)
    },
)
