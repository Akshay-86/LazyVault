package com.akshay.lazyvault.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM;

    companion object {
        fun fromName(name: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SYSTEM
    }
}

@Immutable
data class LazyVaultThemeState(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val seedPreset: ThemePreset = ThemePreset.IRIS,
    val dynamicColor: Boolean = false,
    val customSeedHex: String? = null,
    val chroma: Float = DefaultChromaScale,
) {
    val activeSeedHex: String
        get() = customSeedHex?.takeIf(::isValidHexColor)?.let(::normalizeHex) ?: seedPreset.hex
}

val LocalThemeState = staticCompositionLocalOf { LazyVaultThemeState() }

val MaterialTheme.extendedColors: ExtendedColors
    @Composable
    @ReadOnlyComposable
    get() = LocalExtendedColors.current

/**
 * SharedPreferences persistence helper for LazyVault theme customization.
 */
object LazyVaultThemePrefs {
    private const val PREFS_NAME = "lazyvault_theme"
    private const val KEY_MODE = "theme_mode"
    private const val KEY_PRESET = "theme_preset"
    private const val KEY_DYNAMIC_COLOR = "theme_dynamic_color"
    private const val KEY_CUSTOM_SEED = "theme_custom_seed"
    private const val KEY_CHROMA = "theme_chroma"

    fun load(context: Context): LazyVaultThemeState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val mode = ThemeMode.fromName(prefs.getString(KEY_MODE, ThemeMode.SYSTEM.name))
        val preset = ThemePreset.fromId(prefs.getString(KEY_PRESET, ThemePreset.IRIS.id))
        val dynamic = prefs.getBoolean(KEY_DYNAMIC_COLOR, false)
        val customSeed = prefs.getString(KEY_CUSTOM_SEED, null)?.takeIf(::isValidHexColor)?.let(::normalizeHex)
        val chroma = prefs.getFloat(KEY_CHROMA, DefaultChromaScale).coerceIn(0.6f, 1.4f)
        return LazyVaultThemeState(
            mode = mode,
            seedPreset = preset,
            dynamicColor = dynamic,
            customSeedHex = customSeed,
            chroma = chroma,
        )
    }

    fun save(context: Context, state: LazyVaultThemeState) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_MODE, state.mode.name)
            .putString(KEY_PRESET, state.seedPreset.id)
            .putBoolean(KEY_DYNAMIC_COLOR, state.dynamicColor)
            .apply {
                if (state.customSeedHex != null && isValidHexColor(state.customSeedHex)) {
                    putString(KEY_CUSTOM_SEED, normalizeHex(state.customSeedHex))
                } else {
                    remove(KEY_CUSTOM_SEED)
                }
            }
            .putFloat(KEY_CHROMA, state.chroma.coerceIn(0.6f, 1.4f))
            .apply()
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Pure Material 3 Expressive (M3E) theme wrapper for LazyVault.
 * Supports Light/Dark/System, curated Iris Indigo & expressive seed presets,
 * custom hex seeds, Android 12+ Dynamic Color, semantic extended tonal colors,
 * and automatic edge-to-edge system bar icon luminance.
 */
@Composable
fun LazyVaultTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    seedPreset: ThemePreset = ThemePreset.IRIS,
    dynamicColor: Boolean = false,
    customSeedHex: String? = null,
    chroma: Float = DefaultChromaScale,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val systemDark = isSystemInDarkTheme()
    val isDark = when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }

    val effectiveSeed = customSeedHex?.takeIf(::isValidHexColor)?.let(::normalizeHex) ?: seedPreset.hex
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        generateM3ColorScheme(seedHex = effectiveSeed, isDark = isDark, chromaScale = chroma)
    }

    val extendedColors = generateExtendedColors(
        isDark = isDark,
        seedHex = effectiveSeed,
        chromaScale = chroma,
    )

    val themeState = LazyVaultThemeState(
        mode = mode,
        seedPreset = seedPreset,
        dynamicColor = dynamicColor,
        customSeedHex = customSeedHex,
        chroma = chroma,
    )

    if (!view.isInEditMode) {
        SideEffect {
            val window = context.findActivity()?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(
        LocalExtendedColors provides extendedColors,
        LocalThemeState provides themeState,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LazyVaultTypography,
            shapes = LazyVaultShapes,
            content = content,
        )
    }
}
