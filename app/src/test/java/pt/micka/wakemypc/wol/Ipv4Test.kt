package pt.micka.wakemypc.wol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Ipv4Test {

    @Test
    fun `broadcast a partir do prefixo`() {
        assertEquals("192.168.1.255", Ipv4.broadcast("192.168.1.37", 24))
        assertEquals("10.0.255.255", Ipv4.broadcast("10.0.3.4", 16))
        assertEquals("192.168.1.127", Ipv4.broadcast("192.168.1.10", 25))
        assertEquals("172.16.7.255", Ipv4.broadcast("172.16.4.1", 22))
        assertEquals("255.255.255.255", Ipv4.broadcast("8.8.8.8", 0))
        assertEquals("192.168.1.37", Ipv4.broadcast("192.168.1.37", 32))
    }

    @Test
    fun `broadcast a partir da mascara`() {
        assertEquals("192.168.1.255", Ipv4.broadcast("192.168.1.37", "255.255.255.0"))
        assertEquals("192.168.1.255", Ipv4.broadcast("192.168.0.20", "255.255.254.0"))
        assertNull(Ipv4.broadcast("192.168.1.37", "255.0.255.0"))
    }

    @Test
    fun `valida e converte IPs`() {
        assertTrue(Ipv4.isValid("192.168.1.255"))
        assertFalse(Ipv4.isValid("192.168.1.256"))
        assertFalse(Ipv4.isValid("192.168.1"))
        assertFalse(Ipv4.isValid("a.b.c.d"))
        assertEquals("255.255.255.0", Ipv4.format(Ipv4.prefixToMask(24)))
        assertEquals(24, Ipv4.maskToPrefix("255.255.255.0"))
    }

    @Test
    fun `mesma sub-rede`() {
        assertTrue(Ipv4.sameSubnet("192.168.1.10", "192.168.1.200", 24))
        assertFalse(Ipv4.sameSubnet("192.168.1.10", "192.168.2.10", 24))
    }
}
