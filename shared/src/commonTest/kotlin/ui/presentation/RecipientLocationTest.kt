package ui.presentation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RecipientLocationTest {

    @Test
    fun takesTheHostOfARedirectUri() {
        val location = RecipientLocation.parse("redirect_uri:https://verifier.example:8443/openid4vp/response?x=1")
        assertEquals("redirect_uri", location.prefix)
        assertEquals("https://verifier.example:8443/openid4vp/response?x=1", location.identifier)
        assertEquals("verifier.example", location.host)
        assertEquals("redirect_uri · https://verifier.example:8443/openid4vp/response?x=1", location.technicalDetails)
    }

    @Test
    fun takesTheDnsNameOfAnX509SanDnsClient() {
        val location = RecipientLocation.parse("x509_san_dns:verifier.example")
        assertEquals("x509_san_dns", location.prefix)
        assertEquals("verifier.example", location.host)
    }

    @Test
    fun findsNoHostInAnX509Hash() {
        val location = RecipientLocation.parse("x509_hash:Uvo3HtuIxuhC92rShpgqcT3YXwrqRxWEviRiA0OZszk")
        assertEquals("x509_hash", location.prefix)
        assertNull(location.host)
    }

    @Test
    fun takesTheHostOfAnOriginWithoutPrefix() {
        val location = RecipientLocation.parse("https://verifier.example")
        assertNull(location.prefix)
        assertEquals("verifier.example", location.host)
        assertEquals("https://verifier.example", location.technicalDetails)
    }

    @Test
    fun keepsALocationWithoutHost() {
        val location = RecipientLocation.parse("Local Presentation")
        assertNull(location.prefix)
        assertNull(location.host)
        assertEquals("Local Presentation", location.identifier)
    }

    @Test
    fun keepsAPreRegisteredClientIdentifier() {
        val location = RecipientLocation.parse("verifier-client-1")
        assertNull(location.prefix)
        assertNull(location.host)
    }
}
