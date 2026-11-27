package ui.presentation

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The pages address the relying party by how the wallet received the request, see [PresentationType]. */
class PresentationTypeTest {

    @Test
    fun showsDataToAReaderNearby() {
        val type = PresentationType.Proximity(readerCertificateChain = null)

        assertFalse(type.authenticatesAtRelyingParty)
        assertTrue(type.showsZkMode)
        assertFalse(type.isRelyingPartyTrustPreliminary)
    }

    /** Apple's parsed request tells neither the full trust nor how the relying party asks for each credential. */
    @Test
    fun authenticatesAtTheCallingOriginBeforeTheIosRequestIsAvailable() {
        val type = PresentationType.IosDcApiPreRequest(
            origin = "https://verifier.example.com",
            readerCertificateChain = null,
        )

        assertTrue(type.authenticatesAtRelyingParty)
        assertFalse(type.showsZkMode)
        assertTrue(type.isRelyingPartyTrustPreliminary)
    }

    @Test
    fun showsDataWithoutCallingOriginBeforeTheIosRequestIsAvailable() {
        for (origin in listOf(null, " ")) {
            val type = PresentationType.IosDcApiPreRequest(origin, readerCertificateChain = null)
            assertFalse(type.authenticatesAtRelyingParty, "origin `$origin`")
        }
    }
}
