package at.asitplus.wallet.app.common

import at.asitplus.iso.AlternativeDataElementsSet
import at.asitplus.iso.DeviceRequest
import at.asitplus.iso.DocRequest
import at.asitplus.iso.DocRequestInfo
import at.asitplus.iso.ElementReference
import at.asitplus.iso.ItemsRequest
import at.asitplus.iso.ItemsRequestList
import at.asitplus.iso.SingleItemsRequest
import at.asitplus.openid.dcql.DCQLClaimsPathPointer
import at.asitplus.openid.dcql.DCQLClaimsPathPointerSegment.NameSegment
import at.asitplus.openid.dcql.DCQLClaimsQueryList
import at.asitplus.openid.dcql.DCQLCredentialQueryIdentifier
import at.asitplus.openid.dcql.DCQLJsonClaimsQuery
import at.asitplus.openid.dcql.DCQLSdJwtCredentialMetadataAndValidityConstraints
import at.asitplus.openid.dcql.DCQLSdJwtCredentialQuery
import at.asitplus.signum.indispensable.josef.io.joseCompliantSerializer
import at.asitplus.signum.indispensable.cosef.io.ByteStringWrapper
import at.asitplus.wallet.app.common.thirdParty.at.asitplus.wallet.lib.data.getLocalization
import at.asitplus.wallet.lib.LibraryInitializer
import at.asitplus.wallet.lib.data.ConstantIndex
import at.asitplus.wallet.lib.data.ConstantIndex.CredentialRepresentation
import at.asitplus.wallet.lib.data.ConstantIndex.CredentialRepresentation.ISO_MDOC
import at.asitplus.wallet.lib.data.ConstantIndex.CredentialRepresentation.SD_JWT
import at.asitplus.wallet.lib.data.CredentialMetadataRegistry
import at.asitplus.wallet.lib.data.MdocClaimReference
import at.asitplus.wallet.lib.data.ResolvedCredentialMetadata
import at.asitplus.wallet.sdjwt.SdJwtTypeMetadataDefinition
import at.asitplus.wallet.sdjwt.SdJwtTypeMetadataDocument
import at.asitplus.wallet.sdjwt.SdJwtTypeMetadataVckExtensions
import io.github.z4kn4fein.semver.Version
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import at.asitplus.openid.CredentialFormatEnum as OpenIdCredentialFormatEnum
import at.asitplus.wallet.sdjwt.CredentialFormatEnum as SdJwtCredentialFormatEnum

/**
 * The consent screen must resolve claim labels from type metadata even in a freshly started
 * process whose in-memory scheme index is still cold, e.g. the iOS identity provider extension
 * answering a DC API request: scheme resolution has to go through the (suspending) credential
 * metadata registry instead of only looking at already-registered schemes.
 */
class ConsentDataResolutionTest {

    /** Device requests resolve known document metadata and preserve namespace/data-element paths. */
    @Test
    fun resolvesMdocClaimLabelsThroughMetadataRegistry() = runTest {
        registerTestMetadata()
        val request = deviceRequest(
            TEST_DOCTYPE,
            TEST_NAMESPACE,
            "family_name" to false,
        )

        val consentData = request.extractConsentData().single()

        assertEquals(TEST_LABEL, consentData.scheme.getLocalization(consentData.attributes.single()))
        assertEquals(
            DCQLClaimsPathPointer(TEST_NAMESPACE, "family_name"),
            consentData.attributes.single(),
        )
    }

    @Test
    fun resolvesUnknownMdocWithFallbackScheme() = runTest {
        val consentData = deviceRequest(
            "org.example.unknown",
            "org.example.unknown.namespace",
            "unknown_element" to false,
        ).extractConsentData().single()

        assertEquals("org.example.unknown", consentData.scheme.isoDocType)
        assertEquals(1, consentData.attributes.size)
    }

    /** A DCQL query like an Android DC API / OpenID4VP request for an SD-JWT credential. */
    @Test
    fun resolvesSdJwtClaimLabelsThroughMetadataRegistry() = runTest {
        registerTestMetadata()
        val query = DCQLSdJwtCredentialQuery(
            id = DCQLCredentialQueryIdentifier("query"),
            format = OpenIdCredentialFormatEnum.DC_SD_JWT,
            meta = DCQLSdJwtCredentialMetadataAndValidityConstraints(vctValues = listOf(TEST_VCT)),
            claims = DCQLClaimsQueryList(DCQLJsonClaimsQuery(path = DCQLClaimsPathPointer("family_name"))),
        )

        val (representation, scheme, claimReferences) = query.extractConsentData()

        assertEquals(SD_JWT, representation)
        val reference = assertNotNull(assertNotNull(claimReferences).filterNotNull().single())
        assertEquals(TEST_LABEL, scheme.getLocalization(reference))
    }

