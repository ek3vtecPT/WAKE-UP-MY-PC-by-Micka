package pt.micka.wakemypc.wol

/**
 * Validação e normalização de endereços MAC (e da password SecureOn, que tem o mesmo formato: 6 bytes).
 *
 * Aceita `AA:BB:CC:DD:EE:FF`, `AA-BB-CC-DD-EE-FF`, `AABBCCDDEEFF`, `aabb.ccdd.eeff`
 * (maiúsculas ou minúsculas, com espaços à volta).
 */
object MacAddress {

    private val SEPARADORES = Regex("[:\\-.\\s]")

    /** Devolve o MAC no formato `AA:BB:CC:DD:EE:FF`, ou `null` se for inválido. */
    fun normalize(input: String): String? {
        val hex = input.trim().replace(SEPARADORES, "").uppercase()
        if (hex.length != 12) return null
        if (!hex.all { it in '0'..'9' || it in 'A'..'F' }) return null
        return hex.chunked(2).joinToString(":")
    }

    fun isValid(input: String): Boolean = normalize(input) != null

    /** Converte para 6 bytes. Lança [IllegalArgumentException] se o MAC for inválido. */
    fun toBytes(input: String): ByteArray {
        val normalizado = normalize(input) ?: throw IllegalArgumentException("MAC inválido: $input")
        return normalizado.split(":").map { it.toInt(16).toByte() }.toByteArray()
    }
}
