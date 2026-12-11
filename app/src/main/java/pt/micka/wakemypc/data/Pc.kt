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
)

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

/** Mensagem curta do resultado de um envio, para toasts. */
fun Pc.sentMessage(): String = "📨 Pacote enviado para «${name.ifBlank { "PC" }}»"
