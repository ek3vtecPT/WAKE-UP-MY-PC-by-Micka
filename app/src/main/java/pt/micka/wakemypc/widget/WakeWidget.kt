package pt.micka.wakemypc.widget

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import pt.micka.wakemypc.MainActivity
import pt.micka.wakemypc.data.Pc
import pt.micka.wakemypc.data.PcRepository
import pt.micka.wakemypc.data.favoritesOrAll
import pt.micka.wakemypc.data.sentMessage
import pt.micka.wakemypc.wol.WakeResult
import pt.micka.wakemypc.wol.Waker

/** Widget do ecrã principal: um botão "Acordar" por PC favorito (ou todos, se não houver favoritos). */
class WakeWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = PcRepository(context)
        provideContent {
            val pcs by repo.pcs.collectAsState(initial = null)
            GlanceTheme {
                Conteudo(pcs)
            }
        }
    }
}

class WakeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WakeWidget()
}

@Composable
private fun Conteudo(pcs: List<Pc>?) {
    val lista = pcs.orEmpty().favoritesOrAll()
    val abrirApp = actionStartActivity<MainActivity>()

    Column(
        GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(20.dp)
            .padding(12.dp),
    ) {
        Text(
            "⚡ Wake My PC",
            modifier = GlanceModifier.fillMaxWidth().clickable(abrirApp),
            style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp, color = GlanceTheme.colors.onSurface),
        )
        Spacer(GlanceModifier.height(8.dp))
        when {
            pcs == null -> Unit
            lista.isEmpty() -> Text(
                "Adiciona PCs na app",
                modifier = GlanceModifier.clickable(abrirApp),
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp),
            )
            else -> LazyColumn {
                items(lista, itemId = { it.id.hashCode().toLong() }) { pc -> Linha(pc) }
            }
        }
    }
}

@Composable
private fun Linha(pc: Pc) {
    Row(
        GlanceModifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${pc.emoji}  ${pc.name}",
            modifier = GlanceModifier.defaultWeight(),
            maxLines = 1,
            style = TextStyle(fontSize = 14.sp, color = GlanceTheme.colors.onSurface),
        )
        Spacer(GlanceModifier.width(8.dp))
        Button(
            text = "Acordar",
            onClick = actionRunCallback<WakeCallback>(actionParametersOf(WakeCallback.PC_ID to pc.id)),
            colors = ButtonDefaults.buttonColors(
                backgroundColor = ColorProvider(Color(pc.color)),
                contentColor = ColorProvider(Color.White),
            ),
        )
    }
}

/** Corre quando se toca em "Acordar" no widget. Só envia (sem verificar), para ser instantâneo. */
class WakeCallback : ActionCallback {

    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[PC_ID] ?: return
        val pc = PcRepository(context).pcs.first().firstOrNull { it.id == id } ?: return
        val texto = when (val r = Waker.send(context, pc)) {
            WakeResult.Sent -> pc.sentMessage()
            is WakeResult.Error -> r.message
        }
        withContext(Dispatchers.Main) {
            Toast.makeText(context, texto, Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        val PC_ID = ActionParameters.Key<String>("pcId")
    }
}
