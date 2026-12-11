package pt.micka.wakemypc.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pt.micka.wakemypc.data.ForceMode
import pt.micka.wakemypc.data.Pc
import pt.micka.wakemypc.data.RemoteMode
import pt.micka.wakemypc.data.SleepMode
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PcListScreen(
    vm: MainViewModel,
    onAdd: () -> Unit,
    onEdit: (Pc) -> Unit,
    onSettings: () -> Unit,
    onHelp: () -> Unit,
) {
    val pcs by vm.pcs.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()

    val snackbar = remember { SnackbarHostState() }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(Unit) {
        vm.messages.collect { msg ->
            if (msg.vibrate) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            snackbar.showSnackbar(msg.text, withDismissAction = true)
        }
    }

    var aApagar by remember { mutableStateOf<Pc?>(null) }
    var aSuspender by remember { mutableStateOf<Pc?>(null) }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Wake My PC", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = vm::refreshAll) {
                        Icon(Icons.Default.Refresh, contentDescription = "Atualizar estado")
                    }
                    var menuTopo by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { menuTopo = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Menu")
                        }
                        DropdownMenu(expanded = menuTopo, onDismissRequest = { menuTopo = false }) {
                            DropdownMenuItem(
                                text = { Text("Definições e cópias") },
                                leadingIcon = { Icon(Icons.Default.Settings, null) },
                                onClick = { menuTopo = false; onSettings() },
                            )
                            DropdownMenuItem(
                                text = { Text("Ajuda") },
                                leadingIcon = { Icon(Icons.Default.Info, null) },
                                onClick = { menuTopo = false; onHelp() },
                            )
                        }
                    }
                },
                scrollBehavior = scroll,
            )
        },
        floatingActionButton = {
            if (!pcs.isNullOrEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = onAdd,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Adicionar PC") },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val lista = pcs
        when {
            lista == null -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                CircularProgressIndicator()
            }
            lista.isEmpty() -> EmptyState(Modifier.padding(padding), onAdd)
            else -> PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = vm::refreshAll,
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                PcList(
                    pcs = lista,
                    status = status,
                    onWake = vm::wake,
                    onSleep = { aSuspender = it },
                    onEdit = onEdit,
                    onDuplicate = { vm.duplicate(it) },
                    onDelete = { aApagar = it },
                    onToggleFavorite = { vm.toggleFavorite(it) },
                    onCycleMode = { vm.cycleForceMode(it) },
                    onReorder = { vm.reorder(it) },
                )
            }
        }
    }

    aSuspender?.let { pc ->
        AlertDialog(
            onDismissRequest = { aSuspender = null },
            title = { Text("Suspender «${pc.name}»?") },
            text = { Text("O PC vai entrar em suspensão. Trabalho não guardado fica em memória, mas guarda-o por precaução.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.sleep(pc)
                    aSuspender = null
                }) { Text("💤 Suspender") }
            },
            dismissButton = { TextButton(onClick = { aSuspender = null }) { Text("Cancelar") } },
        )
    }

    aApagar?.let { pc ->
        AlertDialog(
            onDismissRequest = { aApagar = null },
            title = { Text("Apagar «${pc.name}»?") },
            text = { Text("O PC sai da lista. Esta ação não pode ser desfeita.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(pc)
                    aApagar = null
                }) { Text("Apagar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { aApagar = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun PcList(
    pcs: List<Pc>,
    status: Map<String, PcStatus>,
    onWake: (Pc) -> Unit,
    onSleep: (Pc) -> Unit,
    onEdit: (Pc) -> Unit,
    onDuplicate: (Pc) -> Unit,
    onDelete: (Pc) -> Unit,
    onToggleFavorite: (Pc) -> Unit,
    onCycleMode: (Pc) -> Unit,
    onReorder: (List<String>) -> Unit,
) {
    // Cópia local para o arrasto ser fluido; só se grava quando se larga o cartão.
    var ordem by remember(pcs) { mutableStateOf(pcs) }
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        ordem = ordem.toMutableList().apply { add(to.index, removeAt(from.index)) }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(ordem, key = { it.id }) { pc ->
            ReorderableItem(reorderState, key = pc.id) { aArrastar ->
                PcCard(
                    pc = pc,
                    status = status[pc.id] ?: PcStatus.Unknown,
                    dragging = aArrastar,
                    onWake = { onWake(pc) },
                    onSleep = { onSleep(pc) },
                    onEdit = { onEdit(pc) },
                    onDuplicate = { onDuplicate(pc) },
                    onDelete = { onDelete(pc) },
                    onToggleFavorite = { onToggleFavorite(pc) },
                    onCycleMode = { onCycleMode(pc) },
                    dragHandle = {
                        IconButton(
                            onClick = {},
                            modifier = Modifier.draggableHandle(
                                onDragStopped = { onReorder(ordem.map { it.id }) },
                            ),
                        ) {
                            Icon(Icons.Default.Menu, contentDescription = "Arrastar para reordenar")
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun PcCard(
    pc: Pc,
    status: PcStatus,
    dragging: Boolean,
    onWake: () -> Unit,
    onSleep: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onToggleFavorite: () -> Unit,
    onCycleMode: () -> Unit,
    dragHandle: @Composable () -> Unit,
) {
    val cor = Color(pc.color)
    val aAcordar = status is PcStatus.Waking
    val ocupado = aAcordar || status is PcStatus.Sleeping
    var menu by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (dragging) Modifier.shadow(12.dp, MaterialTheme.shapes.medium) else Modifier)
            .animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(52.dp)
                        .background(cor.copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(pc.emoji, fontSize = 26.sp)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            pc.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (pc.favorite) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Default.Star,
                                contentDescription = "Favorito",
                                tint = Color(0xFFF5B301),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Text(
                        statusText(status),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (pc.remoteMode != RemoteMode.NONE) {
                        AssistChip(
                            onClick = onCycleMode,
                            label = { Text(modeText(pc), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.height(28.dp),
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Mais opções")
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Editar") },
                            leadingIcon = { Icon(Icons.Default.Edit, null) },
                            onClick = { menu = false; onEdit() },
                        )
                        DropdownMenuItem(
                            text = { Text(if (pc.favorite) "Tirar dos favoritos" else "Marcar como favorito") },
                            leadingIcon = {
                                Icon(if (pc.favorite) Icons.Default.Star else Icons.Outlined.Star, null)
                            },
                            onClick = { menu = false; onToggleFavorite() },
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicar") },
                            leadingIcon = { Icon(Icons.Default.Add, null) },
                            onClick = { menu = false; onDuplicate() },
                        )
                        DropdownMenuItem(
                            text = { Text("Apagar", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menu = false; onDelete() },
                        )
                    }
                }
                dragHandle()
            }

            Spacer(Modifier.height(14.dp))

            if (status is PcStatus.Waking) {
                LinearProgressIndicator(
                    progress = { (status.seconds / MainViewModel.WAKE_TIMEOUT_S.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = cor,
                )
                Spacer(Modifier.height(10.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onWake,
                    enabled = !ocupado,
                    modifier = Modifier.weight(1f).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = cor, contentColor = Color.White),
                ) {
                    Text(
                        if (aAcordar) "A acordar…" else "⚡ Acordar",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                if (pc.sleepMode != SleepMode.NONE) {
                    OutlinedButton(
                        onClick = onSleep,
                        enabled = !ocupado,
                        modifier = Modifier.height(52.dp),
                    ) {
                        Text(
                            if (status is PcStatus.Sleeping) "💤 …" else "💤 Suspender",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            }
        }
    }
}

private fun statusText(s: PcStatus): String = when (s) {
    PcStatus.Online -> "🟢 Ligado"
    PcStatus.Offline -> "⚪ Desligado"
    PcStatus.Checking -> "⏳ A verificar…"
    is PcStatus.Waking -> "🔄 A acordar… ${s.seconds} s"
    is PcStatus.Sleeping -> "💤 A suspender… ${s.seconds} s"
    PcStatus.Unknown -> "❔ Estado desconhecido"
    PcStatus.Away -> "🌍 Fora de casa"
}

private fun modeText(pc: Pc): String {
    val remoto = if (pc.remoteMode == RemoteMode.ROUTER) "router" else "Home Assistant"
    return when (pc.forceMode) {
        ForceMode.AUTO -> "Modo: automático"
        ForceMode.LOCAL -> "Modo: sempre em casa"
        ForceMode.REMOTE -> "Modo: sempre fora ($remoto)"
    }
}

@Composable
private fun EmptyState(modifier: Modifier, onAdd: () -> Unit) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("🖥️💤", fontSize = 56.sp)
        Spacer(Modifier.height(16.dp))
        Text("Ainda não tens PCs", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Adiciona um PC com o endereço MAC da placa de rede para o acordares com um toque.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onAdd) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Adicionar PC")
        }
    }
}
