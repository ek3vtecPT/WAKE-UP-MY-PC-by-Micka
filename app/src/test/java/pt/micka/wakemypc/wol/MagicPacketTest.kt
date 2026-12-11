package pt.micka.wakemypc.wol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class MagicPacketTest {

    private val mac = byteArrayOf(0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(), 0x01, 0x02, 0x03)

    @Test
    fun `pacote sem SecureOn tem 102 bytes`() {
        val p = MagicPacket.build(mac)
        assertEquals(102, p.size)
    }

    @Test
    fun `comeca com seis 0xFF`() {
        val p = MagicPacket.build(mac)
        for (i in 0 until 6) assertEquals(0xFF.toByte(), p[i])
    }

    @Test
    fun `repete o MAC 16 vezes`() {
        val p = MagicPacket.build(mac)
        for (rep in 0 until 16) {
            assertArrayEquals(mac, p.copyOfRange(6 + rep * 6, 12 + rep * 6))
        }
    }

    @Test
    fun `pacote com SecureOn tem 108 bytes e termina com a password`() {
        val secure = byteArrayOf(1, 2, 3, 4, 5, 6)
        val p = MagicPacket.build(mac, secure)
        assertEquals(108, p.size)
        assertArrayEquals(secure, p.copyOfRange(102, 108))
        assertArrayEquals(mac, p.copyOfRange(96, 102))
    }

    @Test
    fun `aceita MAC em texto`() {
        assertArrayEquals(MagicPacket.build(mac), MagicPacket.build("aa-bb-cc-01-02-03"))
        assertEquals(102, MagicPacket.build("AABBCC010203", secureOn = "").size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejeita MAC com tamanho errado`() {
        MagicPacket.build(byteArrayOf(1, 2, 3))
    }
}
