package at.asitplus.wallet.app.common

import androidx.compose.runtime.Composable
import at.asitplus.catchingUnwrapped
import at.asitplus.iso.DeviceRequest
import at.asitplus.iso.DocRequest
import at.asitplus.iso.ElementReference
import at.asitplus.openid.CredentialFormatEnum
import at.asitplus.openid.OpenId4VciClaimsPathPointer
import at.asitplus.openid.OpenId4VciClaimsPathPointerSegmentIndex
import at.asitplus.openid.OpenId4VciClaimsPathPointerSegmentString
import at.asitplus.openid.dcql.DCQLAmbiguousClaimsQuery
import at.asitplus.openid.dcql.DCQLClaimsPathPointer
import at.asitplus.openid.dcql.DCQLClaimsPathPointerSegment
import at.asitplus.openid.dcql.DCQLCredentialQuery
import at.asitplus.openid.dcql.DCQLIsoMdocClaimsQuery
import at.asitplus.openid.dcql.DCQLIsoMdocCredentialQuery
import at.asitplus.openid.dcql.DCQLIsoMdocZkCredentialQuery
import at.asitplus.openid.dcql.DCQLJsonClaimsQuery
import at.asitplus.openid.dcql.DCQLJwtVcCredentialQuery
import at.asitplus.openid.dcql.DCQLSdJwtCredentialQuery
import at.asitplus.openid.dcql.DCQLX509CredentialQuery
import at.asitplus.wallet.app.common.thirdParty.at.asitplus.wallet.lib.data.getLocalization
import at.asitplus.wallet.app.common.thirdParty.at.asitplus.wallet.lib.data.uiLabel
import at.asitplus.wallet.lib.agent.validation.relyingParty.registrationCertificate.RequestCredentialAttributesValidity
import at.asitplus.wallet.lib.data.AttributeIndex
import at.asitplus.wallet.lib.data.ConstantIndex
import at.asitplus.wallet.lib.data.ConstantIndex.CredentialRepresentation
import at.asitplus.wallet.lib.data.ConstantIndex.CredentialRepresentation.*
import at.asitplus.wallet.lib.data.CredentialScheme
import at.asitplus.wallet.lib.data.IsoMdocFallbackCredentialScheme
import at.asitplus.wallet.lib.data.JsonClaimReference
import at.asitplus.wallet.lib.data.MdocClaimReference
import at.asitplus.wallet.lib.data.SdJwtFallbackCredentialScheme
import at.asitplus.wallet.lib.data.SingleClaimReference
import at.asitplus.wallet.lib.data.VcDataModelConstants.VERIFIABLE_CREDENTIAL
import at.asitplus.wallet.lib.data.VcFallbackCredentialScheme
import data.credentials.jwtClaimLabel
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.jetbrains.compose.resources.stringResource
import ui.presentation.CredentialQueryUiModel
import ui.presentation.CredentialQueryUiModelAttributeLabels

/** How a verifier asks for an ISO mdoc: as a plain mdoc, or as a zero-knowledge proof with or without plain fallback. */
enum class ZkMode {
    /** Not shown: the format has no zero-knowledge variant, or the request does not say how it is asked for. */
    UNKNOWN,

    PLAIN,

    /** A zero-knowledge proof is requested, but the wallet may answer with a plain mdoc if it cannot create one. */
    ZK_WITH_PLAIN_FALLBACK,

    /** A zero-knowledge proof is mandatory; the presentation fails if it cannot be created. */
    ZK_REQUIRED,
}

/**
 * Maps the zero-knowledge request of a verifier to a [ZkMode]. It is given as plain values, as the request comes in
 * different representations, e.g. a [DocRequest] of a [DeviceRequest] or a [DCQLIsoMdocZkCredentialQuery].
 */
private fun zkModeOf(hasZkSystems: Boolean, zkRequired: Boolean): ZkMode = when {
    zkRequired -> ZkMode.ZK_REQUIRED
    !hasZkSystems -> ZkMode.PLAIN
    else -> ZkMode.ZK_WITH_PLAIN_FALLBACK
}

/** What a query of a presentation request asks for, as the presentation pages show it. */
sealed interface QueryConsentData

data class DcqlConsentData(
    val representation: CredentialRepresentation,
    val scheme: CredentialScheme,
    val claimReferences: Collection<SingleClaimReference?>?,
    val zkMode: ZkMode = ZkMode.UNKNOWN,
) : QueryConsentData

