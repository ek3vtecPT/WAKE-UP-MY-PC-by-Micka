# WAKE MY PC by Micka

App Android pequena e rápida para **acordar PCs por Wake-on-LAN** com um toque e ver se já estão ligados.

- Kotlin + Jetpack Compose (Material 3), uma só Activity, ViewModel + repositório (DataStore).
- Sem bibliotecas externas para o WoL: `DatagramSocket` + coroutines.
- Permissões: `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`. Sem localização.
- `applicationId`: `pt.micka.wakemypc` (o APK de debug usa `pt.micka.wakemypc.debug`, para poder coexistir).

## Plano por versões

| Versão | Conteúdo | Estado |
|---|---|---|
| **1.0** | Lista de PCs (adicionar, editar, duplicar, apagar, reordenar), acordar em casa, estado ligado/desligado, build no GitHub Actions | ✅ |
| **1.01** | Widget (Glance), tile nas Definições Rápidas, atalhos da app | ✅ |
| **1.02** | Fora de casa (router + Home Assistant), importar/exportar JSON, ecrã Ajuda, escolha de tema | ✅ |
| **1.03** | Botão **💤 Suspender** (agente no PC ou Home Assistant) + pasta `pc-agent` para preparar o PC | ✅ |

## Descarregar o APK

1. Vai a **Actions → Build APK** e abre a execução mais recente (verde ✅).
2. Em **Artifacts**, descarrega `WakeMyPC-v1.03` (é um `.zip` com o APK).
3. Para uma versão "oficial", cria uma tag (`git tag v1.03 && git push origin v1.03`): o Actions cria uma **Release** com o APK anexado.

Sem keystore configurada é gerado o **APK de debug** (`WakeMyPC-v1.03-debug.apk`), que se instala normalmente.

## Como funciona

- **Acordar:** envia o *magic packet* (6 × `0xFF` + 16 × MAC, +6 bytes de SecureOn se existir) **4 vezes**, para o broadcast da sub-rede **e** para `255.255.255.255`, na porta 9 (ou 7, ou ambas).
- O broadcast automático é calculado a partir do IP e do prefixo da rede Wi-Fi/cabo atual.
- **Estado:** ligação TCP rápida às portas 3389 (RDP), 445 (SMB) e 135 (RPC); um "ligação recusada" também conta como ligado. Ping só como alternativa.
- Depois de acordar, verifica a cada ~2,5 s durante até 90 s e mostra "✅ PC ligado em 23 s" com vibração curta.
- Atualiza ao abrir a app e ao puxar a lista para baixo. Nada corre em segundo plano.

## Atalhos rápidos (v1.01)

- **Widget:** pressão longa no ecrã principal → Widgets → *Wake My PC*. Mostra um botão "Acordar" por PC **favorito** (ou todos, se não marcaste nenhum). Só envia o pacote (não fica a verificar), para ser instantâneo.
- **Tile nas Definições Rápidas:** puxa a barra de notificações → editar (lápis) → arrasta *Acordar PC*. Acorda o **PC predefinido**: o primeiro favorito, ou o primeiro da lista.
- **Atalhos da app:** pressão longa no ícone da app → um atalho por PC favorito (até 4). Abre a app e acorda o PC com o progresso visível.

Marca os favoritos no menu ⋮ de cada cartão ou no ecrã de edição.

## Suspender o PC (v1.03)

Cada cartão pode ter um botão **💤 Suspender** (com confirmação). Depois de enviar o pedido, a app espera até o PC deixar de responder e mostra "💤 PC suspenso em 8 s".

O Windows não aceita, sozinho, ordens de suspensão pela rede. Por isso há duas formas:

1. **Agente no PC** (recomendado; só na rede de casa). Na pasta [`pc-agent`](pc-agent/README.md), faz duplo clique em **`Preparar-PC.cmd`**. Este instalador:
   - configura o Wake-on-LAN no Windows;
   - instala um pequeno agente (PowerShell, arranca com o Windows);
   - mostra a **chave** a pôr na app.

   Os pedidos são assinados com HMAC-SHA256 e a chave nunca passa pela rede. Nos portáteis Lenovo com *Modern Standby*, o agente **hiberna** em vez de suspender: é dessa forma que o WoL funciona.
