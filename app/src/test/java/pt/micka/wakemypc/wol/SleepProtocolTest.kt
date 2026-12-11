package pt.micka.wakemypc.wol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepProtocolTest {

    @Test
    fun `pedido igual ao que o agente PowerShell espera`() {
        // Vetor verificado contra o WakeMyPC-Agent.ps1 a correr (respondeu OK).
        val esperado = "WAKEMYPC1 SLEEP 1700000000 0123456789abcdef " +
            "937cd4cb5d760c6f5dbcfce1851a83a0bd17d33a1bf6a6e49c176084e4dabe9e"
        assertEquals(esperado, SleepProtocol.request("ABCD-EFGH-JKLM-NPQR-STUV", 1700000000, "0123456789abcdef"))
        assertEquals(esperado, SleepProtocol.request("abcd efgh jklm npqr stuv", 1700000000, "0123456789abcdef"))
    }

    @Test
    fun `normaliza e valida a chave`() {
        assertEquals("ABCDEFGHJKLMNPQRSTUV", SleepProtocol.normalizeKey(" abcd-efgh-JKLM-npqr-stuv "))
        assertTrue(SleepProtocol.isValidKey("ABCD-EFGH-JKLM-NPQR-STUV"))
        assertFalse(SleepProtocol.isValidKey("ABCD-EFGH"))
    }

    @Test
    fun `nonce tem 16 caracteres hex e muda`() {
        val a = SleepProtocol.newNonce()
        assertEquals(16, a.length)
        assertTrue(a.all { it in '0'..'9' || it in 'a'..'f' })
        assertTrue(a != SleepProtocol.newNonce())
    }
}