data class IsoDeviceRequestConsentData(
    val scheme: CredentialScheme,
    val attributes: List<DCQLClaimsPathPointer>,
    /**
     * The elements the verifier declared it intends to keep beyond the transaction (ISO/IEC 18013-5
     * `IntentToRetain`), so consent can say so rather than implying a one-off read.
     */
    val retainedAttributes: Set<DCQLClaimsPathPointer>,
    val zkMode: ZkMode = ZkMode.UNKNOWN,
    /**
     * The alternative element sets of requested elements (ISO/IEC DIS 18013-5:2026, 10.2.4): the mdoc may disclose
     * all elements of one of them instead of the requested element, e.g. `birth_date` instead of `age_over_18`.
     */
    val alternatives: Map<DCQLClaimsPathPointer, List<List<DCQLClaimsPathPointer>>> = emptyMap(),
) : QueryConsentData {
    fun intendsToRetain(path: DCQLClaimsPathPointer) = path in retainedAttributes

    /**
     * Whether the relying party is registered to request each of [attributes], by [validity], i.e. the validity of
     * the requested element; its alternative element sets are offered by the request, not requested by name. An
     * element [validity] does not name is not in the result.
     */
    fun registeredAttributes(validity: RequestCredentialAttributesValidity): Map<DCQLClaimsPathPointer, Boolean> =
        attributes.mapNotNull { path ->
            validity.firstOrNull { (reference, _) ->
                reference is MdocClaimReference && DCQLClaimsPathPointer(reference.namespace, reference.claimName) == path
            }?.let { (_, allowed) -> path to allowed }
        }.toMap()
}

/** How the verifier asks for this document: as a plain mdoc, or as a zero-knowledge proof. */
internal fun DocRequest.zkMode(): ZkMode = itemsRequest.value.requestInfo?.zkRequest
    ?.let { zkModeOf(it.systemSpecs.isNotEmpty(), it.zkRequired) } ?: ZkMode.PLAIN

/** Resolves one ISO document request and preserves namespace and element order. */
suspend fun DocRequest.extractConsentData(): IsoDeviceRequestConsentData {
    val request = itemsRequest.value
    val elements = request.namespaces.flatMap { (namespace, elements) ->
        elements.entries.map { element ->
            DCQLClaimsPathPointer(namespace, element.dataElementIdentifier) to element.intentToRetain
        }
    }
    return IsoDeviceRequestConsentData(
        scheme = resolveConsentScheme(ISO_MDOC, listOf(request.docType)),
        attributes = elements.map { it.first },
        retainedAttributes = elements.filter { it.second }.mapTo(mutableSetOf()) { it.first },
        zkMode = zkMode(),
        // the alternative element sets of all entries of a requested element, in their order, as VC-K matches them
        alternatives = request.requestInfo?.alternativeDataElements.orEmpty().groupBy(
            keySelector = { it.requestedElement.toClaimsPath() },
            valueTransform = { alternative ->
                alternative.alternativeElementSets.map { set -> set.map { it.toClaimsPath() } }
            },
        ).mapValues { (_, sets) -> sets.flatten() },
    )
}

private fun ElementReference.toClaimsPath() = DCQLClaimsPathPointer(namespace, dataElementIdentifier)

/** Resolves every ISO document request independently and preserves request, namespace, and element order. */
suspend fun DeviceRequest.extractConsentData(): List<IsoDeviceRequestConsentData> =
    docRequests.map { it.extractConsentData() }

/**
 * Resolves the first identifier yielding a scheme with known type metadata, triggering (cached)
 * remote type-metadata retrieval where needed. Unlike a lookup in [AttributeIndex.schemeSet],
 * this also works in a freshly started process whose in-memory scheme index is still cold
 * (e.g. the iOS identity provider extension answering a DC API request).
 */
private suspend fun resolveConsentScheme(
    representation: CredentialRepresentation,
    identifiers: Collection<String>,
): CredentialScheme {
    require(identifiers.isNotEmpty()) { "No credential identifier to resolve a scheme from" }
    val schemes = identifiers.map { AttributeIndex.resolveIdentifier(it, representation) }
    return schemes.firstOrNull { !it.isFallback() } ?: schemes.first()
}

