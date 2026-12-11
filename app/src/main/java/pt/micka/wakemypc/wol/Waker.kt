package pt.micka.wakemypc.wol

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import pt.micka.wakemypc.data.ForceMode
import pt.micka.wakemypc.data.Pc
import pt.micka.wakemypc.data.RemoteMode
import pt.micka.wakemypc.data.SecretStore
import pt.micka.wakemypc.data.SettingsRepository
import pt.micka.wakemypc.data.displayName
import java.net.HttpURLConnection
import java.net.URL

/** Resultado de um envio. [remote] = foi pelo router ou pelo Home Assistant. */
sealed interface WakeResult {
    data class Sent(val message: String, val remote: Boolean) : WakeResult
    data class Error(val message: String) : WakeResult
}

/**
 * Valida o PC, escolhe o modo (casa / router / Home Assistant) e envia.
 * Partilhado pela app, pelo widget, pelo tile e pelos atalhos.
 * Não verifica se o PC ligou: isso é feito pela app (ver MainViewModel).
 */
object Waker {

    /** `true` se este PC vai ser acordado pelo modo remoto (router/HA). */
    suspend fun usesRemote(context: Context, pc: Pc): Boolean = when (pc.forceMode) {
        ForceMode.LOCAL -> false
        ForceMode.REMOTE -> true
        ForceMode.AUTO -> pc.remoteMode != RemoteMode.NONE &&
            !Home.isHome(context, pc, SettingsRepository(context).settings.first().homeSsid)
    }

    suspend fun send(context: Context, pc: Pc): WakeResult {
        val nome = pc.displayName
        val mac = MacAddress.normalize(pc.mac)
            ?: return WakeResult.Error("O MAC de «$nome» é inválido. Edita o PC e corrige-o.")
        val secureOn = pc.secureOn.takeIf { it.isNotBlank() }
        if (secureOn != null && !MacAddress.isValid(secureOn)) {
            return WakeResult.Error("A password SecureOn de «$nome» é inválida (são 6 bytes, ex.: 01:02:03:04:05:06).")
        }
        val packet = MagicPacket.build(mac, secureOn)

        if (!usesRemote(context, pc)) return local(context, pc, nome, packet)

        return when (pc.remoteMode) {
            RemoteMode.ROUTER -> router(pc, nome, packet)
            RemoteMode.HOME_ASSISTANT -> homeAssistant(context, pc, nome)
            RemoteMode.NONE -> WakeResult.Error("«$nome» não tem o modo «fora de casa» configurado. Edita o PC.")
        }
    }

    /** Em casa: broadcast da sub-rede + 255.255.255.255. */
    private suspend fun local(context: Context, pc: Pc, nome: String, packet: ByteArray): WakeResult {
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
            WolSender.send(destinos, portas, packet)
            WakeResult.Sent("📨 Pacote enviado para «$nome»", remote = false)
        } catch (e: Exception) {
            WakeResult.Error("Não foi possível enviar o pacote: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    /** Fora de casa, modo router: pacote para o IP público/DDNS, na porta reencaminhada. */
    private suspend fun router(pc: Pc, nome: String, packet: ByteArray): WakeResult {
        if (pc.remoteHost.isBlank()) return WakeResult.Error("Falta o IP público/DDNS de «$nome».")
        if (pc.remotePort !in 1..65535) return WakeResult.Error("A porta do router de «$nome» é inválida.")
        return try {
            WolSender.send(listOf(pc.remoteHost.trim()), listOf(pc.remotePort), packet)
            WakeResult.Sent("🌍 Pacote enviado para «$nome» pelo router (${pc.remoteHost.trim()})", remote = true)
        } catch (_: java.net.UnknownHostException) {
            WakeResult.Error("Não encontrei «${pc.remoteHost.trim()}». Verifica o DDNS e a ligação à Internet.")
        } catch (e: Exception) {
            WakeResult.Error("Não foi possível enviar pelo router: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    /** Fora de casa, modo Home Assistant: chama o webhook; o HA envia o WoL dentro de casa. */
    private suspend fun homeAssistant(context: Context, pc: Pc, nome: String): WakeResult {
        val url = SecretStore(context).webhook(pc.id)
        if (url.isBlank()) return WakeResult.Error("Falta o URL do webhook do Home Assistant de «$nome».")
        return withContext(Dispatchers.IO) {
            var ligacao: HttpURLConnection? = null
            try {
                ligacao = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                ligacao.outputStream.use { it.write("""{"source":"wakemypc"}""".toByteArray()) }
                val codigo = ligacao.responseCode
                if (codigo in 200..299) {
                    WakeResult.Sent("🏠 Pedido enviado ao Home Assistant para acordar «$nome»", remote = true)
                } else {
                    WakeResult.Error("O Home Assistant respondeu com o código $codigo. Verifica o webhook.")
                }
            } catch (_: java.net.UnknownHostException) {
                WakeResult.Error("Sem ligação ao Home Assistant (endereço não encontrado ou sem Internet).")
            } catch (_: java.net.SocketTimeoutException) {
                WakeResult.Error("O Home Assistant não respondeu a tempo.")
            } catch (e: Exception) {
                // Nunca mostrar a mensagem original: pode conter o URL do webhook.
                WakeResult.Error("Erro ao contactar o Home Assistant (${e.javaClass.simpleName}).")
            } finally {
                ligacao?.disconnect()
            }
        }
    }
}
