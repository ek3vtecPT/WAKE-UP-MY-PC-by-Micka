package pt.micka.wakemypc.wol

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/** Envio do magic packet por UDP. Todo o I/O corre em [Dispatchers.IO]. */
object WolSender {

    /**
     * Envia [packet] para cada destino × porta, [repeticoes] vezes, com [intervaloMs] entre rondas.
     * Devolve quantos datagramas saíram. Só lança exceção se nenhum conseguir sair.
     */
    suspend fun send(
        destinos: Collection<String>,
        portas: Collection<Int>,
        packet: ByteArray,
        repeticoes: Int = 4,
        intervaloMs: Long = 150,
    ): Int = withContext(Dispatchers.IO) {
        var ultimoErro: Exception? = null

        val enderecos = destinos.distinct().mapNotNull { destino ->
            try {
                InetAddress.getByName(destino)
            } catch (e: Exception) {
                ultimoErro = e
                null
            }
        }

        var enviados = 0
        DatagramSocket().use { socket ->
            socket.broadcast = true
            repeat(repeticoes) { ronda ->
                for (endereco in enderecos) {
                    for (porta in portas.distinct()) {
                        try {
                            socket.send(DatagramPacket(packet, packet.size, endereco, porta))
                            enviados++
                        } catch (e: IOException) {
                            ultimoErro = e
                        }
                    }
                }
                if (ronda < repeticoes - 1) delay(intervaloMs)
            }
        }

        if (enviados == 0) throw ultimoErro ?: IOException("Nenhum destino válido")
        enviados
    }
}
