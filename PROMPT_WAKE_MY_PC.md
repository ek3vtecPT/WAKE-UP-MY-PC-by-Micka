# Prompt — WAKE MY PC by Micka (app Android, Wake-on-LAN)

> Para colar no Claude Code com o repositório `https://github.com/ek3vtecPT/WAKE-MY-PC-by-Micka` aberto (está vazio; começa do zero).
> Língua: **português de Portugal** na interface, nos comentários e no README.

---

## 1. Objetivo

Uma app Android **pequena, rápida e bonita** para acordar os meus PCs por **Wake-on-LAN (WoL)**:
- acordar com **um toque**;
- ver se o PC já está ligado;
- funcionar **em casa (Wi-Fi)** e, opcionalmente, **fora de casa**.

## 2. Tecnologia

- **Kotlin + Jetpack Compose (Material 3)**, uma só `Activity`, arquitetura simples (ViewModel + repositório).
- minSdk 26, targetSdk/compileSdk atuais, Gradle com **version catalog** (`libs.versions.toml`).
- Persistência com **DataStore** (Preferences ou Proto). Sem base de dados, que não é preciso.
- Rede com **`DatagramSocket` / coroutines (`Dispatchers.IO`)**, sem bibliotecas externas para o WoL.
- Permissões mínimas: `INTERNET`, `ACCESS_NETWORK_STATE` e `ACCESS_WIFI_STATE` (para calcular o broadcast da rede). Nada de localização.
- **Compilação por GitHub Actions**, como nos meus outros projetos: não tenho Android Studio sempre à mão.
  - Workflow `.github/workflows/build.yml` que gera o **APK** em cada push para `main` e o anexa como artefacto.
  - Com uma tag `v*`, cria uma Release com o APK.
  - O APK de release é assinado com uma keystore guardada nos **Secrets** do repositório (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`). Explica-me como criar a keystore e os secrets.
  - Sem secrets, gera um APK de debug na mesma.
- `applicationId`: `pt.micka.wakemypc`. A versão (`versionName` / `versionCode`) sobe a cada entrega: 1.0, 1.01, 1.02…

## 3. Funcionalidades

### 3.1 Lista de PCs
- Ecrã principal com cartões, um por PC: nome, ícone/cor escolhidos por mim, estado (🟢 ligado / ⚪ desligado / 🔄 a acordar…) e um botão grande **"Acordar"**.
- Adicionar, editar, duplicar e apagar PCs, com confirmação ao apagar. Reordenar arrastando.
- Campos de cada PC:
  - **Nome**
  - **Endereço MAC**, aceitando `AA:BB:CC:DD:EE:FF`, `AA-BB-…` ou `AABBCC…`, com validação e normalização
  - **Endereço de broadcast**: automático pela rede Wi-Fi atual, ou manual (ex.: `192.168.1.255`)
  - **Porta UDP**: 9 por defeito, ou 7
  - **IP ou nome do PC na rede local**, para verificar se está ligado
  - **SecureOn password** opcional (6 bytes), raramente usada
  - Opções "fora de casa" (secção 3.4)

### 3.2 Acordar
- Envia o **magic packet** correto: 6 × `0xFF` seguidos de 16 × o MAC, mais os 6 bytes do SecureOn se existirem. Para ser mais fiável:
  - envia **3 a 5 vezes** com um pequeno intervalo;
  - envia para o broadcast da sub-rede **e** para `255.255.255.255`;
  - envia nas portas 9 **e** 7, se eu ativar essa opção.
- Depois de enviar, verifica o PC a cada 2–3 s durante até ~90 s e mostra o progresso. Quando ele responder: "✅ PC ligado em 23 s", com vibração curta.
- Mensagens de erro claras em português, por exemplo:
  - sem Wi-Fi;
  - MAC inválido;
  - "pacote enviado mas o PC não respondeu — verifica o WoL na BIOS/Windows".

### 3.3 Estado do PC (ligado/desligado)
- Verifica por **ligação TCP rápida** a portas habituais do Windows (3389 RDP, 445 SMB, 135) com timeout curto. O ICMP/ping costuma estar bloqueado no Android/Windows; usa-o só como alternativa.
- Atualiza ao abrir a app e ao puxar a lista para baixo (pull-to-refresh). **Sem** verificações em segundo plano permanentes, para não gastar bateria.

### 3.4 Fora de casa (opcional, por PC)
- **Modo router:** envia o magic packet para o **IP público ou DDNS** (ex.: `micka.duckdns.org`) e para uma porta UDP reencaminhada no router para o broadcast da rede.
  - A app só envia. No README explica o que configurar no router (Vodafone) e os limites: muitos routers não deixam reencaminhar para o broadcast; nesse caso, usa-se o modo Home Assistant.
- **Modo Home Assistant:** tenho um Home Assistant em casa. A app chama um **webhook** do HA (URL configurável, ex.: `https://…/api/webhook/acordar_pc_escritorio`) e o HA envia o WoL dentro da rede, com a integração `wake_on_lan`.
  - No README dá-me o YAML da automação do HA (webhook → `wake_on_lan.send_magic_packet`).
  - A app guarda o URL do webhook **cifrado** (Android Keystore / EncryptedSharedPreferences ou equivalente moderno). Nunca o escreve em logs.
- A app escolhe sozinha: se estiver no Wi-Fi de casa (SSID configurável **ou** sub-rede igual), usa o modo local; senão, usa o modo remoto escolhido. Também se pode forçar o modo no próprio cartão.

### 3.5 Atalhos rápidos
- **Widget** no ecrã principal (Glance) com botões para os PCs favoritos.
- **Tile nas Definições Rápidas** (Quick Settings) para o PC predefinido.
- **Atalhos da app** (pressão longa no ícone), um por PC favorito.

### 3.6 Extras pequenos
- Importar/exportar a lista de PCs em JSON (partilhar/guardar ficheiro). **Sem** o URL do webhook, ou com ele só se eu escolher.
- Tema claro/escuro automático, com cores do sistema (Material You) e alternativa com a minha cor de destaque azul `#2563EB`.
- Ecrã "Ajuda" com o guia para preparar o PC (secção 4).

## 4. README e guia do PC (Windows)

No `README.md` e no ecrã Ajuda, um guia passo a passo:
1. **BIOS/UEFI:** ativar Wake on LAN / "Power On by PCI-E" / "Resume by LAN"; desativar ErP / Deep Sleep.
2. **Windows → Gestor de Dispositivos → placa de rede:**
   - Gestão de energia: "Permitir que este dispositivo ative o computador" e "Só um pacote mágico";
   - Avançadas: "Wake on Magic Packet" = Ativado.
3. **Desativar o "Arranque rápido"** (Painel de Controlo → Opções de energia), que impede o WoL a partir do encerramento.
4. Ligação **por cabo** de preferência: o WoL por Wi-Fi raramente funciona.
5. Como descobrir o MAC (`ipconfig /all` ou `getmac /v`) e reservar o IP do PC no router (DHCP estático).
6. Como testar: desligar o PC, acordar pela app e confirmar.

## 5. Qualidade

- Testes unitários para:
  - montagem do magic packet (tamanho 102 bytes, ou 108 com SecureOn, e conteúdo);
  - validação/normalização do MAC;
  - cálculo do broadcast a partir do IP e da máscara.
- Tratamento de erros sem crashes. Todo o I/O de rede fora da thread principal.
- Código limpo e comentado em português. Sem dependências desnecessárias. APK pequeno, com R8/minify na release.
- Ícone da app próprio (adaptive icon): um monitor com um símbolo de "power" e ondas de rede, nas cores da app.

## 6. Forma de trabalhar

1. Antes de programar, mostra-me: a estrutura do projeto, os ecrãs (esboço em texto) e o plano por versões, e as dúvidas que tiveres.
2. **v1.0:**
   - lista de PCs;
   - acordar em casa;
   - verificação do estado;
   - workflow do GitHub Actions a gerar o APK.
3. **v1.01:** widget, tile e atalhos.
4. **v1.02:** fora de casa (router + Home Assistant), importar/exportar, ecrã Ajuda.
5. Em cada entrega:
   - faz commit e push para `main`;
   - confirma que o build do Actions passou;
   - diz-me onde descarregar o APK e o que testar.
6. Prefiro receber ficheiros completos em vez de pequenos trechos para eu colar à mão.
