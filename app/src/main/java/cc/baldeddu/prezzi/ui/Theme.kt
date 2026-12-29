package cc.baldeddu.prezzi.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val colors = darkColorScheme(
    primary = Color(0xFFACEACA), onPrimary = Color(0xFF0F211E),
    primaryContainer = Color(0xFF1B4439), onPrimaryContainer = Color(0xFFDCF4E7),
    secondary = Color(0xFF88DFB7), onSecondary = Color(0xFF10372E),
    secondaryContainer = Color(0xFF25463D), onSecondaryContainer = Color(0xFFDCF4E7),
    background = Color(0xFF0F211E), onBackground = Color(0xFFF3F9F5),
    surface = Color(0xFF192F2B), onSurface = Color(0xFFF3F9F5),
    surfaceDim = Color(0xFF0F211E), surfaceBright = Color(0xFF315148),
    surfaceContainerLowest = Color(0xFF0F211E), surfaceContainerLow = Color(0xFF192F2B),
    surfaceContainer = Color(0xFF192F2B), surfaceContainerHigh = Color(0xFF213C35),
    surfaceContainerHighest = Color(0xFF25463D),
    surfaceVariant = Color(0xFF1F3932), onSurfaceVariant = Color(0xFFB3CBC2),
    outline = Color(0xFF87A99D), outlineVariant = Color(0xFF2E453E),
    error = Color(0xFFFFAE93), onError = Color(0xFF531E11),
    errorContainer = Color(0xFF422B24), onErrorContainer = Color(0xFFFFDBCE),
)

@Composable
fun PrezziTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, shapes = Shapes(
        small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp),
    ), content = content)
}
