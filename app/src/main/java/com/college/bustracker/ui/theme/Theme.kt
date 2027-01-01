package com.college.bustracker.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class FleetXColorPalette(
    val isDark: Boolean,
    val primary: Color,
    val onPrimary: Color,
    val primaryTint: Color,
    val onPrimaryTint: Color,
    val graphite: Color,
    val onGraphite: Color,
    val surface: Color,
    val onSurface: Color,
    val surfaceCard: Color,
    val onSurfaceCard: Color,
    val surfaceSubtle: Color,
    val onSurfaceSubtle: Color,
    val outline: Color,
    val outlineStrong: Color,
    val textMuted: Color,
    val textSubtle: Color,
    val success: Color,
    val onSuccess: Color,
    val successTint: Color,
    val onSuccessTint: Color,
    val warning: Color,
    val onWarning: Color,
    val warningTint: Color,
    val onWarningTint: Color,
    val error: Color,
    val onError: Color,
    val errorTint: Color,
    val onErrorTint: Color
)

val LightFleetXColors = FleetXColorPalette(
    isDark = false,
    primary = SwissPrimary,
    onPrimary = Color.White,
    primaryTint = SwissPrimaryTint,
    onPrimaryTint = SwissPrimaryDark,
    graphite = SwissGraphite,
    onGraphite = Color.White,
    surface = SwissSurface,
    onSurface = SwissTextPrimary,
    surfaceCard = SwissSurfaceCard,
    onSurfaceCard = SwissTextPrimary,
    surfaceSubtle = SwissSurfaceSubtle,
    onSurfaceSubtle = Color(0xFF23304D),
    outline = SwissOutline,
    outlineStrong = SwissOutlineStrong,
    textMuted = SwissTextMuted,
    textSubtle = SwissTextSubtle,
    success = SwissSuccess,
    onSuccess = Color.White,
    successTint = SwissSuccessTint,
    onSuccessTint = SwissOnSuccessTint,
    warning = SwissWarning,
    onWarning = Color.White,
    warningTint = SwissWarningTint,
    onWarningTint = SwissOnWarningTint,
    error = SwissError,
    onError = Color.White,
    errorTint = SwissErrorTint,
    onErrorTint = SwissOnErrorTint
)

val DarkFleetXColors = FleetXColorPalette(
    isDark = true,
    primary = SwissDarkPrimary,
    onPrimary = Color.White,
    primaryTint = SwissDarkPrimaryTint,
    onPrimaryTint = SwissDarkOnPrimaryTint,
    graphite = SwissDarkGraphite,
    onGraphite = SwissDarkTextPrimary,
    surface = SwissDarkSurface,
    onSurface = SwissDarkTextPrimary,
    surfaceCard = SwissDarkSurfaceCard,
    onSurfaceCard = SwissDarkTextPrimary,
    surfaceSubtle = SwissDarkSurfaceSubtle,
    onSurfaceSubtle = Color(0xFFCBD5E1),
    outline = SwissDarkOutline,
    outlineStrong = SwissDarkOutlineStrong,
    textMuted = SwissDarkTextMuted,
    textSubtle = SwissDarkTextMuted,
    success = SwissSuccess,
    onSuccess = Color.White,
    successTint = SwissDarkSuccessTint,
    onSuccessTint = SwissDarkOnSuccessTint,
    warning = SwissWarning,
    onWarning = Color.White,
    warningTint = SwissDarkWarningTint,
    onWarningTint = SwissDarkOnWarningTint,
    error = SwissError,
    onError = Color.White,
    errorTint = SwissDarkErrorTint,
    onErrorTint = SwissDarkOnErrorTint
)

val LocalFleetXColors = staticCompositionLocalOf { LightFleetXColors }
val LocalLiquidGlassEnabled = staticCompositionLocalOf { true }

object FleetXTheme {
    val colors: FleetXColorPalette
        @Composable
        get() = LocalFleetXColors.current