    companion object {
        private const val TEST_VCT = "urn:example:valera:consent-test"
        private const val TEST_DOCTYPE = "org.example.valera.consent-test"
        private const val TEST_NAMESPACE = "org.example.valera.consent-test.ns"
        private const val TEST_LABEL = "Family name test"

        private var registered = false

        private fun registerTestMetadata() {
            if (registered) return
            registered = true
            LibraryInitializer.registerCredentialMetadataRegistry(
                TestMetadataRegistry(
                    mapOf(
                        (TEST_DOCTYPE to ISO_MDOC) to resolvedMetadata(
                            vct = TEST_DOCTYPE,
                            claimPath = listOf(TEST_NAMESPACE, "family_name"),
                            vckExtensions = SdJwtTypeMetadataVckExtensions(
                                format = SdJwtCredentialFormatEnum.MSO_MDOC,
                                isoDocType = TEST_DOCTYPE,
                                isoNamespace = TEST_NAMESPACE,
                            ),
                        ),
                        (TEST_VCT to SD_JWT) to resolvedMetadata(
                            vct = TEST_VCT,
                            claimPath = listOf("family_name"),
                        ),
                    )
                )
            )
        }

        private fun resolvedMetadata(
            vct: String,
            claimPath: List<String>,
            vckExtensions: SdJwtTypeMetadataVckExtensions? = null,
        ): ResolvedCredentialMetadata {
            val decoded = joseCompliantSerializer.decodeFromString(
                SdJwtTypeMetadataDocument.serializer(),
                """
                {
                  "vct": "$vct",
                  "name": "Consent test credential",
                  "claims": [
                    {
                      "path": [${claimPath.joinToString(",") { "\"$it\"" }}],
                      "display": [{ "locale": "en", "label": "$TEST_LABEL" }]
                    }
                  ]
                }
                """.trimIndent()
            ).definition
            return ResolvedCredentialMetadata(
                metadata = SdJwtTypeMetadataDefinition(
                    vct = decoded.vct,
                    claims = decoded.claims,
                    vckExtensions = vckExtensions,
                ).toSdJwtTypeMetadata(),
                loadedFrom = "https://metadata.example.test/consent-test.json",
            )
        }
    }

    /** Resolves on demand only, like a remote registry: nothing is pre-seeded into the synchronous scheme index. */
    private class TestMetadataRegistry(
        private val entries: Map<Pair<String, CredentialRepresentation>, ResolvedCredentialMetadata>,
    ) : CredentialMetadataRegistry {
        override suspend fun findEntry(identifier: String, representation: CredentialRepresentation) =
            entries[identifier to representation]
    }

    /**
     * ISO/IEC 18013-5 `IntentToRetain` states that the verifier will keep an element beyond the transaction, which
     * consent has to be able to show; it is per data element, so it must not leak to the other requested elements.
     */
    @Test
    fun reportsIntentToRetainPerDataElement() = runTest {
        registerTestMetadata()

        val consentData = deviceRequest(
            TEST_DOCTYPE,
            TEST_NAMESPACE,
            "family_name" to true,
            "given_name" to false,
        ).extractConsentData().single()

        val (familyName, givenName) = consentData.attributes
        assertEquals(
            listOf("family_name", "given_name"),
            consentData.attributes.map { (it.last() as NameSegment).name },
        )
        assertTrue(consentData.intendsToRetain(familyName))
        assertFalse(consentData.intendsToRetain(givenName))
        // the request is resolved into fresh path instances, which are compared by value
        assertTrue(consentData.intendsToRetain(DCQLClaimsPathPointer(TEST_NAMESPACE, "family_name")))
    }

    /** A data element may be disclosed as one of its alternative element sets (ISO/IEC DIS 18013-5:2026, 10.2.4). */
    @Test
    fun reportsAlternativeElementSetsPerDataElement() = runTest {
        registerTestMetadata()
        val ageOver18 = ElementReference(TEST_NAMESPACE, "age_over_18")
        val docRequest = DocRequest(
            itemsRequest = ByteStringWrapper(
                ItemsRequest(
                    docType = TEST_DOCTYPE,
                    namespaces = mapOf(
                        TEST_NAMESPACE to ItemsRequestList(listOf(SingleItemsRequest("age_over_18", false)))
                    ),
                    requestInfo = DocRequestInfo(
                        alternativeDataElements = listOf(
                            AlternativeDataElementsSet(
                                requestedElement = ageOver18,
                                alternativeElementSets = listOf(
                                    listOf(ElementReference(TEST_NAMESPACE, "birth_date")),
                                    listOf(
                                        ElementReference(TEST_NAMESPACE, "birth_year"),
                                        ElementReference(TEST_NAMESPACE, "birth_month"),
                                    ),
                                ),
                            )
                        ),
                    ),
                )
            )
        )

        val consentData = docRequest.extractConsentData()

        assertEquals(
            mapOf(
                DCQLClaimsPathPointer(TEST_NAMESPACE, "age_over_18") to listOf(
                    listOf(DCQLClaimsPathPointer(TEST_NAMESPACE, "birth_date")),
                    listOf(
                        DCQLClaimsPathPointer(TEST_NAMESPACE, "birth_year"),
                        DCQLClaimsPathPointer(TEST_NAMESPACE, "birth_month"),
                    ),
                ),
            ),
            consentData.alternatives,
        )
    }

