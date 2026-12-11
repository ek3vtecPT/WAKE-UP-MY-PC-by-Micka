package pt.micka.wakemypc.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.micka.wakemypc.data.ForceMode
import pt.micka.wakemypc.data.Pc
import pt.micka.wakemypc.data.PcSecrets
import pt.micka.wakemypc.data.SleepMode
import pt.micka.wakemypc.wol.SleepProtocol
import pt.micka.wakemypc.data.RemoteMode
import pt.micka.wakemypc.data.PcStyle
import pt.micka.wakemypc.wol.Ipv4
import pt.micka.wakemypc.wol.LocalNetworks
import pt.micka.wakemypc.wol.MacAddress

/** Ecrã para adicionar ou editar um PC. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PcEditScreen(
    initial: Pc,
    initialSecrets: PcSecrets,
    isNew: Boolean,
    onSave: (Pc, PcSecrets) -> Unit,
    onCancel: () -> Unit,
) {
    var nome by rememberSaveable { mutableStateOf(initial.name) }
    var mac by rememberSaveable { mutableStateOf(initial.mac) }
    var emoji by rememberSaveable { mutableStateOf(initial.emoji) }
    var cor by rememberSaveable { mutableLongStateOf(initial.color) }
    var autoBroadcast by rememberSaveable { mutableStateOf(initial.autoBroadcast) }
    var broadcast by rememberSaveable { mutableStateOf(initial.broadcast) }
    var porta by rememberSaveable { mutableIntStateOf(initial.port) }
    var ambasPortas by rememberSaveable { mutableStateOf(initial.bothPorts) }
    var host by rememberSaveable { mutableStateOf(initial.host) }
    var secureOn by rememberSaveable { mutableStateOf(initial.secureOn) }
    var favorito by rememberSaveable { mutableStateOf(initial.favorite) }
    var modoRemoto by rememberSaveable { mutableStateOf(initial.remoteMode) }
    var remoteHost by rememberSaveable { mutableStateOf(initial.remoteHost) }
    var remotePort by rememberSaveable { mutableStateOf(initial.remotePort.toString()) }
    var webhook by rememberSaveable { mutableStateOf(initialSecrets.wakeWebhook) }
    var modoSuspender by rememberSaveable { mutableStateOf(initial.sleepMode) }
    var chaveAgente by rememberSaveable { mutableStateOf(initialSecrets.agentKey) }
    var portaAgente by rememberSaveable { mutableStateOf(initial.agentPort.toString()) }
    var webhookSuspender by rememberSaveable { mutableStateOf(initialSecrets.sleepWebhook) }
    var tentouGuardar by rememberSaveable { mutableStateOf(false) }

    // Validação (os erros só aparecem depois de tentar guardar, ou se o campo já tiver texto inválido).
    val erroNome = if (nome.isBlank()) "Dá um nome ao PC" else null
    val erroMac = when {
        mac.isBlank() -> "O MAC é obrigatório"
        !MacAddress.isValid(mac) -> "MAC inválido (ex.: AA:BB:CC:DD:EE:FF)"
        else -> null
    }
    val erroBroadcast = if (!autoBroadcast && !Ipv4.isValid(broadcast)) "Broadcast inválido (ex.: 192.168.1.255)" else null
    val erroSecureOn = if (secureOn.isNotBlank() && !MacAddress.isValid(secureOn)) "São 6 bytes (ex.: 01:02:03:04:05:06)" else null
    val erroRemoteHost = if (modoRemoto == RemoteMode.ROUTER && remoteHost.isBlank()) "Indica o IP público ou o DDNS" else null
    val erroRemotePort = if (modoRemoto == RemoteMode.ROUTER && remotePort.toIntOrNull() !in 1..65535) "Porta entre 1 e 65535" else null
    val erroWebhook = if (modoRemoto == RemoteMode.HOME_ASSISTANT && !webhookValido(webhook)) "URL https://… do webhook do Home Assistant" else null
    val agente = modoSuspender == SleepMode.AGENT
    val erroHostAgente = if (agente && host.isBlank()) "Para suspender pelo agente, indica o IP do PC" else null
    val erroChave = if (agente && !SleepProtocol.isValidKey(chaveAgente)) "Copia a chave que o instalador mostrou no PC" else null
    val erroPortaAgente = if (agente && portaAgente.toIntOrNull() !in 1..65535) "Porta entre 1 e 65535" else null
    val erroWebhookSuspender = if (modoSuspender == SleepMode.HOME_ASSISTANT && !webhookValido(webhookSuspender)) "URL https://… do webhook de suspensão" else null
    val valido = listOf(
        erroNome, erroMac, erroBroadcast, erroSecureOn, erroRemoteHost, erroRemotePort, erroWebhook,
        erroHostAgente, erroChave, erroPortaAgente, erroWebhookSuspender,
    ).all { it == null }

    val contexto = LocalContext.current
    val redeAtual = remember { LocalNetworks.current(contexto) }

    fun guardar() {
        tentouGuardar = true
        if (!valido) return
        onSave(
            initial.copy(
                name = nome.trim(),
                mac = MacAddress.normalize(mac)!!,
                emoji = emoji,
                color = cor,
                autoBroadcast = autoBroadcast,
                broadcast = broadcast.trim(),
                port = porta,
                bothPorts = ambasPortas,
                host = host.trim(),
                secureOn = secureOn.takeIf { it.isNotBlank() }?.let { MacAddress.normalize(it) } ?: "",
                favorite = favorito,
                remoteMode = modoRemoto,
                remoteHost = remoteHost.trim(),
                remotePort = remotePort.toIntOrNull() ?: 9,
                // Sem modo remoto, o cartão volta ao automático.
                forceMode = if (modoRemoto == RemoteMode.NONE) ForceMode.AUTO else initial.forceMode,
                sleepMode = modoSuspender,
                agentPort = portaAgente.toIntOrNull() ?: SleepProtocol.DEFAULT_PORT,
            ),
            PcSecrets(
                wakeWebhook = webhook.trim(),
                sleepWebhook = webhookSuspender.trim(),
                agentKey = SleepProtocol.normalizeKey(chaveAgente),
            ),
        )
    }

    fun mostrar(erro: String?, texto: String) = erro != null && (tentouGuardar || texto.isNotBlank())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "Novo PC" else "Editar PC") },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    TextButton(onClick = ::guardar) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Text(" Guardar")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = nome,
                onValueChange = { nome = it },
                label = { Text("Nome") },
                placeholder = { Text("PC do escritório") },
                singleLine = true,
                isError = tentouGuardar && erroNome != null,
                supportingText = { if (tentouGuardar && erroNome != null) Text(erroNome) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = mac,
                onValueChange = { mac = it },
                label = { Text("Endereço MAC") },
                placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                singleLine = true,
                isError = mostrar(erroMac, mac),
                supportingText = {
                    Text(if (mostrar(erroMac, mac)) erroMac!! else "No Windows: ipconfig /all ou getmac /v")
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )

            Secao("Aspeto")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PcStyle.EMOJIS.forEach { e ->
                    FilterChip(selected = e == emoji, onClick = { emoji = e }, label = { Text(e, fontSize = 20.sp) })
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PcStyle.COLORS.forEach { c ->
                    val selecionada = c == cor
                    Box(
                        Modifier
                            .size(36.dp)
                            .background(Color(c), CircleShape)
                            .then(
                                if (selecionada) Modifier.border(BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface), CircleShape)
                                else Modifier
                            )
                            .clickable { cor = c },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selecionada) Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Secao("Rede")
            LinhaSwitch(
                titulo = "Broadcast automático",
                subtitulo = redeAtual?.broadcast?.let { "Rede atual: $it" } ?: "Calculado a partir do Wi-Fi a que estiveres ligado",
                checked = autoBroadcast,
                onChange = { autoBroadcast = it },
            )
            if (!autoBroadcast) {
                OutlinedTextField(
                    value = broadcast,
                    onValueChange = { broadcast = it },
                    label = { Text("Endereço de broadcast") },
                    placeholder = { Text(redeAtual?.broadcast ?: "192.168.1.255") },
                    singleLine = true,
                    isError = mostrar(erroBroadcast, broadcast),
                    supportingText = { if (mostrar(erroBroadcast, broadcast)) Text(erroBroadcast!!) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Text("Porta UDP", style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(9, 7).forEach { p ->
                    FilterChip(
                        selected = porta == p && !ambasPortas,
                        enabled = !ambasPortas,
                        onClick = { porta = p },
                        label = { Text(if (p == 9) "9 (habitual)" else "7") },
                    )
                }
            }
            LinhaSwitch(
                titulo = "Enviar nas portas 9 e 7",
                subtitulo = "Mais fiável se não souberes qual o PC usa",
                checked = ambasPortas,
                onChange = { ambasPortas = it },
            )

            OutlinedTextField(
                value = host,
                onValueChange = { host = it },
                label = { Text("IP ou nome do PC (opcional)") },
                placeholder = { Text("192.168.1.50") },
                singleLine = true,
                isError = tentouGuardar && erroHostAgente != null,
                supportingText = {
                    Text(
                        if (tentouGuardar && erroHostAgente != null) erroHostAgente
                        else "Para saber se o PC está ligado. Reserva este IP no router (DHCP estático).",
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )

            Secao("Fora de casa")
            Text(
                "Quando não estás no Wi-Fi de casa, a app usa este modo. Vê a Ajuda para configurar o router ou o Home Assistant.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    RemoteMode.NONE to "Desligado",
                    RemoteMode.ROUTER to "Router",
                    RemoteMode.HOME_ASSISTANT to "Home Assistant",
                ).forEach { (modo, texto) ->
                    FilterChip(selected = modoRemoto == modo, onClick = { modoRemoto = modo }, label = { Text(texto) })
                }
            }
            when (modoRemoto) {
                RemoteMode.ROUTER -> {
                    OutlinedTextField(
                        value = remoteHost,
                        onValueChange = { remoteHost = it },
                        label = { Text("IP público ou DDNS") },
                        placeholder = { Text("micka.duckdns.org") },
                        singleLine = true,
                        isError = tentouGuardar && erroRemoteHost != null,
                        supportingText = { if (tentouGuardar && erroRemoteHost != null) Text(erroRemoteHost) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = remotePort,
                        onValueChange = { v -> remotePort = v.filter(Char::isDigit).take(5) },
                        label = { Text("Porta UDP reencaminhada no router") },
                        singleLine = true,
                        isError = erroRemotePort != null,
                        supportingText = { Text(erroRemotePort ?: "A porta externa que reencaminhaste para o broadcast da rede") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                RemoteMode.HOME_ASSISTANT -> OutlinedTextField(
                    value = webhook,
                    onValueChange = { webhook = it },
                    label = { Text("URL do webhook") },
                    placeholder = { Text("https://…/api/webhook/acordar_pc") },
                    isError = mostrar(erroWebhook, webhook),
                    supportingText = {
                        Text(if (mostrar(erroWebhook, webhook)) erroWebhook!! else "Guardado cifrado no telemóvel 🔒")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                RemoteMode.NONE -> Unit
            }

            Secao("Suspender o PC")
            Text(
                "Mostra o botão 💤 no cartão. O Windows precisa do agente Wake My PC (pasta pc-agent do projeto) ou de um webhook do Home Assistant.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    SleepMode.NONE to "Desligado",
                    SleepMode.AGENT to "Agente no PC",
                    SleepMode.HOME_ASSISTANT to "Home Assistant",
                ).forEach { (modo, texto) ->
                    FilterChip(selected = modoSuspender == modo, onClick = { modoSuspender = modo }, label = { Text(texto) })
                }
            }
            when (modoSuspender) {
                SleepMode.AGENT -> {
                    OutlinedTextField(
                        value = chaveAgente,
                        onValueChange = { chaveAgente = it },
                        label = { Text("Chave do agente") },
                        placeholder = { Text("XXXX-XXXX-XXXX-XXXX-XXXX") },
                        singleLine = true,
                        isError = mostrar(erroChave, chaveAgente),
                        supportingText = {
                            Text(if (mostrar(erroChave, chaveAgente)) erroChave!! else "Mostrada no fim da instalação no PC. Guardada cifrada 🔒")
                        },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = portaAgente,
                        onValueChange = { v -> portaAgente = v.filter(Char::isDigit).take(5) },
                        label = { Text("Porta TCP do agente") },
                        singleLine = true,
                        isError = erroPortaAgente != null,
                        supportingText = { Text(erroPortaAgente ?: "${SleepProtocol.DEFAULT_PORT} por defeito") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SleepMode.HOME_ASSISTANT -> OutlinedTextField(
                    value = webhookSuspender,
                    onValueChange = { webhookSuspender = it },
                    label = { Text("URL do webhook de suspensão") },
                    placeholder = { Text("https://…/api/webhook/suspender_pc") },
                    isError = mostrar(erroWebhookSuspender, webhookSuspender),
                    supportingText = {
                        Text(if (mostrar(erroWebhookSuspender, webhookSuspender)) erroWebhookSuspender!! else "Guardado cifrado no telemóvel 🔒")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                SleepMode.NONE -> Unit
            }

            Secao("Avançado")
            OutlinedTextField(
                value = secureOn,
                onValueChange = { secureOn = it },
                label = { Text("Password SecureOn (opcional)") },
                placeholder = { Text("Raramente usada") },
                singleLine = true,
                isError = mostrar(erroSecureOn, secureOn),
                supportingText = { if (mostrar(erroSecureOn, secureOn)) Text(erroSecureOn!!) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, keyboardType = KeyboardType.Ascii),
                modifier = Modifier.fillMaxWidth(),
            )
            LinhaSwitch(
                titulo = "Favorito",
                subtitulo = "Aparece no widget e nos atalhos; o primeiro favorito é o PC do tile",
                checked = favorito,
                onChange = { favorito = it },
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun webhookValido(url: String): Boolean {
    val u = url.trim()
    if (!u.startsWith("https://", ignoreCase = true)) return false
    return try {
        java.net.URL(u).host.isNotBlank()
    } catch (_: Exception) {
        false
    }
}

@Composable
private fun Secao(titulo: String) {
    Column {
        Spacer(Modifier.height(8.dp))
        HorizontalDivider()
        Spacer(Modifier.height(12.dp))
        Text(titulo, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun LinhaSwitch(titulo: String, subtitulo: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge)
            Text(subtitulo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
