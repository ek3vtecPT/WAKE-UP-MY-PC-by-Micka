package pt.micka.wakemypc.wol

import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Protocolo do agente do PC (pasta `pc-agent` do projeto), numa linha de texto por TCP:
 *
 * `WAKEMYPC1 SLEEP <segundos-unix> <nonce> <hmac-sha256-hex>`
 *
 * O HMAC é calculado com a chave do agente sobre `WAKEMYPC1 SLEEP <segundos-unix> <nonce>`.
 * A chave nunca passa pela rede; o tempo e o nonce impedem que um pedido antigo seja repetido.
 * O agente responde `OK` ou `ERR <motivo>`.
 */
object SleepProtocol {

    const val VERSION = "WAKEMYPC1"
    const val DEFAULT_PORT = 47999

    /** Tira hífenes e espaços e passa a maiúsculas: "k7qm-xp3d" → "K7QMXP3D". */
    fun normalizeKey(key: String): String = key.replace(Regex("[-\\s]"), "").uppercase()

    /** Chave aceitável: pelo menos 16 caracteres depois de normalizada. */
    fun isValidKey(key: String): Boolean = normalizeKey(key).length >= 16

    fun request(key: String, epochSeconds: Long, nonce: String, command: String = "SLEEP"): String {
        val mensagem = "$VERSION $command $epochSeconds $nonce"
        return "$mensagem ${hmacHex(normalizeKey(key), mensagem)}"
    }

    fun hmacHex(key: String, message: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(message.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    fun newNonce(): String {
        val bytes = ByteArray(8).also { SecureRandom().nextBytes(it) }
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
