package pt.micka.wakemypc.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/** A minha cor de destaque. */
val AzulMicka = Color(0xFF2563EB)

private val Claro = lightColorScheme(
    primary = AzulMicka,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBE6FF),
    onPrimaryContainer = Color(0xFF001A43),
    secondary = Color(0xFF555F71),
    secondaryContainer = Color(0xFFD9E3F8),
    background = Color(0xFFF8F9FF),
    surface = Color(0xFFF8F9FF),
    surfaceContainer = Color(0xFFEDEEF4),
    surfaceContainerHigh = Color(0xFFE7E8EE),
)

private val Escuro = darkColorScheme(
    primary = Color(0xFFB0C6FF),
    onPrimary = Color(0xFF002D6E),
    primaryContainer = Color(0xFF1D4ED8),
    onPrimaryContainer = Color(0xFFDBE6FF),
    secondary = Color(0xFFBDC7DC),
    secondaryContainer = Color(0xFF3E4759),
    background = Color(0xFF10131A),
    surface = Color(0xFF10131A),
    surfaceContainer = Color(0xFF1C2027),
    surfaceContainerHigh = Color(0xFF272A31),
)

/**
 * Tema claro/escuro automático. Com Android 12+ usa as cores do sistema (Material You);
 * com [materialYou] = false (ou Android antigo) usa o azul #2563EB.
 */
@Composable
fun WakeMyPcTheme(
    dark: Boolean = isSystemInDarkTheme(),
    materialYou: Boolean = true,
    content: @Composable () -> Unit,
) {
    val esquema = when {
        materialYou && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        dark -> Escuro
        else -> Claro
    }
    MaterialTheme(colorScheme = esquema, content = content)
}