private fun CredentialScheme.isFallback() = this is VcFallbackCredentialScheme
        || this is SdJwtFallbackCredentialScheme
        || this is IsoMdocFallbackCredentialScheme

/**
 * assumes json claim path pointers don't contain `null`, otherwise only the prefix is shown
 */
@Throws(Throwable::class)
suspend fun DCQLCredentialQuery.extractConsentData(): DcqlConsentData {
    val representation = when (format) {
        CredentialFormatEnum.DC_SD_JWT -> SD_JWT
        CredentialFormatEnum.MSO_MDOC, CredentialFormatEnum.MSO_MDOC_ZK -> ISO_MDOC
        else -> PLAIN_JWT
    }

    val scheme = when (this) {
        is DCQLIsoMdocCredentialQuery -> resolveConsentScheme(ISO_MDOC, listOf(meta.doctypeValue))
        is DCQLSdJwtCredentialQuery -> resolveConsentScheme(SD_JWT, meta.vctValues)
        is DCQLJwtVcCredentialQuery -> resolveConsentScheme(
            PLAIN_JWT,
            meta.typeValues.list.flatten().filterNot { it == VERIFIABLE_CREDENTIAL },
        )

        is DCQLIsoMdocZkCredentialQuery -> resolveConsentScheme(ISO_MDOC, listOf(meta.doctypeValue))
        is DCQLX509CredentialQuery -> TODO()
    }

    // assuming all claims path pointers are single claim references
    val singleReferenceClaimsQueries = this.claims?.associateWith {
        when (it) {
            is DCQLJsonClaimsQuery -> JsonClaimReference(it.path)

            is DCQLIsoMdocClaimsQuery -> MdocClaimReference(namespace = it.namespace, claimName = it.claimName)

            is DCQLAmbiguousClaimsQuery -> throw IllegalStateException("Unsupported claims query format: $it")
        }
    }
    return DcqlConsentData(representation, scheme, singleReferenceClaimsQueries?.values, zkMode())
}

/** How the verifier asks for this credential, [ZkMode.UNKNOWN] for formats without a zero-knowledge variant. */
internal fun DCQLCredentialQuery.zkMode(): ZkMode = when (this) {
    is DCQLIsoMdocZkCredentialQuery ->
        zkModeOf(meta.zkSystemType.systemSpecs.isNotEmpty(), meta.zkSystemType.zkRequired)

    is DCQLIsoMdocCredentialQuery -> ZkMode.PLAIN
    else -> ZkMode.UNKNOWN
}

private fun CredentialScheme.toCredentialClaimStructure(
    representation: CredentialRepresentation,
    requestedElements: Collection<String>? = null
): JsonElement {
    val claimPaths = claimPaths(requestedElements).let { paths ->
        when (representation) {
            PLAIN_JWT, SD_JWT -> paths
            ISO_MDOC -> paths.map { it.qualifiedWithIsoNamespace(isoNamespace) }
        }
    }

    return when (representation) {
        PLAIN_JWT -> buildJsonObject {
            putClaimPaths(claimPaths)
            put("type", vcType ?: "")
        }

        SD_JWT -> buildJsonObject {
            addSdJwtDummyMetadata()
            putClaimPaths(claimPaths)
            put("vct", sdJwtType ?: "")
        }

        ISO_MDOC -> JsonObject(emptyMap()).withClaimPaths(claimPaths)
    }
}

private sealed interface ClaimPathSegment {
    data class Name(val value: String) : ClaimPathSegment
    data class Index(val value: Int) : ClaimPathSegment
}

private fun CredentialScheme.claimPaths(requestedElements: Collection<String>?): List<List<ClaimPathSegment>> =
    claimDescriptions.map { it.path.toClaimPath() } +
            requestedElements.orEmpty().map { listOf(ClaimPathSegment.Name(it)) }

private fun OpenId4VciClaimsPathPointer.toClaimPath(): List<ClaimPathSegment> = mapNotNull {
    when (it) {
        is OpenId4VciClaimsPathPointerSegmentString -> ClaimPathSegment.Name(it.string)
        is OpenId4VciClaimsPathPointerSegmentIndex -> it.uint
            .takeIf { index -> index <= Int.MAX_VALUE.toUInt() }
            ?.let { index -> ClaimPathSegment.Index(index.toInt()) }

        null -> null
    }
}

