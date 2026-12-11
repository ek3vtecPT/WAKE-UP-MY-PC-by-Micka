package pt.micka.wakemypc.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import pt.micka.wakemypc.data.Pc
import pt.micka.wakemypc.data.PcRepository
import pt.micka.wakemypc.wol.StatusChecker
import pt.micka.wakemypc.wol.WakeResult
import pt.micka.wakemypc.wol.Waker
import pt.micka.wakemypc.shortcuts.Shortcuts
import pt.micka.wakemypc.tile.WakeTileService
import pt.micka.wakemypc.widget.WakeWidget
import androidx.glance.appwidget.updateAll
import android.content.ComponentName
import android.service.quicksettings.TileService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import pt.micka.wakemypc.data.AppSettings
import pt.micka.wakemypc.data.Backup
import pt.micka.wakemypc.data.ForceMode
import pt.micka.wakemypc.data.RemoteMode
import pt.micka.wakemypc.data.PcSecrets
import pt.micka.wakemypc.data.SecretStore
import pt.micka.wakemypc.data.SleepMode
import pt.micka.wakemypc.wol.Sleeper
import pt.micka.wakemypc.data.SettingsRepository
import pt.micka.wakemypc.data.displayName
import pt.micka.wakemypc.data.statusPorts
import pt.micka.wakemypc.wol.Home
import pt.micka.wakemypc.wol.MacAddress
import java.util.UUID

/** Estado de um PC, tal como aparece no cartão. */
sealed interface PcStatus {
    /** Sem IP/nome configurado, ou ainda não verificado. */
    data object Unknown : PcStatus
    data object Checking : PcStatus
    data object Online : PcStatus
    data object Offline : PcStatus
    data class Waking(val seconds: Int) : PcStatus
    data class Sleeping(val seconds: Int) : PcStatus
    /** Fora da rede de casa: não dá para verificar. */
    data object Away : PcStatus
}

