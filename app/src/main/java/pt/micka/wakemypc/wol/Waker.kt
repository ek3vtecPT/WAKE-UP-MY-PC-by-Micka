package pt.micka.wakemypc.wol

import android.content.Context
import pt.micka.wakemypc.data.Pc

/** Resultado de um envio de WoL. */
sealed interface WakeResult {
    data object Sent : WakeResult
    data class Error(val message: String) : WakeResult
}

/**
 * Valida o PC e envia o magic packet. Partilhado pela app, pelo widget, pelo tile e pelos atalhos.
 * Não verifica se o PC ligou: isso é feito pela app (ver MainViewModel).
 */
object Waker {

    suspend fun send(context: Context, pc: Pc): WakeResult {
        val nome = pc.name.ifBlank { "PC" }

        val mac = MacAddress.normalize(pc.mac)
            ?: return WakeResult.Error("O MAC de «$nome» é inválido. Edita o PC e corrige-o.")
        val secureOn = pc.secureOn.takeIf { it.isNotBlank() }
        if (secureOn != null && !MacAddress.isValid(secureOn)) {
            return WakeResult.Error("A password SecureOn de «$nome» é inválida (são 6 bytes, ex.: 01:02:03:04:05:06).")
        }

        // Destinos: broadcast da sub-rede + 255.255.255.255.
        val destinos = linkedSetOf<String>()
        if (pc.autoBroadcast) {
            val rede = LocalNetworks.current(context)
                ?: return WakeResult.Error("Sem Wi-Fi: liga-te à rede de casa para acordar «$nome».")
            rede.broadcast?.let { destinos += it }
        } else {
            if (!Ipv4.isValid(pc.broadcast)) {
                return WakeResult.Error("O broadcast de «$nome» é inválido (ex.: 192.168.1.255).")
            }
            destinos += pc.broadcast.trim()
        }
        destinos += "255.255.255.255"

        val portas = if (pc.bothPorts) listOf(9, 7) else listOf(pc.port)

        return try {
            WolSender.send(destinos, portas, MagicPacket.build(mac, secureOn))
            WakeResult.Sent
        } catch (e: Exception) {
            WakeResult.Error("Não foi possível enviar o pacote: ${e.message ?: e.javaClass.simpleName}")
        }
    }
}
