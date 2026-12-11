# Preparar o PC (Lenovo) para o Wake My PC

Esta pasta tem tudo o que é preciso do lado do Windows:

| Ficheiro | O que faz |
|---|---|
| `Preparar-PC.cmd` | **Duplo clique aqui.** Pede permissões de administrador e corre o `Preparar-PC.ps1`. |
| `Preparar-PC.ps1` | Configura o Wake-on-LAN no Windows, instala o agente e mostra os dados para a app. |
| `WakeMyPC-Agent.ps1` | O agente: recebe da app o pedido de **suspensão** (rede local, porta TCP 47999). |
| `Desinstalar-Agente.cmd` | Remove o agente (tarefa, firewall e chave). |

## Passo a passo

1. No PC, descarrega o repositório (no GitHub: **Code → Download ZIP**) e extrai-o.
2. Abre a pasta `pc-agent` e faz **duplo clique em `Preparar-PC.cmd`**. Aceita o aviso do Windows (UAC).
3. O script faz sozinho:
   - **placa de rede com cabo:** ativa *Wake on Magic Packet* (também a partir de desligado/hibernação), "permitir que este dispositivo ative o computador" e "só o pacote mágico", e desliga *Energy Efficient Ethernet*, *Green Ethernet* e outras poupanças que estragam o WoL (Intel e Realtek, as placas dos Lenovo);
   - desativa o **Arranque rápido**;
   - deteta se o PC tem suspensão clássica (S3) ou **Modern Standby** e escolhe a ação do botão "Suspender" (ver abaixo);
   - instala o **agente** (tarefa agendada no arranque, conta SYSTEM, funciona mesmo sem iniciar sessão), cria uma **chave** aleatória e abre a firewall **só para a rede local** (porta do agente + ping);
   - se a rede de casa estiver como "Pública", pergunta se a pode passar a "Privada".
4. No fim aparecem os dados a pôr na app:

   ```
   Endereço MAC ......... AA:BB:CC:DD:EE:FF
   IP do PC ............. 192.168.1.50
   Suspender o PC ....... Agente no PC
   Chave do agente ...... K7QM-XP3D-...
   Porta TCP do agente .. 47999
   ```

5. Na app: **editar o PC** → preenche estes campos → em "Suspender o PC" escolhe **Agente no PC** → cola a chave.
6. No router, **reserva o IP** do PC (DHCP estático), para não mudar.
7. Faz a **BIOS** (abaixo), que é a única parte que não dá para fazer a partir do Windows.

Para voltar a correr com outra chave: `Preparar-PC.ps1 -NovaChave`. Para forçar a ação: `-Acao sleep` ou `-Acao hibernate`.

## BIOS/UEFI nos Lenovo

Reinicia e carrega em **F1** (ThinkPad, ThinkCentre, ThinkStation) ou **F2** (IdeaPad, Legion, Yoga). Em alguns modelos é preciso carregar em **Enter** no arranque e depois em F1/F2.

| Gama | Onde |
|---|---|
| **ThinkPad** | *Config → Network → Wake On LAN* = **AC Only** (ou *AC and Battery*). Com dock: *Wake On LAN from Dock* = **On**. |
| **ThinkCentre / ThinkStation** | *Power → Automatic Power On → Wake on LAN* = **Primary** (ou *Automatic*). *Power → Enhanced Power Saving Mode* (ErP) = **Disabled**. |
| **IdeaPad / Legion / Yoga** | Procura *Wake on LAN* em *Configuration*. Muitos modelos de consumo **não têm** esta opção; se não existir, o WoL a partir de desligado não funciona, só a partir de suspensão/hibernação (quando funciona). |

Notas para portáteis:
- O WoL normalmente só funciona **ligado à corrente** e com o **cabo de rede** (ou um dock/adaptador USB-C com *MAC address pass-through* ativo na BIOS).
- Com a tampa fechada alguns modelos cortam a energia à placa. Testa com a tampa aberta primeiro.

## Suspender vs. hibernar (Modern Standby)

- **PCs com suspensão clássica (S3)**, a maioria dos ThinkCentre e portáteis mais antigos: o botão **suspende**. Acordar é quase instantâneo.
- **PCs com "Modern Standby" (S0)**, a maioria dos portáteis Lenovo recentes: o Windows não deixa suspender por comando e o WoL a partir dessa suspensão é pouco fiável. Por isso o botão **hiberna**: gasta 0 W, guarda tudo o que está aberto e acorda por Wake-on-LAN com cabo (demora mais uns segundos a voltar).

O script deteta isto sozinho e diz qual escolheu.

## Segurança

- O agente só aceita pedidos **assinados com a chave** (HMAC-SHA256). A chave nunca passa pela rede.
- Cada pedido tem a hora e um número único: um pedido antigo não pode ser repetido (o relógio do telemóvel e do PC têm de estar certos, ±5 min).
- A firewall só deixa entrar ligações da **rede local**, em redes Privadas/Domínio.
- A chave fica em `C:\ProgramData\WakeMyPC\config.json`, legível apenas por SYSTEM e Administradores.
- Registo do agente: `C:\ProgramData\WakeMyPC\agente.log` (sem a chave).

## Problemas

| Sintoma | O que ver |
|---|---|
| "O agente não respondeu" | O PC está ligado? A rede está como Privada? Corre outra vez o `Preparar-PC.cmd`. |
| "a chave está errada" | Copia de novo a chave para a app (hífenes e maiúsculas não importam). |
| "o relógio … não coincide" | Acerta a hora no PC e no telemóvel (automática). |
| O PC suspende mas não acorda | BIOS (acima), cabo de rede, ligado à corrente. Experimenta `-Acao hibernate`. |
