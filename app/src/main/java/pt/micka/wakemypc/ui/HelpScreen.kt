package pt.micka.wakemypc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class Passo(val titulo: String, val itens: List<String>)

private val PREPARAR_PC = listOf(
    Passo(
        "1. BIOS/UEFI",
        listOf(
            "Ativa «Wake on LAN», «Power On by PCI-E» ou «Resume by LAN» (o nome muda com a marca).",
            "Desativa «ErP», «EuP» ou «Deep Sleep»: cortam a energia à placa de rede.",
        ),
    ),
    Passo(
        "2. Windows → Gestor de Dispositivos → placa de rede → Propriedades",
        listOf(
            "Gestão de energia: marca «Permitir que este dispositivo ative o computador» e «Só permitir que um pacote mágico ative o computador».",
            "Avançadas: «Wake on Magic Packet» = Ativado.",
        ),
    ),
    Passo(
        "3. Desativar o «Arranque rápido»",
        listOf(
            "Painel de Controlo → Opções de energia → «Escolher o que fazem os botões de energia» → «Alterar definições que não estão disponíveis» → desmarca «Ativar arranque rápido».",
            "Com ele ligado, o WoL costuma falhar a partir do encerramento.",
        ),
    ),
    Passo(
        "4. Ligação por cabo",
        listOf("O Wake-on-LAN por Wi-Fi raramente funciona. Usa a placa de rede com cabo."),
    ),
    Passo(
        "5. MAC e IP fixo",
        listOf(
            "Na Linha de Comandos: «ipconfig /all» (Endereço Físico da placa com cabo) ou «getmac /v».",
            "No router, reserva o IP do PC (DHCP estático). Põe esse IP em «IP ou nome do PC» para ver o estado.",
        ),
    ),
    Passo(
        "6. Testar",
        listOf("Encerra o PC, espera uns segundos, toca em «Acordar» e confirma que liga."),
    ),
)

private val FORA_DE_CASA = listOf(
    Passo(
        "Modo Home Assistant (recomendado)",
        listOf(
            "No Home Assistant, cria uma automação com um gatilho Webhook (com «local_only: false») e a ação «wake_on_lan.send_magic_packet» com o MAC do PC.",
            "Copia o URL do webhook (ex.: https://…/api/webhook/acordar_pc_escritorio) para o PC na app, em «Fora de casa».",
            "O URL fica guardado cifrado no telemóvel. O exemplo de YAML está no README do projeto.",
        ),
    ),
    Passo(
        "Modo router",
        listOf(
            "Configura um DDNS (ex.: DuckDNS) para teres um nome fixo para o IP de casa.",
            "No router, reencaminha uma porta UDP (ex.: 9) para o broadcast da rede (ex.: 192.168.1.255).",
            "Muitos routers (incluindo vários da Vodafone) não deixam reencaminhar para o broadcast. Nesse caso usa o modo Home Assistant.",
        ),
    ),
    Passo(
        "Como a app escolhe",
        listOf(
            "Se estiveres no Wi-Fi de casa (nome configurado nas Definições, ou mesma sub-rede do IP do PC), envia em casa; senão, usa o modo remoto.",
            "Toca no rótulo «Modo» no cartão para forçar: automático → sempre em casa → sempre fora.",
        ),
    ),
)

private val SUSPENDER = listOf(
    Passo(
        "Agente no PC (recomendado)",
        listOf(
            "No PC, descarrega o projeto do GitHub, abre a pasta «pc-agent» e faz duplo clique em «Preparar-PC.cmd».",
            "O instalador configura o Wake-on-LAN do Windows, instala o agente e mostra o MAC, o IP e a CHAVE.",
            "Na app: editar o PC → «Suspender o PC» → «Agente no PC» → cola a chave. Só funciona no Wi-Fi de casa.",
            "Nos portáteis Lenovo com «Modern Standby», o botão hiberna em vez de suspender: é assim que o WoL funciona.",
        ),
    ),
    Passo(
        "Home Assistant",
        listOf(
            "Cria um webhook que suspende o PC (ex.: HASS.Agent no PC, comando Sleep) e cola o URL em «Suspender o PC».",
            "Funciona também fora de casa. Há um exemplo de YAML no README.",
        ),
    ),
)

private val LENOVO = listOf(
    Passo(
        "BIOS dos Lenovo (F1 ou F2 no arranque)",
        listOf(
            "ThinkPad: Config → Network → «Wake On LAN» = AC Only. Com dock: «Wake On LAN from Dock» = On.",
            "ThinkCentre: Power → Automatic Power On → «Wake on LAN» = Primary; «Enhanced Power Saving Mode» = Disabled.",
            "IdeaPad/Legion/Yoga: procura «Wake on LAN» em Configuration (muitos modelos não têm).",
            "Portáteis: ligados à corrente e com cabo de rede (ou dock com «MAC address pass-through»).",
        ),
    ),
)

private val ATALHOS = listOf(
    Passo(
        "Atalhos rápidos",
        listOf(
            "Widget: pressão longa no ecrã principal → Widgets → Wake My PC. Mostra os PCs favoritos.",
            "Tile: na barra de notificações, edita os mosaicos e arrasta «Acordar PC». Acorda o primeiro favorito.",
            "Pressão longa no ícone da app: um atalho por PC favorito.",
        ),
    ),
)

/** Ecrã Ajuda: guia para preparar o PC, fora de casa e atalhos. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ajuda") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Seccao("🛠️ Preparar o PC (Windows)", PREPARAR_PC)
            Seccao("💻 Lenovo", LENOVO)
            Seccao("💤 Suspender o PC", SUSPENDER)
            Seccao("🌍 Fora de casa", FORA_DE_CASA)
            Seccao("⚡ Widget, tile e atalhos", ATALHOS)
            Text(
                "Se o pacote é enviado mas o PC não liga, revê os passos 1 a 3: são a causa mais comum.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Seccao(titulo: String, passos: List<Passo>) {
    Text(titulo, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    passos.forEach { passo ->
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(passo.titulo, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                passo.itens.forEach { Text("•  $it", style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}
