package pt.micka.wakemypc.wol

import android.content.Context
import android.net.wifi.WifiManager
import pt.micka.wakemypc.data.Pc

/**
 * Decide se o telemóvel está na rede de casa de um PC.
 *
 * 1. Se houver SSID de casa configurado **e** o Android deixar ler o nome do Wi-Fi, compara-o.
 *    (Desde o Android 8.1 o nome do Wi-Fi só é visível com a permissão de localização, que esta app
 *    não pede; nesse caso o SSID aparece como "<unknown ssid>" e passa-se ao ponto 2.)
 * 2. Sub-rede: o IP do PC (ou o broadcast manual) tem de estar na mesma sub-rede do telemóvel.
 * 3. Sem nada para comparar, estar num Wi-Fi/cabo conta como "em casa".
 */
object Home {

    fun isHome(context: Context, pc: Pc, homeSsid: String): Boolean {
        val rede = LocalNetworks.current(context) ?: return false

        if (homeSsid.isNotBlank()) {
            currentSsid(context)?.let { return it.equals(homeSsid.trim(), ignoreCase = false) }
        }

        val referencia = when {
            Ipv4.isValid(pc.host) -> pc.host.trim()
            !pc.autoBroadcast && Ipv4.isValid(pc.broadcast) -> pc.broadcast.trim()
            else -> null
        }
        return referencia?.let { Ipv4.sameSubnet(it, rede.ip, rede.prefix) } ?: true
    }

    /** Nome do Wi-Fi atual, ou `null` se o Android não o revelar. */
    @Suppress("DEPRECATION")
    private fun currentSsid(context: Context): String? = try {
        val wm = context.applicationContext.getSystemService(WifiManager::class.java)
        wm?.connectionInfo?.ssid
            ?.removeSurrounding("\"")
            ?.takeIf { it.isNotBlank() && it != "<unknown ssid>" && it != "0x" }
    } catch (_: Exception) {
        null
    }
}
