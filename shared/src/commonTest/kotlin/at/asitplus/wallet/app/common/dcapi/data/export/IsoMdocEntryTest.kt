package at.asitplus.wallet.app.common.dcapi.data.export

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IsoMdocEntryTest {
    private fun export(value: Any): ExportedElements =
        IsoMdocEntry.isoNamespacesFromNamespaceAttributeMap(
            attributeMap = mapOf("org.example.synthetic" to mapOf("element" to value)),
            attributeLabel = { null },
        ).getValue("org.example.synthetic").getValue("element")

    @Test
    fun comparesTextValues() {
        val exported = export("Synthetic")

        assertEquals("Synthetic", exported.elementDisplayValue)
        assertEquals("Synthetic", exported.elementComparisonValue)
    }

    @Test
    fun doesNotCompareByteStrings() {
        val exported = export(ByteArray(4096) { it.toByte() })

        assertEquals("", exported.elementComparisonValue)
        assertTrue(exported.elementDisplayValue.startsWith("000102"))
        assertTrue(exported.elementDisplayValue.length <= 131)
    }
}
