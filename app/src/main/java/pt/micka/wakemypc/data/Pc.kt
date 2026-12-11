package pt.micka.wakemypc.data

import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * Um PC a acordar. Todos os campos têm valor por defeito para que versões futuras
 * possam juntar campos novos sem estragar os dados já guardados.
 */
@Serializable
data class Pc(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    /** MAC normalizado, `AA:BB:CC:DD:EE:FF`. */
    val mac: String = "",
    val emoji: String = "🖥️",
    /** Cor ARGB do cartão. */
    val color: Long = 0xFF2563EB,
    /** `true`: broadcast calculado a partir da rede Wi-Fi atual. */
    val autoBroadcast: Boolean = true,
    /** Broadcast manual (ex.: 192.168.1.255), usado quando [autoBroadcast] é `false`. */
    val broadcast: String = "",
    /** Porta UDP: 9 (habitual) ou 7. */
    val port: Int = 9,
    /** Enviar nas portas 9 **e** 7. */
    val bothPorts: Boolean = false,
    /** IP ou nome do PC na rede local, para saber se está ligado. */
    val host: String = "",
    /** Password SecureOn opcional (6 bytes, mesmo formato de um MAC). */
    val secureOn: String = "",
    val favorite: Boolean = false,
    /** Como acordar fora de casa. O URL do webhook NÃO fica aqui: está cifrado no [SecretStore]. */
    val remoteMode: RemoteMode = RemoteMode.NONE,
    /** Modo router: IP público ou DDNS (ex.: micka.duckdns.org). */
    val remoteHost: String = "",
    /** Modo router: porta UDP reencaminhada no router. */
    val remotePort: Int = 9,
    /** Forçar o modo no cartão: automático, sempre em casa ou sempre fora. */
    val forceMode: ForceMode = ForceMode.AUTO,
    /** Como suspender o PC: agente no PC (rede local) ou webhook do Home Assistant. */
    val sleepMode: SleepMode = SleepMode.NONE,
    /** Porta TCP do agente no PC. */
    val agentPort: Int = 47999,
)

@Serializable
enum class SleepMode { NONE, AGENT, HOME_ASSISTANT }

@Serializable
enum class RemoteMode { NONE, ROUTER, HOME_ASSISTANT }

@Serializable
enum class ForceMode { AUTO, LOCAL, REMOTE }

/** Emojis e cores disponíveis para os cartões. */
object PcStyle {
    val EMOJIS = listOf("🖥️", "💻", "🎮", "🗄️", "📺", "🏠", "🏢", "🎬", "🎵", "🛠️")
    val COLORS = listOf(
        0xFF2563EB, // azul (destaque)
        0xFF7C3AED, // roxo
        0xFFDB2777, // rosa
        0xFFDC2626, // vermelho
        0xFFEA580C, // laranja
        0xFFCA8A04, // amarelo
        0xFF16A34A, // verde
        0xFF0D9488, // verde-azulado
        0xFF475569, // cinzento
    )
}

/** Favoritos, ou todos os PCs se não houver nenhum favorito. */
fun List<Pc>.favoritesOrAll(): List<Pc> = filter { it.favorite }.ifEmpty { this }

/** PC predefinido (tile): o primeiro favorito, ou o primeiro da lista. */
fun List<Pc>.defaultPc(): Pc? = firstOrNull { it.favorite } ?: firstOrNull()

val Pc.displayName: String get() = name.ifBlank { "PC" }

/** Portas extra para ver se o PC está ligado: a do agente responde mesmo com a firewall do Windows fechada. */
val Pc.statusPorts: List<Int> get() = if (sleepMode == SleepMode.AGENT) listOf(agentPort) else emptyList()
