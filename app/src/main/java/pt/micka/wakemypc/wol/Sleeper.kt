package pt.micka.wakemypc.wol

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import pt.micka.wakemypc.data.ForceMode
import pt.micka.wakemypc.data.Pc
import pt.micka.wakemypc.data.SecretStore
import pt.micka.wakemypc.data.SettingsRepository
import pt.micka.wakemypc.data.SleepMode
import pt.micka.wakemypc.data.displayName
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException

/** Envia o pedido de suspensão: ao agente no PC (rede local) ou ao Home Assistant. */
object Sleeper {

    suspend fun send(context: Context, pc: Pc): WakeResult {
        val nome = pc.displayName
        val segredos = SecretStore(context).load(pc.id)
        return when (pc.sleepMode) {
            SleepMode.NONE -> WakeResult.Error("«$nome» não tem a suspensão configurada. Edita o PC.")
            SleepMode.HOME_ASSISTANT -> {
                if (segredos.sleepWebhook.isBlank()) {
                    WakeResult.Error("Falta o URL do webhook de suspensão de «$nome».")
                } else {
                    Webhook.post(segredos.sleepWebhook)?.let { WakeResult.Error(it) }
                        ?: WakeResult.Sent("💤 Pedido de suspensão enviado ao Home Assistant para «$nome»", remote = true)
                }
            }
            SleepMode.AGENT -> agente(context, pc, nome, segredos.agentKey)
        }
    }

    private suspend fun agente(context: Context, pc: Pc, nome: String, chave: String): WakeResult {
        if (pc.host.isBlank()) return WakeResult.Error("Para suspender «$nome» pelo agente, indica o IP do PC.")
        if (!SleepProtocol.isValidKey(chave)) return WakeResult.Error("Falta a chave do agente de «$nome». Edita o PC.")
        val emCasa = pc.forceMode == ForceMode.LOCAL ||
            Home.isHome(context, pc, SettingsRepository(context).settings.first().homeSsid)
        if (!emCasa) return WakeResult.Error("Para suspender «$nome» pelo agente tens de estar no Wi-Fi de casa.")

        val alvo = "${pc.host.trim()}:${pc.agentPort}"
        return withContext(Dispatchers.IO) {
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(pc.host.trim(), pc.agentPort), 4000)
                    socket.soTimeout = 5000
                    val pedido = SleepProtocol.request(
                        key = chave,
                        epochSeconds = System.currentTimeMillis() / 1000,
                        nonce = SleepProtocol.newNonce(),
                    )
                    socket.getOutputStream().apply {
                        write("$pedido\n".toByteArray(Charsets.UTF_8))
                        flush()
                    }
                    val resposta = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8)).readLine()?.trim()
                    when {
                        resposta == "OK" -> WakeResult.Sent("💤 «$nome» vai suspender", remote = false)
                        resposta == "ERR auth" -> WakeResult.Error("O agente recusou o pedido: a chave de «$nome» está errada.")
                        resposta == "ERR time" -> WakeResult.Error("O relógio do telemóvel e o do PC não coincidem (diferença de mais de 5 min).")
                        resposta == null -> WakeResult.Error("O agente fechou a ligação sem responder.")
                        else -> WakeResult.Error("O agente respondeu: $resposta")
                    }
                }
            } catch (_: ConnectException) {
                WakeResult.Error("O agente não respondeu em $alvo. Está instalado e a correr? O PC está ligado?")
            } catch (_: SocketTimeoutException) {
                WakeResult.Error("Sem resposta do agente em $alvo (PC desligado ou firewall a bloquear).")
            } catch (e: Exception) {
                WakeResult.Error("Não foi possível falar com o agente: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }
}
