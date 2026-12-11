package pt.micka.wakemypc.data

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {

    private val json = PcRepository.json

    @Test
    fun `exportacao e importacao devolvem os mesmos PCs`() {
        val pcs = listOf(
            Pc(name = "Escritório", mac = "AA:BB:CC:DD:EE:FF", remoteMode = RemoteMode.HOME_ASSISTANT),
            Pc(name = "Sala", mac = "11:22:33:44:55:66", remoteMode = RemoteMode.ROUTER, remoteHost = "micka.duckdns.org"),
        )
        val texto = json.encodeToString(Backup(pcs = pcs))
        val lido = json.decodeFromString<Backup>(texto)
        assertEquals(pcs, lido.pcs)
        assertTrue(lido.webhooks.isEmpty())
    }

    @Test
    fun `le PCs gravados pela v1_0 sem os campos novos`() {
        val antigo = """[{"id":"1","name":"PC","mac":"AA:BB:CC:DD:EE:FF","campoDesconhecido":true}]"""
        val pcs = PcRepository.decode(antigo)
        assertEquals(1, pcs.size)
        assertEquals(RemoteMode.NONE, pcs[0].remoteMode)
        assertEquals(ForceMode.AUTO, pcs[0].forceMode)
    }

    @Test
    fun `texto invalido da lista vazia`() {
        assertTrue(PcRepository.decode("isto não é json").isEmpty())
    }
}
