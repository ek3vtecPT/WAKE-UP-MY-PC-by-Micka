package pt.micka.wakemypc.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "wakemypc")

/** Guarda a lista de PCs (em JSON) no DataStore. A ordem da lista é a ordem no ecrã. */
class PcRepository(context: Context) {

    private val store = context.applicationContext.dataStore
    private val chave = stringPreferencesKey("pcs")

    val pcs: Flow<List<Pc>> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { decode(it[chave]) }

    /** Cria ou atualiza (pelo id). */
    suspend fun save(pc: Pc) = update { lista ->
        val i = lista.indexOfFirst { it.id == pc.id }
        if (i >= 0) lista.toMutableList().apply { set(i, pc) } else lista + pc
    }

    suspend fun delete(id: String) = update { lista -> lista.filterNot { it.id == id } }

    /** Cria uma cópia logo a seguir ao original. */
    suspend fun duplicate(id: String) = update { lista ->
        val i = lista.indexOfFirst { it.id == id }
        if (i < 0) return@update lista
        val original = lista[i]
        val copia = original.copy(id = UUID.randomUUID().toString(), name = "${original.name} (cópia)")
        lista.toMutableList().apply { add(i + 1, copia) }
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
