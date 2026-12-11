package pt.micka.wakemypc.wol

/**
 * Montagem do "magic packet" do Wake-on-LAN:
 * 6 × 0xFF, seguidos de 16 repetições do MAC (6 bytes cada) = 102 bytes.
 * Se houver password SecureOn, juntam-se mais 6 bytes no fim = 108 bytes.
 */
object MagicPacket {

    const val SIZE = 102
    const val SIZE_WITH_SECUREON = 108

    fun build(mac: ByteArray, secureOn: ByteArray? = null): ByteArray {
        require(mac.size == 6) { "O MAC tem de ter 6 bytes" }
        require(secureOn == null || secureOn.size == 6) { "A password SecureOn tem de ter 6 bytes" }

        val packet = ByteArray(if (secureOn == null) SIZE else SIZE_WITH_SECUREON)
        for (i in 0 until 6) packet[i] = 0xFF.toByte()
        for (rep in 0 until 16) mac.copyInto(packet, destinationOffset = 6 + rep * 6)
        secureOn?.copyInto(packet, destinationOffset = SIZE)
        return packet
    }

    /** Atalho a partir de texto (MAC e SecureOn em qualquer formato aceite por [MacAddress]). */
    fun build(mac: String, secureOn: String? = null): ByteArray =
        build(
            MacAddress.toBytes(mac),
            secureOn?.takeIf { it.isNotBlank() }?.let { MacAddress.toBytes(it) }
        )
}
