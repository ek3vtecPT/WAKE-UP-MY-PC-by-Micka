package pt.micka.wakemypc.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/** DataStore único da app (lista de PCs + definições). */
internal val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "wakemypc")

internal fun DataStore<Preferences>.safeData(): Flow<Preferences> =
    data.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }

/** Definições gerais da app. */
data class AppSettings(
    /** `true`: cores do sistema (Material You); `false`: o azul #2563EB. */
    val materialYou: Boolean = true,
    /** Nome da rede Wi-Fi de casa (opcional). Ver nota em [pt.micka.wakemypc.wol.Home]. */
    val homeSsid: String = "",
)

class SettingsRepository(context: Context) {

    private val store = context.applicationContext.dataStore
    private val kMaterialYou = booleanPreferencesKey("material_you")
    private val kHomeSsid = stringPreferencesKey("home_ssid")

    val settings: Flow<AppSettings> = store.safeData().map {
        AppSettings(
            materialYou = it[kMaterialYou] ?: true,
            homeSsid = it[kHomeSsid] ?: "",
        )
    }

    suspend fun setMaterialYou(v: Boolean) {
        store.edit { it[kMaterialYou] = v }
    }

    suspend fun setHomeSsid(v: String) {
        store.edit { it[kHomeSsid] = v.trim() }
    }
}
