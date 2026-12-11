package pt.micka.wakemypc.shortcuts

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import pt.micka.wakemypc.MainActivity
import pt.micka.wakemypc.data.Pc
import pt.micka.wakemypc.data.favoritesOrAll

/** Atalhos da app (pressão longa no ícone): um por PC favorito. Abrem a app e acordam o PC. */
object Shortcuts {

    const val ACTION_WAKE = "pt.micka.wakemypc.action.WAKE"
    const val EXTRA_PC_ID = "pc_id"

    fun update(context: Context, pcs: List<Pc>) {
        val max = ShortcutManagerCompat.getMaxShortcutCountPerActivity(context).coerceIn(1, 4)
        val atalhos = pcs.favoritesOrAll().take(max).map { pc ->
            val nome = pc.name.ifBlank { "PC" }
            ShortcutInfoCompat.Builder(context, "wake_${pc.id}")
                .setShortLabel(nome.take(25))
                .setLongLabel("Acordar $nome".take(45))
                .setIcon(IconCompat.createWithBitmap(icone(pc)))
                .setIntent(
                    Intent(context, MainActivity::class.java)
                        .setAction(ACTION_WAKE)
                        .putExtra(EXTRA_PC_ID, pc.id)
                )
                .build()
        }
        ShortcutManagerCompat.setDynamicShortcuts(context, atalhos)
    }

    /** Ícone redondo com a cor e o emoji do PC. */
    private fun icone(pc: Pc): Bitmap {
        val s = 192
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawCircle(s / 2f, s / 2f, s / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pc.color.toInt() })
        val texto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = s * 0.5f
            textAlign = Paint.Align.CENTER
        }
        val y = s / 2f - (texto.descent() + texto.ascent()) / 2
        c.drawText(pc.emoji, s / 2f, y, texto)
        return bmp
    }
}
