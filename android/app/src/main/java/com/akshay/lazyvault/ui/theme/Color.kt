package com.akshay.lazyvault.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Default LazyVault Material 3 Expressive seed (Iris Indigo).
 */
const val DefaultSeedHex = "#5B4CE6"
const val DefaultChromaScale = 1.0f

/**
 * Curated expressive seed presets matching the LazyVault web application.
 */
enum class ThemePreset(
    val id: String,
    val displayName: String,
    val hex: String,
    val shape: M3OrganicShape,
    val description: String,
) {
    IRIS(
        id = "iris",
        displayName = "Iris Indigo",
        hex = "#5B4CE6",
        shape = M3OrganicShape.Clover,
        description = "Expressive blue-violet default",
    ),
    OCEAN(
        id = "ocean",
        displayName = "Ocean Teal",
        hex = "#0E7C86",
        shape = M3OrganicShape.Cookie9,
        description = "Deep marine cyan-teal",
    ),
    TERRACOTTA(
        id = "terracotta",
        displayName = "Terracotta",
        hex = "#C45138",
        shape = M3OrganicShape.Cookie7,
        description = "Warm sunlit clay",
    ),
    FOREST(
        id = "forest",
        displayName = "Forest Sage",
        hex = "#2D7A4D",
        shape = M3OrganicShape.Flower,
        description = "Botanical emerald sage",
    ),
    BERRY(
        id = "berry",
        displayName = "Electric Berry",
        hex = "#B8297A",
        shape = M3OrganicShape.Gem,
        description = "Vivid magenta-plum",
    );

    companion object {
        fun fromId(id: String?): ThemePreset =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: IRIS
    }
}

/**
 * Extended semantic tonal color roles not included in core M3 [ColorScheme].
 * Every foreground/container pair maintains WCAG AA contrast (>= 4.5:1).
 */
@Immutable
data class ExtendedColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val info: Color,
    val onInfo: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
)

// Static hand-tuned default Iris Indigo Light tokens matching tokens.css verbatim
val LazyVaultLightExtendedColors = ExtendedColors(
    success = Color(0xFF166C44),
    onSuccess = Color(0xFFFFFFFF),
    successContainer = Color(0xFFD7F4E6),
    onSuccessContainer = Color(0xFF0D452B),
    warning = Color(0xFF8E550B),
    onWarning = Color(0xFFFFFFFF),
    warningContainer = Color(0xFFFCE8CF),
    onWarningContainer = Color(0xFF543308),
    info = Color(0xFF175297),
    onInfo = Color(0xFFFFFFFF),
    infoContainer = Color(0xFFD6E7FA),
    onInfoContainer = Color(0xFF0C294B),
)

// Static hand-tuned default Iris Indigo Dark tokens matching tokens.css verbatim
val LazyVaultDarkExtendedColors = ExtendedColors(
    success = Color(0xFF8BE4BB),
    onSuccess = Color(0xFF0A3320),
    successContainer = Color(0xFF1D4E37),
    onSuccessContainer = Color(0xFFD0F5E4),
    warning = Color(0xFFF9C98B),
    onWarning = Color(0xFF402708),
    warningContainer = Color(0xFF5B3F1A),
    onWarningContainer = Color(0xFFFDEBD3),
    info = Color(0xFF98C4F6),
    onInfo = Color(0xFF0B223C),
    infoContainer = Color(0xFF1C3B5E),
    onInfoContainer = Color(0xFFD9E9FC),
)

val LocalExtendedColors = staticCompositionLocalOf<ExtendedColors> {
    LazyVaultLightExtendedColors
}

/**
 * Default Iris Indigo Light ColorScheme (tokens.css parity, WCAG AA >= 4.5:1).
 */
val LazyVaultLightColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF3221CA),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8D4FC),
    onPrimaryContainer = Color(0xFF130D4F),
    inversePrimary = Color(0xFFA79EFA),
    secondary = Color(0xFF614389),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE5DBF2),
    onSecondaryContainer = Color(0xFF2B1943),
    tertiary = Color(0xFF9D2565),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF9DAEA),
    onTertiaryContainer = Color(0xFF511033),
    background = Color(0xFFFAF9FD),
    onBackground = Color(0xFF1B1825),
    surface = Color(0xFFFAF9FD),
    onSurface = Color(0xFF1B1825),
    surfaceVariant = Color(0xFFECEAF4),
    onSurfaceVariant = Color(0xFF454257),
    surfaceTint = Color(0xFF3221CA),
    inverseSurface = Color(0xFF282636),
    inverseOnSurface = Color(0xFFF0EEF6),
    error = Color(0xFFB8281E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCDCD9),
    onErrorContainer = Color(0xFF58130E),
    outline = Color(0xFF69657B),
    outlineVariant = Color(0xFFC6C3D5),
    scrim = Color(0xFF1B1825),
    surfaceBright = Color(0xFFFAF9FD),
    surfaceDim = Color(0xFFDAD8E6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F2F9),
    surfaceContainer = Color(0xFFECEAF4),
    surfaceContainerHigh = Color(0xFFE4E2EF),
    surfaceContainerHighest = Color(0xFFDCDAEA),
)

/**
 * Default Iris Indigo Dark ColorScheme — rich obsidian-iris surfaces, ZERO flat #000000.
 */
val LazyVaultDarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFB4ACFC),
    onPrimary = Color(0xFF110C40),
    primaryContainer = Color(0xFF271F6F),
    onPrimaryContainer = Color(0xFFDCD8FD),
    inversePrimary = Color(0xFF3222C3),
    secondary = Color(0xFFC9B6E2),
    onSecondary = Color(0xFF27183A),
    secondaryContainer = Color(0xFF44315E),
    onSecondaryContainer = Color(0xFFE6DCF4),
    tertiary = Color(0xFFF2B0D3),
    onTertiary = Color(0xFF430F2B),
    tertiaryContainer = Color(0xFF662447),
    onTertiaryContainer = Color(0xFFFADBEC),
    background = Color(0xFF13111A),
    onBackground = Color(0xFFE7E6EF),
    surface = Color(0xFF13111A),
    onSurface = Color(0xFFE7E6EF),
    surfaceVariant = Color(0xFF282534),
    onSurfaceVariant = Color(0xFFC3C0D3),
    surfaceTint = Color(0xFFB4ACFC),
    inverseSurface = Color(0xFFE7E4F1),
    inverseOnSurface = Color(0xFF232131),
    error = Color(0xFFFBADA7),
    onError = Color(0xFF45100C),
    errorContainer = Color(0xFF67221D),
    onErrorContainer = Color(0xFFFDDBD9),
    outline = Color(0xFF9692AA),
    outlineVariant = Color(0xFF454257),
    scrim = Color(0xFF0D0C14),
    surfaceBright = Color(0xFF383548),
    surfaceDim = Color(0xFF13111A),
    surfaceContainerLowest = Color(0xFF0D0C14),
    surfaceContainerLow = Color(0xFF1A1823),
    surfaceContainer = Color(0xFF1F1D2A),
    surfaceContainerHigh = Color(0xFF282534),
    surfaceContainerHighest = Color(0xFF322F41),
)

// ---------------------------------------------------------------------------
// Pure Kotlin Tonal Generator (mirrors web/src/theme/theme.ts math verbatim)
// ---------------------------------------------------------------------------

private val HEX_REGEX = Regex("^#?([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$")

fun isValidHexColor(hex: String): Boolean = HEX_REGEX.matches(hex.trim())

fun normalizeHex(hex: String): String {
    val cleaned = hex.trim().removePrefix("#")
    return when {
        cleaned.length == 3 && cleaned.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' } -> {
            val r = cleaned[0]
            val g = cleaned[1]
            val b = cleaned[2]
            "#$r$r$g$g$b$b".uppercase()
        }
        cleaned.length == 6 && cleaned.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' } -> {
            "#$cleaned".uppercase()
        }
        else -> DefaultSeedHex
    }
}

