package pt.micka.wakemypc.data

import kotlinx.serialization.Serializable

/** Formato do ficheiro de exportação/importação. */
@Serializable
data class Backup(
    val app: String = "wakemypc",
    val version: Int = 1,
    val pcs: List<Pc> = emptyList(),
    /** Formato da v1.02 (só o webhook de acordar). Lido na importação, já não é escrito. */
    val webhooks: Map<String, String> = emptyMap(),
    /** id do PC → segredos. Só vai no ficheiro se o utilizador escolher. */
    val secrets: Map<String, PcSecrets> = emptyMap(),
)
