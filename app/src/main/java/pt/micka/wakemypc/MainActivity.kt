package pt.micka.wakemypc

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pt.micka.wakemypc.data.Pc
import pt.micka.wakemypc.shortcuts.Shortcuts
import pt.micka.wakemypc.ui.HelpScreen
import pt.micka.wakemypc.ui.MainViewModel
import pt.micka.wakemypc.ui.PcEditScreen
import pt.micka.wakemypc.ui.PcListScreen
import pt.micka.wakemypc.ui.SettingsScreen
import pt.micka.wakemypc.ui.theme.WakeMyPcTheme

/**
 * Única Activity. A "navegação" é um simples estado com o ecrã atual:
 * lista, edição de um PC, definições ou ajuda.
 */
class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Só na primeira criação: uma rotação não deve voltar a acordar o PC.
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            WakeMyPcTheme(materialYou = settings.materialYou) {
                val pcs by vm.pcs.collectAsStateWithLifecycle()

                // LISTA, DEFINICOES, AJUDA, NOVO ou "editar:<id>".
                var ecra by rememberSaveable { mutableStateOf(LISTA) }
                val voltar = { ecra = LISTA }
                if (ecra != LISTA) BackHandler(onBack = voltar)

                when {
                    ecra == LISTA -> PcListScreen(
                        vm = vm,
                        onAdd = { ecra = NOVO },
                        onEdit = { ecra = EDITAR + it.id },
                        onSettings = { ecra = DEFINICOES },
                        onHelp = { ecra = AJUDA },
                    )
                    ecra == DEFINICOES -> SettingsScreen(vm = vm, onBack = voltar)
                    ecra == AJUDA -> HelpScreen(onBack = voltar)
                    else -> {
                        val novo = remember(ecra) { Pc() }
                        val pc = if (ecra == NOVO) novo else pcs?.firstOrNull { it.id == ecra.removePrefix(EDITAR) }
                        if (pc == null) {
                            // O PC deixou de existir (ex.: apagado): volta à lista.
                            if (pcs != null) LaunchedEffect(Unit) { voltar() }
                        } else {
                            val segredos = remember(pc.id) { vm.secretsFor(pc.id) }
                            PcEditScreen(
                                initial = pc,
                                initialSecrets = segredos,
                                isNew = ecra == NOVO,
                                onSave = { editado, novosSegredos ->
                                    vm.save(editado, novosSegredos)
                                    voltar()
                                },
                                onCancel = voltar,
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** Atalho da app "Acordar <PC>": acorda logo, com o progresso visível na lista. */
    private fun handleIntent(intent: Intent?) {
        if (intent?.action != Shortcuts.ACTION_WAKE) return
        intent.getStringExtra(Shortcuts.EXTRA_PC_ID)?.let(vm::wakeById)
    }

    private companion object {
        const val LISTA = "lista"
        const val DEFINICOES = "definicoes"
        const val AJUDA = "ajuda"
        const val NOVO = "novo"
        const val EDITAR = "editar:"
    }
}
