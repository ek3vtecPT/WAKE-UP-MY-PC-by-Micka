package pt.micka.wakemypc.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Guarda a lista de PCs (em JSON) no DataStore. A ordem da lista é a ordem no ecrã. */
class PcRepository(context: Context) {

    private val store = context.applicationContext.dataStore
    private val chave = stringPreferencesKey("pcs")

    val pcs: Flow<List<Pc>> = store.safeData().map { decode(it[chave]) }

    /** Cria ou atualiza (pelo id). */
    suspend fun save(pc: Pc) = update { lista ->
        val i = lista.indexOfFirst { it.id == pc.id }
        if (i >= 0) lista.toMutableList().apply { set(i, pc) } else lista + pc
    }

    suspend fun delete(id: String) = update { lista -> lista.filterNot { it.id == id } }

    /** Insere [pc] logo a seguir ao PC [afterId] (usado para duplicar). */
    suspend fun insertAfter(afterId: String, pc: Pc) = update { lista ->
        val i = lista.indexOfFirst { it.id == afterId }
        lista.toMutableList().apply { add(if (i < 0) size else i + 1, pc) }
    }

    /** Importação: substitui os PCs com o mesmo id e junta os novos no fim. */
    suspend fun merge(novos: List<Pc>) = update { lista ->
        val porId = novos.associateBy { it.id }
        lista.map { porId[it.id] ?: it } + novos.filter { n -> lista.none { it.id == n.id } }
    }

    /** Aplica uma nova ordem (lista de ids). */
    suspend fun reorder(ids: List<String>) = update { lista ->
        val porId = lista.associateBy { it.id }
        val ordenados = ids.mapNotNull { porId[it] }
        ordenados + lista.filterNot { it.id in ids }
    }

    private suspend fun update(transform: (List<Pc>) -> List<Pc>) {
        store.edit { prefs -> prefs[chave] = json.encodeToString(transform(decode(prefs[chave]))) }
    }

    companion object {
        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun decode(texto: String?): List<Pc> =
            if (texto.isNullOrBlank()) emptyList()
            else try {
                json.decodeFromString<List<Pc>>(texto)
            } catch (_: Exception) {
                emptyList()
            }
    }
}
