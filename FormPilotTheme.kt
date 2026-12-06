package ug.formpilot.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val FormPilotColors = lightColorScheme(
    primary = Color(0xFF155EEF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEFF6FF),
    onPrimaryContainer = Color(0xFF14213D),
    secondary = Color(0xFF2563EB),
    onSecondary = Color.White,
    background = Color(0xFFFAFCFF),
    onBackground = Color(0xFF14213D),
    surface = Color.White,
    onSurface = Color(0xFF14213D),
    surfaceVariant = Color(0xFFF5F9FF),
    onSurfaceVariant = Color(0xFF64748B),
    outline = Color(0xFFDCE7F5),
    error = Color(0xFF2563EB),
    onError = Color.White
)

@Composable
fun FormPilotTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FormPilotColors,
        content = content
    )
}
