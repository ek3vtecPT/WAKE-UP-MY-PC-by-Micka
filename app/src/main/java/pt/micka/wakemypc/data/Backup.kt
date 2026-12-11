package pt.micka.wakemypc.data

import kotlinx.serialization.Serializable

/** Formato do ficheiro de exportação/importação. */
@Serializable
data class Backup(
    val app: String = "wakemypc",
    val version: Int = 1,
    val pcs: List<Pc> = emptyList(),
    /** id do PC → URL do webhook. Só vai no ficheiro se o utilizador escolher. */
    val webhooks: Map<String, String> = emptyMap(),
)
