package pt.micka.wakemypc.wol

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/** Chamada a um webhook do Home Assistant. Devolve `null` se correu bem, ou a mensagem de erro. */
object Webhook {

    suspend fun post(url: String): String? = withContext(Dispatchers.IO) {
        var ligacao: HttpURLConnection? = null
        try {
            ligacao = (URL(url.trim()).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            ligacao.outputStream.use { it.write("""{"source":"wakemypc"}""".toByteArray()) }
            val codigo = ligacao.responseCode
            if (codigo in 200..299) null else "O Home Assistant respondeu com o código $codigo. Verifica o webhook."
        } catch (_: UnknownHostException) {
            "Sem ligação ao Home Assistant (endereço não encontrado ou sem Internet)."
        } catch (_: SocketTimeoutException) {
            "O Home Assistant não respondeu a tempo."
        } catch (e: Exception) {
            // Nunca mostrar a mensagem original: pode conter o URL do webhook.
            "Erro ao contactar o Home Assistant (${e.javaClass.simpleName})."
        } finally {
            ligacao?.disconnect()
        }
    }
}
