package pt.micka.wakemypc.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Guarda segredos (URLs dos webhooks do Home Assistant) cifrados com AES-256-GCM,
 * com a chave no Android Keystore (nunca sai do hardware/sistema).
 * Os valores nunca são escritos em logs.
 */
class SecretStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("segredos", Context.MODE_PRIVATE)

    fun webhook(pcId: String): String = get("webhook_$pcId").orEmpty()

    fun setWebhook(pcId: String, url: String?) = put("webhook_$pcId", url)

    private fun get(chave: String): String? {
        val guardado = prefs.getString(chave, null) ?: return null
        return try {
            val dados = Base64.decode(guardado, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMACAO)
            cipher.init(Cipher.DECRYPT_MODE, chave(), GCMParameterSpec(128, dados, 0, IV_LEN))
            String(cipher.doFinal(dados, IV_LEN, dados.size - IV_LEN), Charsets.UTF_8)
        } catch (_: Exception) {
            null // chave perdida (ex.: restauro de backup noutro telemóvel): o utilizador volta a pôr o URL
        }
    }

    private fun put(chave: String, valor: String?) {
        if (valor.isNullOrBlank()) {
            prefs.edit().remove(chave).apply()
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMACAO)
        cipher.init(Cipher.ENCRYPT_MODE, chave())
        val cifrado = cipher.iv + cipher.doFinal(valor.trim().toByteArray(Charsets.UTF_8))
        prefs.edit().putString(chave, Base64.encodeToString(cifrado, Base64.NO_WRAP)).apply()
    }

    private fun chave(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
        }.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "wakemypc_segredos"
        const val TRANSFORMACAO = "AES/GCM/NoPadding"
        const val IV_LEN = 12
    }
}
