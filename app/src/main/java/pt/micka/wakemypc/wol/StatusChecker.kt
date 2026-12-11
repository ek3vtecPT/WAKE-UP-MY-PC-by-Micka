package pt.micka.wakemypc.wol

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.ConnectException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Verifica se um PC está ligado com ligações TCP rápidas a portas habituais do Windows.
 * O ping (ICMP) costuma estar bloqueado, por isso só é usado como alternativa.
 */
object StatusChecker {

    /** RDP, SMB e RPC: pelo menos uma costuma responder num Windows ligado. */
    val PORTAS = listOf(3389, 445, 135)

    /** [extraPorts]: portas a mais a testar (ex.: a do agente Wake My PC). */
    suspend fun isOnline(host: String, extraPorts: List<Int> = emptyList(), timeoutMs: Int = 800): Boolean = withContext(Dispatchers.IO) {
        if (host.isBlank()) return@withContext false
        val endereco = try {
            InetAddress.getByName(host.trim())
        } catch (_: Exception) {
            return@withContext false
        }

        val porTcp = coroutineScope {
            (PORTAS + extraPorts).distinct().map { porta -> async { tcp(endereco, porta, timeoutMs) } }.awaitAll().any { it }
        }
        porTcp || ping(endereco, timeoutMs)
    }

    private fun tcp(endereco: InetAddress, porta: Int, timeoutMs: Int): Boolean = try {
        Socket().use { it.connect(InetSocketAddress(endereco, porta), timeoutMs) }
        true
    } catch (e: ConnectException) {
        // "Connection refused" quer dizer que a máquina respondeu (com RST): está ligada.
        e.message?.contains("ECONNREFUSED", ignoreCase = true) == true ||
            e.message?.contains("refused", ignoreCase = true) == true
    } catch (_: Exception) {
        false
    }

    private fun ping(endereco: InetAddress, timeoutMs: Int): Boolean = try {
        endereco.isReachable(timeoutMs)
    } catch (_: Exception) {
        false
    }
}
