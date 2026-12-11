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

/** Estado de um PC, tal como aparece no cartão. */
sealed interface PcStatus {
    /** Sem IP/nome configurado, ou ainda não verificado. */
    data object Unknown : PcStatus
    data object Checking : PcStatus
    data object Online : PcStatus
    data object Offline : PcStatus
    data class Waking(val seconds: Int) : PcStatus
}

/** Mensagem para a snackbar. [vibrate] pede uma vibração curta (PC acordou). */
data class UiMessage(val text: String, val vibrate: Boolean = false)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = PcRepository(app)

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

    fun save(pc: Pc) = viewModelScope.launch {
        repo.save(pc)
        refresh(pc)
    }

    fun delete(pc: Pc) = viewModelScope.launch {
        wakeJobs.remove(pc.id)?.cancel()
        repo.delete(pc.id)
        _status.update { it - pc.id }
    }

    fun duplicate(pc: Pc) = viewModelScope.launch { repo.duplicate(pc.id) }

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
        setStatus(pc.id, PcStatus.Checking)
        val online = StatusChecker.isOnline(pc.host)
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
        val nome = pc.name.ifBlank { "PC" }
        when (val r = Waker.send(getApplication(), pc)) {
            is WakeResult.Error -> return say(r.message)
            WakeResult.Sent -> Unit
        }
        if (pc.host.isBlank()) {
            say("📨 Pacote mágico enviado para «$nome». Configura o IP do PC para ver quando liga.")
            return
        }
        acompanhar(pc, nome)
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
                if (StatusChecker.isOnline(pc.host)) {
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

    private suspend fun say(texto: String) = _messages.send(UiMessage(texto))

    companion object {
        const val WAKE_TIMEOUT_S = 90
    }
}
