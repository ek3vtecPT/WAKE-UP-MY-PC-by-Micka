package pt.micka.wakemypc.wol

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import java.net.Inet4Address

/** Rede local (Wi-Fi ou cabo) a que o telemóvel está ligado. */
data class LocalNetwork(
    val ip: String,
    val prefix: Int,
    val isWifi: Boolean,
) {
    val broadcast: String? get() = Ipv4.broadcast(ip, prefix)
}

object LocalNetworks {

    /**
     * Devolve a rede Wi-Fi/Ethernet atual com endereço IPv4, ou `null` se não houver
     * (ex.: só dados móveis). Procura também fora da rede "ativa", porque uma VPN
     * pode ser a rede ativa estando o Wi-Fi ligado por baixo.
     */
    fun current(context: Context): LocalNetwork? {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val candidatas = buildList {
            cm.activeNetwork?.let { add(it) }
            @Suppress("DEPRECATION")
            cm.allNetworks.forEach { if (it !in this) add(it) }
        }
        return candidatas.firstNotNullOfOrNull { info(cm, it) }
    }

    private fun info(cm: ConnectivityManager, network: Network): LocalNetwork? = try {
        val caps = cm.getNetworkCapabilities(network)
        val wifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val cabo = caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        if (!wifi && !cabo) {
            null
        } else {
            cm.getLinkProperties(network)?.linkAddresses
                ?.firstOrNull { it.address is Inet4Address }
                ?.let { LocalNetwork(it.address.hostAddress ?: return@let null, it.prefixLength, wifi) }
        }
    } catch (_: SecurityException) {
        null
    }
}
