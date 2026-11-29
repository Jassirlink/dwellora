package com.dwellora.app.core.designsystem

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dwellora.app.core.preferences.ThemeMode
import com.dwellora.app.core.preferences.UserPreferences

object DwelloraColors {
    val Forest = Color(0xFF172B26)
    val Ivory = Color(0xFFF5F2E9)
    val Sand = Color(0xFFC3A47B)
    val Sage = Color(0xFF9BAF9B)
}
object Spacing {
    val xs = 4.dp; val sm = 8.dp; val md = 16.dp; val lg = 24.dp; val xl = 32.dp; val xxl = 48.dp
}

data class MotionSettings(val reduced: Boolean = false) {
    fun <T> spring(): FiniteAnimationSpec<T> = if (reduced) snap() else spring(dampingRatio = 0.85f, stiffness = 240f)
}
val LocalMotion = staticCompositionLocalOf { MotionSettings() }
val LocalHapticsEnabled = staticCompositionLocalOf { true }

private val Light = lightColorScheme(
    primary = DwelloraColors.Forest, onPrimary = DwelloraColors.Ivory,
    primaryContainer = Color(0xFFE0E8DD), onPrimaryContainer = DwelloraColors.Forest,
    secondary = Color(0xFF715A3A), secondaryContainer = Color(0xFFEDDFC8),
    tertiary = Color(0xFF4E6856), background = DwelloraColors.Ivory, onBackground = DwelloraColors.Forest,
    surface = Color(0xFFFBF9F3), onSurface = DwelloraColors.Forest,
    surfaceVariant = Color(0xFFE9E8DE), onSurfaceVariant = Color(0xFF58645B),
    outline = Color(0xFF78847A), outlineVariant = Color(0xFFD6DBD0),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFB7CEB6), onPrimary = DwelloraColors.Forest,
    primaryContainer = Color(0xFF2B4438), onPrimaryContainer = DwelloraColors.Ivory,
    secondary = Color(0xFFE0C39C), secondaryContainer = Color(0xFF51442F),
    tertiary = DwelloraColors.Sage, background = Color(0xFF101B17), onBackground = DwelloraColors.Ivory,
    surface = Color(0xFF182720), onSurface = DwelloraColors.Ivory,
    surfaceVariant = Color(0xFF2B3830), onSurfaceVariant = Color(0xFFBAC6BA),
    outline = Color(0xFF929F93), outlineVariant = Color(0xFF3E4D42),
)
private val Type = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = 48.sp, lineHeight = 54.sp, letterSpacing = (-1.5).sp),
    displayMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = 38.sp, lineHeight = 44.sp, letterSpacing = (-1).sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = 32.sp, lineHeight = 38.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = 28.sp, lineHeight = 34.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 22.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 1.sp),
)

@Composable
fun DwelloraTheme(preferences: UserPreferences = UserPreferences(), content: @Composable () -> Unit) {
    val resolver = LocalContext.current.contentResolver
    fun readSystemReducedMotion() = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    var systemReduced by remember(resolver) { mutableStateOf(readSystemReducedMotion()) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { systemReduced = readSystemReducedMotion() }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    val dark = when (preferences.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    CompositionLocalProvider(
        LocalMotion provides MotionSettings(preferences.reduceMotion || systemReduced),
        LocalHapticsEnabled provides preferences.haptics,
        LocalAreaUnit provides preferences.areaUnit,
    ) { MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type, content = content) }
}

@Composable
fun rememberHaptic(): () -> Unit {
    val haptic = LocalHapticFeedback.current
    val enabled = LocalHapticsEnabled.current
    return remember(haptic, enabled) { { if (enabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress) } }
}