private fun hexToRgb(hex: String): Triple<Int, Int, Int> {
    val norm = normalizeHex(hex).removePrefix("#")
    val num = norm.toInt(16)
    return Triple((num shr 16) and 0xFF, (num shr 8) and 0xFF, num and 0xFF)
}

private fun rgbToHsl(r: Int, g: Int, b: Int): Triple<Double, Double, Double> {
    val rn = r / 255.0
    val gn = g / 255.0
    val bn = b / 255.0
    val maxC = max(rn, max(gn, bn))
    val minC = min(rn, min(gn, bn))
    val l = (maxC + minC) / 2.0
    var h = 0.0
    var s = 0.0

    if (maxC != minC) {
        val d = maxC - minC
        s = if (l > 0.5) d / (2.0 - maxC - minC) else d / (maxC + minC)
        h = when (maxC) {
            rn -> (gn - bn) / d + if (gn < bn) 6.0 else 0.0
            gn -> (bn - rn) / d + 2.0
            else -> (rn - gn) / d + 4.0
        }
        h *= 60.0
    }
    return Triple(h, s, l)
}

private fun hslToColor(h: Double, s: Double, l: Double): Color {
    val hue = ((h % 360.0) + 360.0) % 360.0
    val sat = s.coerceIn(0.0, 1.0)
    val lig = l.coerceIn(0.0, 1.0)
    val c = (1.0 - abs(2.0 * lig - 1.0)) * sat
    val x = c * (1.0 - abs(((hue / 60.0) % 2.0) - 1.0))
    val m = lig - c / 2.0

    val (r, g, b) = when {
        hue < 60.0 -> Triple(c, x, 0.0)
        hue < 120.0 -> Triple(x, c, 0.0)
        hue < 180.0 -> Triple(0.0, c, x)
        hue < 240.0 -> Triple(0.0, x, c)
        hue < 300.0 -> Triple(x, 0.0, c)
        else -> Triple(c, 0.0, x)
    }

    return Color(
        red = ((r + m) * 255.0).roundToInt().coerceIn(0, 255),
        green = ((g + m) * 255.0).roundToInt().coerceIn(0, 255),
        blue = ((b + m) * 255.0).roundToInt().coerceIn(0, 255),
    )
}

fun relativeLuminance(color: Color): Double {
    fun linear(channel: Float): Double {
        val v = channel.toDouble()
        return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)
}

fun contrastRatio(foreground: Color, background: Color): Double {
    val l1 = relativeLuminance(foreground)
    val l2 = relativeLuminance(background)
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)
}

private fun ensureContrast(
    h: Double,
    s: Double,
    initialL: Double,
    background: Color,
    minRatio: Double,
): Color {
    var candidate = hslToColor(h, s, initialL)
    if (contrastRatio(candidate, background) >= minRatio) return candidate

    val bgLum = relativeLuminance(background)
    val step = if (bgLum > 0.38) -0.015 else 0.015
    var l = initialL

    repeat(66) {
        l = (l + step).coerceIn(0.02, 0.985)
        candidate = hslToColor(h, s, l)
        if (contrastRatio(candidate, background) >= minRatio) return candidate
    }

    val darkEndpoint = hslToColor(h, min(s, 0.25), 0.05)
    val lightEndpoint = hslToColor(h, min(s, 0.25), 0.98)
    val darkRatio = contrastRatio(darkEndpoint, background)
    val lightRatio = contrastRatio(lightEndpoint, background)
    return if (bgLum > 0.38) {
        if (darkRatio >= lightRatio) darkEndpoint else lightEndpoint
    } else {
        if (lightRatio >= darkRatio) lightEndpoint else darkEndpoint
    }
}

private fun clampChroma(baseSat: Double, chromaScale: Double): Double =
    (baseSat * chromaScale).coerceIn(0.04, 0.96)

/**
 * Generates a complete WCAG AA Material 3 [ColorScheme] from any seed hex color.
 * Default Iris Indigo (#5B4CE6) at chroma 1.0 returns the hand-tuned tokens.css palette.
 */
