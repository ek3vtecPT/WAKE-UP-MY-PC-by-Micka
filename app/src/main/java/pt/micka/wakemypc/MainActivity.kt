package pt.micka.wakemypc

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pt.micka.wakemypc.data.Pc
import pt.micka.wakemypc.ui.MainViewModel
import pt.micka.wakemypc.ui.PcEditScreen
import pt.micka.wakemypc.ui.PcListScreen
import pt.micka.wakemypc.ui.theme.WakeMyPcTheme

/** Única Activity. A "navegação" é só lista ↔ edição, por isso basta um estado. */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WakeMyPcTheme {
                val vm: MainViewModel = viewModel()
                val pcs by vm.pcs.collectAsStateWithLifecycle()

                // null = lista; NOVO = PC novo; outro valor = id do PC a editar.
                var editar by rememberSaveable { mutableStateOf<String?>(null) }

                val emEdicao = editar
                if (emEdicao == null) {
                    PcListScreen(
                        vm = vm,
                        onAdd = { editar = NOVO },
                        onEdit = { editar = it.id },
                    )
                } else {
                    val novo = remember(emEdicao) { Pc() }
                    val pc = if (emEdicao == NOVO) novo else pcs?.firstOrNull { it.id == emEdicao }
                    BackHandler { editar = null }
                    if (pc == null) {
                        // O PC deixou de existir (ex.: apagado): volta à lista.
                        if (pcs != null) LaunchedEffect(Unit) { editar = null }
                    } else {
                        PcEditScreen(
                            initial = pc,
                            isNew = emEdicao == NOVO,
                            onSave = {
                                vm.save(it)
                                editar = null
                            },
                            onCancel = { editar = null },
                        )
                    }
                }
            }
        }
    }

    private companion object {
        const val NOVO = "__novo__"
    }
}