2. **Home Assistant**: um webhook que suspende o PC, por exemplo com o [HASS.Agent](https://github.com/hass-agent/HASS.Agent) no PC (comando *Sleep*). Funciona também fora de casa. Automação de exemplo:

```yaml
alias: Suspender PC do escritório (Wake My PC)
triggers:
  - trigger: webhook
    webhook_id: suspender_pc_escritorio_xyz123
    allowed_methods: [POST]
    local_only: false
actions:
  - action: button.press
    target:
      entity_id: button.pc_escritorio_sleep   # botão criado pelo HASS.Agent
mode: single
```

Com o agente instalado, a app também usa a porta do agente para saber se o PC está ligado. Isto funciona mesmo no Windows Home, que não tem RDP.

## Fora de casa (v1.02)

Cada PC pode ter um modo **fora de casa**: *Router* ou *Home Assistant* (no ecrã de edição, secção "Fora de casa").

**Como a app escolhe:** se estiveres no Wi-Fi de casa, envia em casa; senão, usa o modo remoto. "Estar em casa" é decidido assim:
1. se configuraste o nome do Wi-Fi de casa (Definições) **e** o Android o deixar ler, compara o nome;
2. senão, vê se o IP do PC (ou o broadcast manual) está na mesma sub-rede do telemóvel.

Nota: desde o Android 8.1, o nome do Wi-Fi só é visível a apps com permissão de localização, que esta app não pede. Por isso, na prática, o critério usado é quase sempre a sub-rede; põe o IP do PC no campo "IP ou nome do PC".

No cartão, o rótulo **Modo** força o comportamento: automático → sempre em casa → sempre fora.

### Modo Home Assistant (recomendado)

O telemóvel chama um **webhook** do Home Assistant e é o HA que envia o pacote dentro de casa. Funciona com qualquer router.

1. Ativa a integração **Wake on LAN**. Nas versões recentes, adiciona-a em *Definições → Dispositivos e serviços*; nas antigas, junta `wake_on_lan:` ao `configuration.yaml` e reinicia.
2. Cria a automação (*Definições → Automações → ⋮ → Editar em YAML*):

```yaml
alias: Acordar PC do escritório (Wake My PC)
description: Chamado pela app Wake My PC
triggers:
  - trigger: webhook
    webhook_id: acordar_pc_escritorio   # usa um nome difícil de adivinhar
    allowed_methods:
      - POST
    local_only: false                   # obrigatório para funcionar fora de casa
actions:
  - action: wake_on_lan.send_magic_packet
    data:
      mac: "AA:BB:CC:DD:EE:FF"
      broadcast_address: 192.168.1.255
      broadcast_port: 9
mode: single
```

Em versões do HA anteriores a 2024.10, usa `trigger:`/`platform: webhook` e `action:`/`service:` em vez de `triggers:`/`trigger:` e `actions:`/`action:`.

3. O URL é `https://<o-teu-endereço-do-HA>/api/webhook/acordar_pc_escritorio`. Por exemplo, com Nabu Casa fica `https://xxxx.ui.nabu.casa/api/webhook/…`; com DuckDNS fica `https://micka.duckdns.org:8123/api/webhook/…`.
4. Na app: edita o PC → Fora de casa → **Home Assistant** → cola o URL. Fica guardado **cifrado** (AES-GCM com chave no Android Keystore) e nunca vai para logs. Só tem de ser `https://`.

O `webhook_id` funciona como uma password: quem o souber consegue acordar o PC. Usa um nome longo e aleatório.

### Modo router

A app envia o pacote para o teu **IP público ou DDNS**, numa porta UDP que o router reencaminha para dentro de casa.

1. **DDNS:** cria um nome gratuito (ex.: `micka.duckdns.org` no DuckDNS) e configura o router, ou o Home Assistant/um PC, para o manter atualizado.
2. **Router Vodafone** (ex.: Vodafone Power Station): entra em `http://192.168.1.1` → *Definições avançadas* / *Internet* → **Port Mapping** (reencaminhamento de portas). Cria uma regra UDP: porta externa (ex.: `9`, ou outra como `40009`) → IP interno `192.168.1.255` (broadcast), porta `9`.
3. Na app: edita o PC → Fora de casa → **Router** → DDNS e porta externa.

**Limites:**
- A maioria dos routers (incluindo vários da Vodafone) **não aceita o broadcast** como destino.
- Se reencaminhares para o IP do PC, só funciona pouco tempo depois de o desligares, enquanto o router se "lembra" do MAC (tabela ARP).
- Alguns operadores usam CG-NAT e aí nenhum reencaminhamento funciona.

Em qualquer destes casos, usa o **modo Home Assistant**.

## Importar / exportar

Em *⋮ → Definições e cópias*:
- **Exportar** guarda um ficheiro `wakemypc-pcs.json`;
- **Partilhar** envia esse JSON por outra app;
- **Importar** lê um ficheiro.

Os URLs dos webhooks só vão no ficheiro se marcares a opção, e nesse caso ficam em texto simples. Ao importar, os PCs com o mesmo `id` são atualizados e os novos juntam-se no fim.

## Tema

Claro/escuro automático. Por defeito usa as cores do sistema (Material You, Android 12+). Nas Definições podes trocar para o azul da app `#2563EB`.

## Preparar o PC (Windows)

> **Lenovo / atalho:** o `pc-agent/Preparar-PC.cmd` faz automaticamente os passos 2, 3 e 5 (e instala o agente de suspensão). Só a BIOS fica à mão: vê [pc-agent/README.md](pc-agent/README.md).


1. **BIOS/UEFI**
   - Ativar *Wake on LAN* / *Power On by PCI-E* / *Resume by LAN* (o nome muda com a marca).
   - Desativar *ErP* / *EuP* / *Deep Sleep*, que cortam a energia à placa de rede.
2. **Windows → Gestor de Dispositivos → Adaptadores de rede → (a tua placa) → Propriedades**
   - Separador **Gestão de energia**: marcar "Permitir que este dispositivo ative o computador" e "Só permitir que um pacote mágico ative o computador".
   - Separador **Avançadas**: "Wake on Magic Packet" = **Ativado** (se existir, também "Wake on pattern match").
3. **Desativar o "Arranque rápido"**: Painel de Controlo → Opções de energia → "Escolher o que fazem os botões de energia" → "Alterar definições que não estão disponíveis" → desmarcar **"Ativar arranque rápido"**. Com ele ligado, o WoL costuma falhar a partir do encerramento.
4. Usa ligação **por cabo**: o WoL por Wi-Fi raramente funciona.
5. **Descobrir o MAC:** na Linha de Comandos, `ipconfig /all` ("Endereço Físico" da placa com cabo) ou `getmac /v`.
   **Reservar o IP** no router (DHCP estático / "reserva de endereço") para o PC ter sempre o mesmo IP: é esse IP que pões em "IP ou nome do PC".
6. **Testar:** encerra o PC, espera uns segundos, toca em **Acordar** na app e confirma que liga.

## Assinar o APK de release (keystore + Secrets)

Faz isto uma vez, num PC com Java instalado (o `keytool` vem com o JDK):

```bash
keytool -genkeypair -v -keystore wakemypc.jks -alias wakemypc -keyalg RSA -keysize 2048 -validity 10000
```

Guarda o ficheiro `wakemypc.jks` e as passwords num sítio seguro: sem eles não consegues atualizar a app por cima da versão instalada. Depois converte a keystore para Base64.

No Linux ou macOS:

```bash
base64 -w0 wakemypc.jks > wakemypc.b64
```

No Windows (PowerShell):

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("wakemypc.jks")) | Out-File wakemypc.b64 -NoNewline
```

No GitHub: **Settings → Secrets and variables → Actions → New repository secret**, e cria:

| Secret | Valor |
|---|---|
| `KEYSTORE_BASE64` | conteúdo de `wakemypc.b64` |
| `KEYSTORE_PASSWORD` | password da keystore |
| `KEY_ALIAS` | `wakemypc` |
| `KEY_PASSWORD` | password da chave (a mesma, se não escolheste outra) |

A partir daí, cada build gera também `WakeMyPC-vX.apk` assinado e minificado (R8).
Nota: o APK de debug e o de release têm `applicationId` diferentes, por isso ficam as duas apps instaladas lado a lado.

## Estrutura

```
pc-agent/                    # lado do Windows: Preparar-PC.cmd, agente, desinstalar
app/src/main/java/pt/micka/wakemypc/
├── MainActivity.kt          # única Activity: lista ↔ edição
├── data/
│   ├── Pc.kt                # modelo do PC + emojis/cores
│   ├── PcRepository.kt      # DataStore (JSON)
│   ├── Settings.kt          # definições (tema, Wi-Fi de casa)
│   ├── SecretStore.kt       # URLs dos webhooks cifrados (Android Keystore)
│   └── Backup.kt            # formato de importação/exportação
├── widget/WakeWidget.kt     # widget Glance + ação "Acordar"
├── tile/WakeTileService.kt  # tile das Definições Rápidas
├── shortcuts/Shortcuts.kt   # atalhos da app (pressão longa no ícone)
├── wol/
│   ├── MacAddress.kt        # validação/normalização do MAC
│   ├── MagicPacket.kt       # montagem do pacote
│   ├── Ipv4.kt              # máscaras e broadcast
│   ├── LocalNetwork.kt      # rede Wi-Fi/cabo atual
│   ├── Waker.kt             # escolhe casa/router/HA e envia (partilhado por todos)
│   ├── Home.kt              # "estou em casa?" (SSID ou sub-rede)
│   ├── WolSender.kt         # envio UDP
│   ├── Sleeper.kt           # pedido de suspensão (agente ou HA)
│   ├── SleepProtocol.kt     # protocolo assinado do agente
│   ├── Webhook.kt           # chamadas ao Home Assistant
│   └── StatusChecker.kt     # ligado/desligado (TCP + ping)
└── ui/
    ├── MainViewModel.kt
    ├── PcListScreen.kt
    ├── PcEditScreen.kt
    ├── SettingsScreen.kt    # tema, Wi-Fi de casa, importar/exportar
    ├── HelpScreen.kt        # guia do PC e fora de casa
    └── theme/Theme.kt
```

Testes unitários em `app/src/test` (pacote, MAC, broadcast, formato de exportação e protocolo do agente): `./gradlew testDebugUnitTest`.