/** Mensagem para a snackbar. [vibrate] pede uma vibração curta (PC acordou). */
data class UiMessage(val text: String, val vibrate: Boolean = false)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = PcRepository(app)
    private val settingsRepo = SettingsRepository(app)
    private val secrets = SecretStore(app)

    val settings: StateFlow<AppSettings> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    /** `null` enquanto carrega. */
    val pcs: StateFlow<List<Pc>?> = repo.pcs.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _status = MutableStateFlow<Map<String, PcStatus>>(emptyMap())
    val status: StateFlow<Map<String, PcStatus>> = _status.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val wakeJobs = mutableMapOf<String, Job>()

    init {
        // Verifica o estado ao abrir a app.
        viewModelScope.launch {
            pcs.filterNotNull().first()
            refreshAll()
        }
        // Mantém o widget, o tile e os atalhos em sintonia com a lista.
        viewModelScope.launch(Dispatchers.Default) {
            pcs.filterNotNull().distinctUntilChanged().collect { lista ->
                runCatching { Shortcuts.update(app, lista) }
                runCatching { WakeWidget().updateAll(app) }
                runCatching {
                    TileService.requestListeningState(app, ComponentName(app, WakeTileService::class.java))
                }
            }
        }
    }

    // ---------- Lista ----------

    /** Grava o PC e os segredos (cifrados). Só se guardam os segredos dos modos em uso. */
    fun save(pc: Pc, s: PcSecrets) = viewModelScope.launch {
        val usados = PcSecrets(
            wakeWebhook = s.wakeWebhook.takeIf { pc.remoteMode == RemoteMode.HOME_ASSISTANT }.orEmpty(),
            sleepWebhook = s.sleepWebhook.takeIf { pc.sleepMode == SleepMode.HOME_ASSISTANT }.orEmpty(),
            agentKey = s.agentKey.takeIf { pc.sleepMode == SleepMode.AGENT }.orEmpty(),
        )
        withContext(Dispatchers.IO) { secrets.save(pc.id, usados) }
        repo.save(pc)
        refresh(pc)
    }

    /** Segredos de um PC (decifrados), para o ecrã de edição. */
    fun secretsFor(id: String): PcSecrets = secrets.load(id)

    fun delete(pc: Pc) = viewModelScope.launch {
        wakeJobs.remove(pc.id)?.cancel()
        repo.delete(pc.id)
        withContext(Dispatchers.IO) { secrets.delete(pc.id) }
        _status.update { it - pc.id }
    }

    fun duplicate(pc: Pc) = viewModelScope.launch {
        val copia = pc.copy(id = UUID.randomUUID().toString(), name = "${pc.name} (cópia)")
        withContext(Dispatchers.IO) {
            secrets.save(copia.id, secrets.load(pc.id))
        }
        repo.insertAfter(pc.id, copia)
    }

    /** Cartão: Auto → Casa → Fora → Auto. */
    fun cycleForceMode(pc: Pc) = viewModelScope.launch {
        val proximo = ForceMode.entries[(pc.forceMode.ordinal + 1) % ForceMode.entries.size]
        repo.save(pc.copy(forceMode = proximo))
    }

    fun toggleFavorite(pc: Pc) = viewModelScope.launch { repo.save(pc.copy(favorite = !pc.favorite)) }

    fun reorder(ids: List<String>) = viewModelScope.launch { repo.reorder(ids) }

    // ---------- Estado ----------

    /** Pull-to-refresh: verifica todos os PCs com IP/nome (exceto os que estão a acordar). */
    fun refreshAll() {
        if (_refreshing.value) return
        viewModelScope.launch {
            _refreshing.value = true
            try {
                pcs.value.orEmpty()
                    .filter { wakeJobs[it.id]?.isActive != true }
                    .map { pc -> launch { refresh(pc) } }
                    .joinAll()
            } finally {
                _refreshing.value = false
            }
        }
    }

    private suspend fun refresh(pc: Pc) {
        if (pc.host.isBlank()) {
            setStatus(pc.id, PcStatus.Unknown)
            return
        }
        if (!Home.isHome(getApplication(), pc, settings.value.homeSsid)) {
            setStatus(pc.id, PcStatus.Away)
            return
        }
        setStatus(pc.id, PcStatus.Checking)
        val online = StatusChecker.isOnline(pc.host, pc.statusPorts)
        if (wakeJobs[pc.id]?.isActive == true) return // entretanto começou a acordar
        setStatus(pc.id, if (online) PcStatus.Online else PcStatus.Offline)
    }

    private fun setStatus(id: String, s: PcStatus) = _status.update { it + (id to s) }

    // ---------- Acordar ----------

    fun wake(pc: Pc) {
        if (wakeJobs[pc.id]?.isActive == true) return
        wakeJobs[pc.id] = viewModelScope.launch { doWake(pc) }
    }

    private suspend fun doWake(pc: Pc) {
        val nome = pc.displayName
        when (val r = Waker.send(getApplication(), pc)) {
            is WakeResult.Error -> return say(r.message)
            is WakeResult.Sent -> if (r.remote) {
                // Fora de casa não há como verificar o PC: fica só a confirmação do envio.
                setStatus(pc.id, PcStatus.Away)
                return say(r.message)
            }
        }
        if (pc.host.isBlank()) {
            say("📨 Pacote mágico enviado para «$nome». Configura o IP do PC para ver quando liga.")
            return
        }
        acompanhar(pc, nome)
    }

    // ---------- Suspender ----------

    fun sleep(pc: Pc) {
        if (wakeJobs[pc.id]?.isActive == true) return
        wakeJobs[pc.id] = viewModelScope.launch { doSleep(pc) }
    }

    private suspend fun doSleep(pc: Pc) {
        val nome = pc.displayName
        when (val r = Sleeper.send(getApplication(), pc)) {
            is WakeResult.Error -> return say(r.message)
            is WakeResult.Sent -> if (r.remote || pc.host.isBlank() ||
                !Home.isHome(getApplication(), pc, settings.value.homeSsid)
            ) {
                // Não dá para confirmar (fora de casa ou sem IP): fica só a confirmação do envio.
                return say(r.message)
            }
        }
        // Espera até o PC deixar de responder (máx. 60 s).
        val inicio = SystemClock.elapsedRealtime()
        fun segundos() = ((SystemClock.elapsedRealtime() - inicio) / 1000).toInt()
        while (segundos() < SLEEP_TIMEOUT_S) {
            setStatus(pc.id, PcStatus.Sleeping(segundos()))
            delay(2500)
            if (!StatusChecker.isOnline(pc.host, pc.statusPorts)) {
                setStatus(pc.id, PcStatus.Offline)
                _messages.send(UiMessage("💤 «$nome» suspenso em ${segundos()} s", vibrate = true))
                return
            }
        }
        setStatus(pc.id, PcStatus.Online)
        say("O pedido foi aceite mas «$nome» continua ligado. Vê se o PC suporta suspensão (Ajuda).")
    }

    /** Usado pelos atalhos da app: acorda o PC com este id (espera que a lista carregue). */
    fun wakeById(id: String) {
        viewModelScope.launch {
            val pc = pcs.filterNotNull().first().firstOrNull { it.id == id }
            if (pc == null) say("Esse PC já não existe.") else wake(pc)
        }
    }

    /** Verifica o PC a cada ~2,5 s durante até 90 s, mostrando o tempo decorrido. */
    private suspend fun acompanhar(pc: Pc, nome: String) {
        val inicio = SystemClock.elapsedRealtime()
        fun segundos() = ((SystemClock.elapsedRealtime() - inicio) / 1000).toInt()

        setStatus(pc.id, PcStatus.Waking(0))
        val relogio = viewModelScope.launch {
            while (isActive) {
                setStatus(pc.id, PcStatus.Waking(segundos()))
                delay(1000)
            }
        }
        try {
            while (segundos() < WAKE_TIMEOUT_S) {
                if (StatusChecker.isOnline(pc.host, pc.statusPorts)) {
                    relogio.cancel()
                    setStatus(pc.id, PcStatus.Online)
                    _messages.send(UiMessage("✅ «$nome» ligado em ${segundos()} s", vibrate = true))
                    return
                }
                delay(2500)
            }
            relogio.cancel()
            setStatus(pc.id, PcStatus.Offline)
            say("Pacote enviado mas «$nome» não respondeu — verifica o WoL na BIOS/Windows (vê a Ajuda).")
        } finally {
            relogio.cancel()
        }
    }

    // ---------- Definições ----------

    fun setMaterialYou(v: Boolean) = viewModelScope.launch { settingsRepo.setMaterialYou(v) }

    fun setHomeSsid(v: String) = viewModelScope.launch { settingsRepo.setHomeSsid(v) }

    // ---------- Importar / exportar ----------

    /** JSON com a lista de PCs; os segredos (webhooks, chaves do agente) só vão se [includeSecrets]. */
    suspend fun exportJson(includeSecrets: Boolean): String = withContext(Dispatchers.IO) {
        val lista = pcs.filterNotNull().first()
        val segredos = if (includeSecrets) {
            lista.associate { it.id to secrets.load(it.id) }.filterValues { !it.isEmpty }
        } else {
            emptyMap()
        }
        exportJsonFormat.encodeToString(Backup(pcs = lista, secrets = segredos))
    }

    fun importJson(texto: String) = viewModelScope.launch {
        val backup = try {
            PcRepository.json.decodeFromString<Backup>(texto)
        } catch (_: Exception) {
            return@launch say("Ficheiro inválido: não é uma exportação do Wake My PC.")
        }
        val validos = backup.pcs.filter { it.id.isNotBlank() && MacAddress.isValid(it.mac) }
        if (validos.isEmpty()) return@launch say("O ficheiro não tem PCs válidos.")
        withContext(Dispatchers.IO) {
            val ids = validos.map { it.id }.toSet()
            backup.webhooks.forEach { (id, url) -> if (id in ids) secrets.setWebhook(id, url) }
            backup.secrets.forEach { (id, s) -> if (id in ids) secrets.save(id, s) }
        }
        repo.merge(validos)
        say("📥 Importados ${validos.size} PC(s).")
        refreshAll()
    }

    fun notify(texto: String) = viewModelScope.launch { say(texto) }

    private suspend fun say(texto: String) = _messages.send(UiMessage(texto))

    companion object {
        const val WAKE_TIMEOUT_S = 90
        const val SLEEP_TIMEOUT_S = 60
        private val exportJsonFormat = Json {
            prettyPrint = true
            encodeDefaults = true
        }
    }
}
