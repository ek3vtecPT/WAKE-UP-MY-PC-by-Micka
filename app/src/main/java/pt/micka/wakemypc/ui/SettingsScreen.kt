package pt.micka.wakemypc.ui

import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Definições: tema, Wi-Fi de casa e cópias de segurança (importar/exportar JSON). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.messages.collect { snackbar.showSnackbar(it.text, withDismissAction = true) }
    }

    var incluirWebhooks by rememberSaveable { mutableStateOf(false) }
    var ssid by rememberSaveable { mutableStateOf(settings.homeSsid) }

    // Guardar ficheiro (Storage Access Framework: sem permissões de armazenamento).
    val guardar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = vm.exportJson(incluirWebhooks)
                withContext(Dispatchers.IO) {
                    contexto.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray()) }
                }
                vm.notify("💾 Lista exportada.")
            } catch (_: Exception) {
                vm.notify("Não foi possível guardar o ficheiro.")
            }
        }
    }

    val abrir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val texto = try {
                withContext(Dispatchers.IO) {
                    contexto.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                }
            } catch (_: Exception) {
                null
            }
            if (texto == null) vm.notify("Não foi possível ler o ficheiro.") else vm.importJson(texto)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Definições") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Titulo("Aspeto")
            Row(
                Modifier.fillMaxWidth().clickable { vm.setMaterialYou(!settings.materialYou) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Cores do sistema (Material You)", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            "Desliga para usar o azul da app"
                        } else {
                            "Só no Android 12 ou mais recente; aqui usa-se o azul da app"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = settings.materialYou, onCheckedChange = vm::setMaterialYou)
            }

            Titulo("Wi-Fi de casa")
            OutlinedTextField(
                value = ssid,
                onValueChange = { ssid = it },
                label = { Text("Nome da rede Wi-Fi (opcional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                supportingText = {
                    Text(
                        "Para saber se estás em casa. Sem a permissão de localização, o Android pode esconder " +
                            "o nome do Wi-Fi; nesse caso a app compara a sub-rede com o IP do PC.",
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )
            FilledTonalButton(onClick = { vm.setHomeSsid(ssid); vm.notify("Wi-Fi de casa guardado.") }) {
                Text("Guardar Wi-Fi de casa")
            }

            Titulo("Cópia da lista de PCs")
            Row(
                Modifier.fillMaxWidth().clickable { incluirWebhooks = !incluirWebhooks },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = incluirWebhooks, onCheckedChange = { incluirWebhooks = it })
                Column {
                    Text("Incluir os segredos (webhooks e chaves do agente)", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Ficam em texto simples no ficheiro: guarda-o num sítio seguro.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { guardar.launch("wakemypc-pcs.json") }) { Text("Exportar") }
                OutlinedButton(onClick = {
                    scope.launch {
                        val json = vm.exportJson(incluirWebhooks)
                        val envio = Intent(Intent.ACTION_SEND)
                            .setType("application/json")
                            .putExtra(Intent.EXTRA_SUBJECT, "Wake My PC — lista de PCs")
                            .putExtra(Intent.EXTRA_TEXT, json)
                        contexto.startActivity(Intent.createChooser(envio, "Partilhar lista de PCs"))
                    }
                }) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Partilhar")
                }
            }
            OutlinedButton(onClick = { abrir.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) {
                Text("Importar de ficheiro…")
            }
            Text(
                "Ao importar, os PCs com o mesmo identificador são atualizados e os novos juntam-se ao fim da lista.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Titulo(texto: String) {
    Column {
        Spacer(Modifier.height(4.dp))
        HorizontalDivider()
        Spacer(Modifier.height(12.dp))
        Text(texto, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    }
}