fun generateM3ColorScheme(
    seedHex: String,
    isDark: Boolean,
    chromaScale: Float = DefaultChromaScale,
): ColorScheme {
    val safeHex = normalizeHex(seedHex)
    val chroma = chromaScale.toDouble().coerceIn(0.6, 1.4)
    if (safeHex == DefaultSeedHex && abs(chroma - 1.0) < 0.01) {
        return if (isDark) LazyVaultDarkColorScheme else LazyVaultLightColorScheme
    }

    val (r, g, b) = hexToRgb(safeHex)
    val (rawHue, rawSat, _) = rgbToHsl(r, g, b)

    val hp = rawHue
    val hs = (rawHue + 20.0) % 360.0
    val ht = (rawHue + 82.0) % 360.0
    val hn = (rawHue + 4.0) % 360.0
    val he = 4.0

    val primarySatBase = (rawSat * 0.96 + 0.14).coerceIn(0.45, 0.86)
    val neutralSatScale = chroma.coerceIn(0.65, 1.25)

    if (!isDark) {
        val surface = hslToColor(hn, 0.45 * neutralSatScale, 0.985)
        val highest = hslToColor(hn, 0.27 * neutralSatScale, 0.885)
        val primary = ensureContrast(hp, clampChroma(primarySatBase, chroma), 0.44, surface, 5.8)
        val primaryContainer = hslToColor(hp, clampChroma(min(0.92, primarySatBase + 0.12), chroma), 0.91)
        val secondary = ensureContrast(hs, clampChroma(0.36, chroma), 0.40, surface, 6.0)
        val secondaryContainer = hslToColor(hs, clampChroma(0.48, chroma), 0.905)
        val tertiary = ensureContrast(ht, clampChroma(0.62, chroma), 0.37, surface, 5.8)
        val tertiaryContainer = hslToColor(ht, clampChroma(0.70, chroma), 0.912)
        val error = ensureContrast(he, 0.72, 0.42, surface, 5.6)
        val errorContainer = hslToColor(he, 0.84, 0.92)
        val inverseSurface = hslToColor(hn, 0.18 * neutralSatScale, 0.18)

        return lightColorScheme(
            primary = primary,
            onPrimary = ensureContrast(hp, 0.10, 0.99, primary, 5.2),
            primaryContainer = primaryContainer,
            onPrimaryContainer = ensureContrast(hp, clampChroma(primarySatBase, chroma), 0.18, primaryContainer, 8.5),
            inversePrimary = ensureContrast(hp, clampChroma(0.90, chroma), 0.80, inverseSurface, 5.2),
            secondary = secondary,
            onSecondary = ensureContrast(hs, 0.10, 0.99, secondary, 5.2),
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = ensureContrast(hs, clampChroma(0.48, chroma), 0.18, secondaryContainer, 8.5),
            tertiary = tertiary,
            onTertiary = ensureContrast(ht, 0.10, 0.99, tertiary, 5.2),
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = ensureContrast(ht, clampChroma(0.66, chroma), 0.18, tertiaryContainer, 8.5),
            background = surface,
            onBackground = ensureContrast(hn, 0.20 * neutralSatScale, 0.12, highest, 10.5),
            surface = surface,
            onSurface = ensureContrast(hn, 0.20 * neutralSatScale, 0.12, highest, 10.5),
            surfaceVariant = hslToColor(hn, 0.32 * neutralSatScale, 0.938),
            onSurfaceVariant = ensureContrast(hn, 0.14 * neutralSatScale, 0.30, highest, 6.0),
            surfaceTint = primary,
            inverseSurface = inverseSurface,
            inverseOnSurface = ensureContrast(hn, 0.30 * neutralSatScale, 0.95, inverseSurface, 10.0),
            error = error,
            onError = Color.White,
            errorContainer = errorContainer,
            onErrorContainer = ensureContrast(he, 0.72, 0.20, errorContainer, 8.5),
            outline = ensureContrast(hn, 0.10 * neutralSatScale, 0.44, surface, 4.6),
            outlineVariant = hslToColor(hn, 0.18 * neutralSatScale, 0.80),
            scrim = hslToColor(hn, 0.22, 0.12),
            surfaceBright = surface,
            surfaceDim = hslToColor(hn, 0.22 * neutralSatScale, 0.875),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = hslToColor(hn, 0.36 * neutralSatScale, 0.962),
            surfaceContainer = hslToColor(hn, 0.32 * neutralSatScale, 0.938),
            surfaceContainerHigh = hslToColor(hn, 0.29 * neutralSatScale, 0.912),
            surfaceContainerHighest = highest,
        )
    }

    // Dark Mode — tinted obsidian surfaces, ZERO flat #000000
    val surface = hslToColor(hn, 0.20 * neutralSatScale, 0.085)
    val highest = hslToColor(hn, 0.16 * neutralSatScale, 0.22)

    fun darkContainer(h: Double, s: Double, l: Double): Color {
        var col = hslToColor(h, s, l)
        var nl = l
        while (relativeLuminance(col) > 0.12 && nl > 0.08) {
            nl -= 0.02
            col = hslToColor(h, s, nl)
        }
        return col
    }

    val primary = ensureContrast(hp, clampChroma(min(0.95, primarySatBase + 0.16), chroma), 0.80, highest, 6.0)
    val primaryContainer = darkContainer(hp, clampChroma(0.56, chroma), 0.28)
    val secondary = ensureContrast(hs, clampChroma(0.44, chroma), 0.80, highest, 5.8)
    val secondaryContainer = darkContainer(hs, clampChroma(0.34, chroma), 0.28)
    val tertiary = ensureContrast(ht, clampChroma(0.70, chroma), 0.82, highest, 5.8)
    val tertiaryContainer = darkContainer(ht, clampChroma(0.46, chroma), 0.27)
    val error = ensureContrast(he, 0.92, 0.82, highest, 5.8)
    val errorContainer = hslToColor(he, 0.56, 0.26)
    val inverseSurface = hslToColor(hn, 0.28 * neutralSatScale, 0.92)

    return darkColorScheme(
        primary = primary,
        onPrimary = ensureContrast(hp, clampChroma(0.68, chroma), 0.15, primary, 8.0),
        primaryContainer = primaryContainer,
        onPrimaryContainer = ensureContrast(hp, clampChroma(0.90, chroma), 0.92, primaryContainer, 8.0),
        inversePrimary = ensureContrast(hp, clampChroma(0.70, chroma), 0.45, inverseSurface, 5.2),
        secondary = secondary,
        onSecondary = ensureContrast(hs, clampChroma(0.42, chroma), 0.16, secondary, 7.8),
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = ensureContrast(hs, clampChroma(0.52, chroma), 0.91, secondaryContainer, 7.8),
        tertiary = tertiary,
        onTertiary = ensureContrast(ht, clampChroma(0.62, chroma), 0.16, tertiary, 7.8),
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = ensureContrast(ht, clampChroma(0.74, chroma), 0.92, tertiaryContainer, 7.8),
        background = surface,
        onBackground = ensureContrast(hn, 0.24 * neutralSatScale, 0.92, highest, 8.5),
        surface = surface,
        onSurface = ensureContrast(hn, 0.24 * neutralSatScale, 0.92, highest, 8.5),
        surfaceVariant = hslToColor(hn, 0.17 * neutralSatScale, 0.175),
        onSurfaceVariant = ensureContrast(hn, 0.18 * neutralSatScale, 0.79, highest, 5.6),
        surfaceTint = primary,
        inverseSurface = inverseSurface,
        inverseOnSurface = ensureContrast(hn, 0.20 * neutralSatScale, 0.16, inverseSurface, 10.0),
        error = error,
        onError = ensureContrast(he, 0.70, 0.16, error, 7.8),
        errorContainer = errorContainer,
        onErrorContainer = ensureContrast(he, 0.88, 0.92, errorContainer, 8.0),
        outline = ensureContrast(hn, 0.12 * neutralSatScale, 0.62, surface, 4.7),
        outlineVariant = hslToColor(hn, 0.14 * neutralSatScale, 0.30),
        scrim = hslToColor(hn, 0.24, 0.06),
        surfaceBright = hslToColor(hn, 0.15 * neutralSatScale, 0.245),
        surfaceDim = surface,
        surfaceContainerLowest = hslToColor(hn, 0.24 * neutralSatScale, 0.062),
        surfaceContainerLow = hslToColor(hn, 0.19 * neutralSatScale, 0.115),
        surfaceContainer = hslToColor(hn, 0.18 * neutralSatScale, 0.138),
        surfaceContainerHigh = hslToColor(hn, 0.17 * neutralSatScale, 0.175),
        surfaceContainerHighest = highest,
    )
}

