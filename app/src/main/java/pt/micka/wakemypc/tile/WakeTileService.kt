package pt.micka.wakemypc.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import pt.micka.wakemypc.MainActivity
import pt.micka.wakemypc.data.Pc
import pt.micka.wakemypc.data.PcRepository
import pt.micka.wakemypc.data.defaultPc
import pt.micka.wakemypc.data.sentMessage
import pt.micka.wakemypc.wol.WakeResult
import pt.micka.wakemypc.wol.Waker

/** Tile nas Definições Rápidas: acorda o PC predefinido (primeiro favorito, ou primeiro da lista). */
class WakeTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var pc: Pc? = null

    override fun onStartListening() {
        super.onStartListening()
        scope.launch {
            pc = PcRepository(applicationContext).pcs.first().defaultPc()
            atualizar(null)
        }
    }

    override fun onClick() {
        super.onClick()
        val alvo = pc
        if (alvo == null) {
            abrirApp()
            return
        }
        scope.launch {
            atualizar("A enviar…")
            when (val r = Waker.send(applicationContext, alvo)) {
                WakeResult.Sent -> {
                    atualizar("Enviado ✓")
                    Toast.makeText(applicationContext, alvo.sentMessage(), Toast.LENGTH_SHORT).show()
                }
                is WakeResult.Error -> {
                    atualizar("Erro")
                    Toast.makeText(applicationContext, r.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun atualizar(subtitulo: String?) {
        val tile = qsTile ?: return
        val alvo = pc
        tile.label = alvo?.name?.ifBlank { null } ?: "Acordar PC"
        tile.state = if (alvo == null) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitulo ?: if (alvo == null) "Sem PCs" else "Acordar"
        }
        tile.updateTile()
    }

    private fun abrirApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
