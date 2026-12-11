package pt.micka.wakemypc.wol

/**
 * Utilitários IPv4 puros (sem Android), fáceis de testar:
 * conversão texto ↔ inteiro, máscaras e cálculo do endereço de broadcast.
 */
object Ipv4 {

    /** Converte "192.168.1.10" em inteiro de 32 bits, ou `null` se não for IPv4 válido. */
    fun parse(ip: String): Int? {
        val partes = ip.trim().split(".")
        if (partes.size != 4) return null
        var valor = 0
        for (p in partes) {
            if (p.isEmpty() || p.length > 3 || !p.all(Char::isDigit)) return null
            val n = p.toInt()
            if (n > 255) return null
            valor = (valor shl 8) or n
        }
        return valor
    }

    fun isValid(ip: String): Boolean = parse(ip) != null

    fun format(valor: Int): String =
        listOf(24, 16, 8, 0).joinToString(".") { ((valor ushr it) and 0xFF).toString() }

    /** Máscara a partir do comprimento do prefixo (ex.: 24 → 255.255.255.0). */
    fun prefixToMask(prefix: Int): Int {
        require(prefix in 0..32) { "Prefixo inválido: $prefix" }
        return if (prefix == 0) 0 else (-1 shl (32 - prefix))
    }

    /** Comprimento do prefixo a partir da máscara, ou `null` se a máscara não for contígua. */
    fun maskToPrefix(mask: String): Int? {
        val m = parse(mask) ?: return null
        val prefix = Integer.bitCount(m)
        return if (prefixToMask(prefix) == m) prefix else null
    }

    /** Broadcast da sub-rede: IP com todos os bits de "host" a 1. */
    fun broadcast(ip: String, prefix: Int): String? {
        val endereco = parse(ip) ?: return null
        if (prefix !in 0..32) return null
        return format(endereco or prefixToMask(prefix).inv())
    }

    fun broadcast(ip: String, mask: String): String? {
        val prefix = maskToPrefix(mask) ?: return null
        return broadcast(ip, prefix)
    }

    /** `true` se os dois IPs estão na mesma sub-rede. */
    fun sameSubnet(a: String, b: String, prefix: Int): Boolean {
        val x = parse(a) ?: return false
        val y = parse(b) ?: return false
        val m = prefixToMask(prefix)
        return (x and m) == (y and m)
    }
}