    val liquidGlassEnabled: Boolean
        @Composable
        get() = LocalLiquidGlassEnabled.current
}

/**
 * Persists and broadcasts user theme preference: null = follow system, true = dark, false = light.
 */
object FleetXThemeController {
    private const val PREF_NAME = "fleetx_theme_prefs"
    private const val KEY_OVERRIDE_DARK = "override_dark_mode" // -1 system, 0 light, 1 dark

    private val _darkOverride = MutableStateFlow<Boolean?>(null)
    val darkOverride: StateFlow<Boolean?> = _darkOverride.asStateFlow()

    private val _liquidGlassEnabled = MutableStateFlow(true)
    val liquidGlassEnabled: StateFlow<Boolean> = _liquidGlassEnabled.asStateFlow()

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        _darkOverride.value = when (prefs.getInt(KEY_OVERRIDE_DARK, -1)) {
            0 -> false
            1 -> true
            else -> null
        }
        _liquidGlassEnabled.value = com.college.bustracker.data.repository.StudentPreferences.isLiquidGlassEnabled(context)
    }

    fun setLiquidGlass(context: Context, enabled: Boolean) {
        _liquidGlassEnabled.value = enabled
        com.college.bustracker.data.repository.StudentPreferences.setLiquidGlassEnabled(context, enabled)
    }

    fun toggleLiquidGlass(context: Context) {
        setLiquidGlass(context, !_liquidGlassEnabled.value)
    }

    fun toggle(context: Context, currentlyDark: Boolean) {
        val next = !currentlyDark
        _darkOverride.value = next
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_OVERRIDE_DARK, if (next) 1 else 0)
            .apply()
    }
}

private val LightColorScheme = lightColorScheme(
    primary = SwissPrimary,
    onPrimary = Color.White,
    primaryContainer = SwissPrimaryTint,
    onPrimaryContainer = SwissPrimaryDark,
    secondary = SwissGraphite,
    onSecondary = Color.White,
    background = SwissSurface,
    onBackground = SwissTextPrimary,
    surface = SwissSurface,
    onSurface = SwissTextPrimary,
    surfaceVariant = SwissSurfaceSubtle,
    onSurfaceVariant = SwissTextMuted,
    surfaceContainerLowest = SwissSurfaceCard,
    surfaceContainerLow = SwissSurface,
    surfaceContainer = SwissSurfaceCard,
    outline = SwissOutline,
    outlineVariant = SwissOutlineStrong,
    error = SwissError,
    onError = Color.White,
    errorContainer = SwissErrorTint,
    onErrorContainer = SwissOnErrorTint
)

private val DarkColorScheme = darkColorScheme(
    primary = SwissDarkPrimary,
    onPrimary = Color.White,
    primaryContainer = SwissDarkPrimaryTint,
    onPrimaryContainer = SwissDarkOnPrimaryTint,
    secondary = SwissDarkGraphite,
    onSecondary = SwissDarkTextPrimary,
    background = SwissDarkSurface,
    onBackground = SwissDarkTextPrimary,
    surface = SwissDarkSurface,
    onSurface = SwissDarkTextPrimary,
    surfaceVariant = SwissDarkSurfaceSubtle,
    onSurfaceVariant = SwissDarkTextMuted,
    surfaceContainerLowest = SwissDarkSurfaceCard,
    surfaceContainerLow = SwissDarkSurface,
    surfaceContainer = SwissDarkSurfaceCard,
    outline = SwissDarkOutline,
    outlineVariant = SwissDarkOutlineStrong,
    error = SwissError,
    onError = Color.White,
    errorContainer = SwissDarkErrorTint,
    onErrorContainer = SwissDarkOnErrorTint
)

@Composable
fun CollegeBusTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    liquidGlassEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkFleetXColors else LightFleetXColors
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(
        LocalFleetXColors provides palette,
        LocalLiquidGlassEnabled provides liquidGlassEnabled
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
