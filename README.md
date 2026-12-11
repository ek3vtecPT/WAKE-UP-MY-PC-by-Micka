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
| 1.02 | Fora de casa (router + Home Assistant), importar/exportar JSON, ecrã Ajuda, escolha de tema | por fazer |

## Descarregar o APK

1. Vai a **Actions → Build APK** e abre a execução mais recente (verde ✅).
2. Em **Artifacts**, descarrega `WakeMyPC-v1.01` (é um `.zip` com o APK).
3. Para uma versão "oficial", cria uma tag (`git tag v1.0 && git push origin v1.0`): o Actions cria uma **Release** com o APK anexado.

Sem keystore configurada é gerado o **APK de debug** (`WakeMyPC-v1.01-debug.apk`), que se instala normalmente.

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

## Preparar o PC (Windows)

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
app/src/main/java/pt/micka/wakemypc/
├── MainActivity.kt          # única Activity: lista ↔ edição
├── data/
│   ├── Pc.kt                # modelo do PC + emojis/cores
│   └── PcRepository.kt      # DataStore (JSON)
├── widget/WakeWidget.kt     # widget Glance + ação "Acordar"
├── tile/WakeTileService.kt  # tile das Definições Rápidas
├── shortcuts/Shortcuts.kt   # atalhos da app (pressão longa no ícone)
├── wol/
│   ├── MacAddress.kt        # validação/normalização do MAC
│   ├── MagicPacket.kt       # montagem do pacote
│   ├── Ipv4.kt              # máscaras e broadcast
│   ├── LocalNetwork.kt      # rede Wi-Fi/cabo atual
│   ├── Waker.kt             # valida o PC e envia (partilhado por todos)
│   ├── WolSender.kt         # envio UDP
│   └── StatusChecker.kt     # ligado/desligado (TCP + ping)
└── ui/
    ├── MainViewModel.kt
    ├── PcListScreen.kt
    ├── PcEditScreen.kt
    └── theme/Theme.kt
```

Testes unitários em `app/src/test` (pacote, MAC e broadcast): `./gradlew testDebugUnitTest`.
