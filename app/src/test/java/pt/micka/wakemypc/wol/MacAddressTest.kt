package pt.micka.wakemypc.wol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MacAddressTest {

    @Test
    fun `normaliza formatos aceites`() {
        val esperado = "AA:BB:CC:DD:EE:FF"
        assertEquals(esperado, MacAddress.normalize("AA:BB:CC:DD:EE:FF"))
        assertEquals(esperado, MacAddress.normalize("aa:bb:cc:dd:ee:ff"))
        assertEquals(esperado, MacAddress.normalize("AA-BB-CC-DD-EE-FF"))
        assertEquals(esperado, MacAddress.normalize("AABBCCDDEEFF"))
        assertEquals(esperado, MacAddress.normalize("aabb.ccdd.eeff"))
        assertEquals(esperado, MacAddress.normalize("  AA BB CC DD EE FF  "))
    }

    @Test
    fun `rejeita MACs invalidos`() {
        assertNull(MacAddress.normalize(""))
        assertNull(MacAddress.normalize("AA:BB:CC:DD:EE"))
        assertNull(MacAddress.normalize("AA:BB:CC:DD:EE:FF:00"))
        assertNull(MacAddress.normalize("GG:BB:CC:DD:EE:FF"))
        assertFalse(MacAddress.isValid("olá"))
        assertTrue(MacAddress.isValid("00-11-22-33-44-55"))
    }

    @Test
    fun `converte para bytes`() {
        val b = MacAddress.toBytes("00:11:22:AA:BB:FF")
        assertEquals(6, b.size)
        assertEquals(0x00.toByte(), b[0])
        assertEquals(0xAA.toByte(), b[3])
        assertEquals(0xFF.toByte(), b[5])
    }
}