private fun List<ClaimPathSegment>.qualifiedWithIsoNamespace(isoNamespace: String?): List<ClaimPathSegment> =
    if (isoNamespace == null || firstOrNull() == ClaimPathSegment.Name(isoNamespace)) this
    else listOf(ClaimPathSegment.Name(isoNamespace)) + this

private fun JsonObjectBuilder.putClaimPaths(paths: Collection<List<ClaimPathSegment>>) {
    withClaimPaths(paths).forEach { put(it.key, it.value) }
}

private fun JsonObjectBuilder.withClaimPaths(paths: Collection<List<ClaimPathSegment>>): JsonObject =
    JsonObject(emptyMap()).withClaimPaths(paths)

private fun JsonObject.withClaimPaths(paths: Collection<List<ClaimPathSegment>>): JsonObject =
    paths.fold(this as JsonElement) { current, path -> current.withClaimPath(path) } as JsonObject

private fun JsonElement.withClaimPath(path: List<ClaimPathSegment>): JsonElement {
    if (path.isEmpty()) return JsonPrimitive("")

    return when (val segment = path.first()) {
        is ClaimPathSegment.Name -> {
            val entries = (this as? JsonObject)?.toMutableMap() ?: mutableMapOf()
            entries[segment.value] = (entries[segment.value] ?: JsonObject(emptyMap())).withClaimPath(path.drop(1))
            JsonObject(entries)
        }

        is ClaimPathSegment.Index -> {
            val entries = (this as? JsonArray)?.toMutableList() ?: mutableListOf()
            while (entries.size <= segment.value) {
                entries.add(JsonNull)
            }
            entries[segment.value] = entries[segment.value].withClaimPath(path.drop(1))
            JsonArray(entries)
        }
    }
}

private fun JsonObjectBuilder.addSdJwtDummyMetadata() {
    put("iss", "")
    put("sub", "")
    put("nbf", 0)
    put("iat", 0)
    put("exp", 0)
    put("cnf", buildJsonObject { })
    put("status", buildJsonObject { })
}

@Composable
fun DcqlConsentData.toCredentialQueryUiModel(
    allowedAttributes: RequestCredentialAttributesValidity? = null
): CredentialQueryUiModel {
    val (representation, scheme, attributePaths) = this
    return CredentialQueryUiModel(
        zkMode = zkMode,
        credentialRepresentationLocalized = representation.uiLabel(),
        credentialSchemeLocalized = scheme.uiLabel(),
        requestedAttributesLocalized = attributePaths?.let { claimReferences ->
            CredentialQueryUiModelAttributeLabels(
                otherAttributes = claimReferences.count { it == null },
                attributesLocalized = claimReferences.filterNotNull().map { path ->
                    catchingUnwrapped {
                        scheme.getLocalization(path)
                            ?: representation.getMetadataLocalization(path)?.let { stringResource(it) }
                            ?: path.displayPath()
                    }.getOrElse { path.displayPath() }
                },
                allowedAttributes = allowedAttributes?.toMap()?.mapNotNull { (path, allowed) ->
                    catchingUnwrapped {
                        scheme.getLocalization(path)
                            ?: representation.getMetadataLocalization(path)?.let { stringResource(it) }
                            ?: path.displayPath()
                    }.getOrElse { path.displayPath() } to allowed
                }?.toMap()
            )
        },
    )
}

// Last-resort label when no metadata localization exists: render the claim path itself,
// not the value-class wrapper (toString() would print "JsonClaimReference(path=DCQLClaimsPathPointer([family_name]))").
fun SingleClaimReference.displayPath(): String = when (this) {
    is JsonClaimReference -> (path.untilWildcard() ?: path).toDisplayString()
    is MdocClaimReference -> DCQLClaimsPathPointer(namespace, claimName).toDisplayString()
}

fun ConstantIndex.CredentialRepresentation.getMetadataLocalization(
    claimReference: SingleClaimReference
) = when (claimReference) {
    is JsonClaimReference -> claimReference.path.filterIsInstance<DCQLClaimsPathPointerSegment.NameSegment>()
        .firstOrNull()
        ?.takeIf { this != ISO_MDOC }
        ?.let { jwtClaimLabel(it.name) }

    is MdocClaimReference -> null
}