/**
 * Generates harmonized semantic [ExtendedColors] (success, warning, info) with WCAG AA contrast.
 */
fun generateExtendedColors(
    isDark: Boolean,
    seedHex: String = DefaultSeedHex,
    chromaScale: Float = DefaultChromaScale,
): ExtendedColors {
    val safeHex = normalizeHex(seedHex)
    val chroma = chromaScale.toDouble().coerceIn(0.6, 1.4)
    if (safeHex == DefaultSeedHex && abs(chroma - 1.0) < 0.01) {
        return if (isDark) LazyVaultDarkExtendedColors else LazyVaultLightExtendedColors
    }

    val (r, g, b) = hexToRgb(safeHex)
    val (rawHue, _, _) = rgbToHsl(r, g, b)
    val hn = (rawHue + 4.0) % 360.0
    val neutralSatScale = chroma.coerceIn(0.65, 1.25)

    val hok = 152.0
    val hwarn = 34.0
    val hinfo = 212.0

    return if (!isDark) {
        val surface = hslToColor(hn, 0.45 * neutralSatScale, 0.985)
        val successContainer = hslToColor(hok, 0.56, 0.90)
        val warningContainer = hslToColor(hwarn, 0.88, 0.90)
        val infoContainer = hslToColor(hinfo, 0.78, 0.91)
        ExtendedColors(
            success = ensureContrast(hok, 0.66, 0.27, surface, 6.0),
            onSuccess = Color.White,
            successContainer = successContainer,
            onSuccessContainer = ensureContrast(hok, 0.68, 0.16, successContainer, 8.5),
            warning = ensureContrast(hwarn, 0.86, 0.30, surface, 5.4),
            onWarning = Color.White,
            warningContainer = warningContainer,
            onWarningContainer = ensureContrast(hwarn, 0.82, 0.18, warningContainer, 8.0),
            info = ensureContrast(hinfo, 0.74, 0.34, surface, 5.8),
            onInfo = Color.White,
            infoContainer = infoContainer,
            onInfoContainer = ensureContrast(hinfo, 0.72, 0.17, infoContainer, 8.5),
        )
    } else {
        val highest = hslToColor(hn, 0.16 * neutralSatScale, 0.22)
        val success = ensureContrast(hok, 0.62, 0.72, highest, 5.8)
        val warning = ensureContrast(hwarn, 0.90, 0.76, highest, 5.8)
        val info = ensureContrast(hinfo, 0.84, 0.78, highest, 5.8)
        val successContainer = hslToColor(hok, 0.46, 0.21)
        val warningContainer = hslToColor(hwarn, 0.56, 0.23)
        val infoContainer = hslToColor(hinfo, 0.54, 0.24)
        ExtendedColors(
            success = success,
            onSuccess = ensureContrast(hok, 0.68, 0.12, success, 8.0),
            successContainer = successContainer,
            onSuccessContainer = ensureContrast(hok, 0.66, 0.89, successContainer, 8.0),
            warning = warning,
            onWarning = ensureContrast(hwarn, 0.78, 0.14, warning, 7.8),
            warningContainer = warningContainer,
            onWarningContainer = ensureContrast(hwarn, 0.90, 0.91, warningContainer, 8.0),
            info = info,
            onInfo = ensureContrast(hinfo, 0.68, 0.14, info, 7.8),
            infoContainer = infoContainer,
            onInfoContainer = ensureContrast(hinfo, 0.86, 0.92, infoContainer, 8.0),
        )
    }
}