    /**
     * A request may name a data element in several entries of alternative element sets, all of which VC-K matches, so
     * consent must not leave out the element sets of any of them.
     */
    @Test
    fun reportsAlternativeElementSetsOfAllEntriesForOneDataElement() = runTest {
        registerTestMetadata()
        val ageOver18 = ElementReference(TEST_NAMESPACE, "age_over_18")
        val docRequest = DocRequest(
            itemsRequest = ByteStringWrapper(
                ItemsRequest(
                    docType = TEST_DOCTYPE,
                    namespaces = mapOf(
                        TEST_NAMESPACE to ItemsRequestList(listOf(SingleItemsRequest("age_over_18", false)))
                    ),
                    requestInfo = DocRequestInfo(
                        alternativeDataElements = listOf(
                            AlternativeDataElementsSet(
                                requestedElement = ageOver18,
                                alternativeElementSets = listOf(listOf(ElementReference(TEST_NAMESPACE, "birth_date"))),
                            ),
                            AlternativeDataElementsSet(
                                requestedElement = ageOver18,
                                alternativeElementSets = listOf(listOf(ElementReference(TEST_NAMESPACE, "birth_year"))),
                            ),
                        ),
                    ),
                )
            )
        )

        val consentData = docRequest.extractConsentData()

        assertEquals(
            mapOf(
                DCQLClaimsPathPointer(TEST_NAMESPACE, "age_over_18") to listOf(
                    listOf(DCQLClaimsPathPointer(TEST_NAMESPACE, "birth_date")),
                    listOf(DCQLClaimsPathPointer(TEST_NAMESPACE, "birth_year")),
                ),
            ),
            consentData.alternatives,
            "Consent leaves out alternative element sets the mdoc may disclose",
        )
    }

    /**
     * The selection pages mark a data element by whether the relying party is registered to request it, also when
     * it is labelled with its alternatives, which the request offers rather than requests by name.
     */
    @Test
    fun reportsRegistrationOfEachRequestedDataElement() {
        val consentData = IsoDeviceRequestConsentData(
            scheme = ConstantIndex.AtomicAttribute2023,
            attributes = listOf(
                DCQLClaimsPathPointer(TEST_NAMESPACE, "age_over_18"),
                DCQLClaimsPathPointer(TEST_NAMESPACE, "portrait"),
                DCQLClaimsPathPointer(TEST_NAMESPACE, "given_name"),
            ),
            retainedAttributes = emptySet(),
            alternatives = mapOf(
                DCQLClaimsPathPointer(TEST_NAMESPACE, "age_over_18") to
                    listOf(listOf(DCQLClaimsPathPointer(TEST_NAMESPACE, "birth_date"))),
            ),
        )

        val registered = consentData.registeredAttributes(
            listOf(
                MdocClaimReference(TEST_NAMESPACE, "age_over_18") to true,
                MdocClaimReference(TEST_NAMESPACE, "portrait") to false,
                MdocClaimReference("other.namespace", "given_name") to false,
            )
        )

        assertEquals(
            mapOf(
                DCQLClaimsPathPointer(TEST_NAMESPACE, "age_over_18") to true,
                DCQLClaimsPathPointer(TEST_NAMESPACE, "portrait") to false,
            ),
            registered,
        )
    }

    private fun deviceRequest(
        docType: String,
        namespace: String,
        vararg elements: Pair<String, Boolean>,
    ) = DeviceRequest(
        parsedVersion = Version(1, 0),
        docRequests = arrayOf(
            DocRequest(
                itemsRequest = ByteStringWrapper(
                    ItemsRequest(
                        docType = docType,
                        namespaces = mapOf(
                            namespace to ItemsRequestList(
                                elements.map { (element, intentToRetain) ->
                                    SingleItemsRequest(element, intentToRetain)
                                }
                            )
                        ),
                    )
                )
            )
        )
    )
}
