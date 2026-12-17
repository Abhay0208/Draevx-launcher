package com.example.draevx.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.draevx.engine.models.GuiStudioConfig
import com.example.draevx.engine.models.ThemeColorsConfig

val OrbitronFamily = FontFamily(Font(R.font.orbitron, FontWeight.Normal))
val SpaceGroteskFamily = FontFamily(Font(R.font.space_grotesk, FontWeight.Normal))
val PlusJakartaFamily = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))
val JetBrainsMonoFamily = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))
val CinzelFamily = FontFamily(Font(R.font.cinzel, FontWeight.Normal))
val QuicksandFamily = FontFamily(Font(R.font.quicksand, FontWeight.Normal))

fun resolveFontFamily(key: String): FontFamily = when (key) {
    "Orbitron" -> OrbitronFamily
    "Space Grotesk" -> SpaceGroteskFamily
    "Plus Jakarta Sans" -> PlusJakartaFamily
    "JetBrains Mono" -> JetBrainsMonoFamily
    "Cinzel" -> CinzelFamily
    "Quicksand" -> QuicksandFamily
    else -> PlusJakartaFamily
}

fun resolveFontWeight(key: String): FontWeight = when (key) {
    "Normal" -> FontWeight.Normal
    "SemiBold" -> FontWeight.SemiBold
    "Bold" -> FontWeight.Bold
    else -> FontWeight.Medium
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF60A5FA)): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex.trim()))
    }.getOrDefault(fallback)
}

data class DraevxStyleTokens(
    val primary: Color = Color(0xFF60A5FA),       // Soft Anime Sky Blue
    val secondary: Color = Color(0xFF38BDF8),     // Crisp Cyan Highlight
    val accent: Color = Color(0xFFF472B6),        // Subtle Sakura Pink Accent
    val background: Color = Color(0xFF0D1321),    // Deep Midnight Navy
    val cardBase: Color = Color(0xFF162036),      // Translucent Slate-Navy Surface
    val text: Color = Color(0xFFF8FAFC),          // Clean Off-White
    val mutedText: Color = Color(0xFF94A3B8),     // Calm Slate Grey
    val button: Color = Color(0xFF3B82F6),        // Refined Cobalt-Azure Primary Action
    val border: Color = Color(0xFF283754),        // Subtle Hairline Border (NOT glowing purple)
    val cardAlpha: Float = 0.80f,
    val cornerRadius: Dp = 18.dp,
    val cardSpacing: Dp = 16.dp,
    val cardPadding: Dp = 18.dp,
    val borderWidth: Dp = 1.dp,
    val displayFont: FontFamily = SpaceGroteskFamily,
    val bodyFont: FontFamily = PlusJakartaFamily,
    val monoFont: FontFamily = JetBrainsMonoFamily,
    val neonGlowEnabled: Boolean = false,
    val iconStyle: String = "Filled"
) {
    val isLightTheme: Boolean get() = background.luminance() > 0.5f
    val glassCardColor: Color get() = cardBase.copy(alpha = cardAlpha.coerceIn(0.32f, 0.96f))
    val subtleStrokeColor: Color get() = if (isLightTheme) Color.Black.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.09f)
}

val LocalDraevxStyle = staticCompositionLocalOf { DraevxStyleTokens() }

@Composable
fun DraevxDynamicTheme(
    guiConfig: GuiStudioConfig,
    content: @Composable () -> Unit
) {
    val t: ThemeColorsConfig = guiConfig.theme
    val primary = parseHexColor(t.primaryHex, Color(0xFF60A5FA))
    val secondary = parseHexColor(t.secondaryHex, Color(0xFF38BDF8))
    val accent = parseHexColor(t.accentHex, Color(0xFFF472B6))
    val bg = parseHexColor(t.backgroundHex, Color(0xFF0D1321))
    val card = parseHexColor(t.cardHex, Color(0xFF162036))
    val text = parseHexColor(t.textHex, Color(0xFFF8FAFC))
    val muted = parseHexColor(t.mutedTextHex, Color(0xFF94A3B8))
    val button = parseHexColor(t.buttonHex, Color(0xFF3B82F6))
    val border = parseHexColor(t.borderHex, Color(0xFF283754))

    val chosenBody = resolveFontFamily(t.fontFamilyKey)
    val chosenDisplay = when (t.fontFamilyKey) {
        "Cinzel", "Quicksand", "Orbitron", "JetBrains Mono" -> chosenBody
        else -> SpaceGroteskFamily
    }
    val baseWeight = resolveFontWeight(t.fontWeightKey)
    val s = t.fontScale.coerceIn(0.85f, 1.30f)

    val tokens = DraevxStyleTokens(
        primary = primary,
        secondary = secondary,
        accent = accent,
        background = bg,
        cardBase = card,
        text = text,
        mutedText = muted,
        button = button,
        border = border,
        cardAlpha = t.cardTransparency,
        cornerRadius = t.cornerRadiusDp.dp,
        cardSpacing = t.cardSpacingDp.dp,
        cardPadding = t.cardPaddingDp.dp,
        borderWidth = t.borderWidthDp.dp,
        displayFont = chosenDisplay,
        bodyFont = chosenBody,
        monoFont = JetBrainsMonoFamily,
        neonGlowEnabled = guiConfig.effects.neonGlowEnabled,
        iconStyle = t.iconStyle
    )

    val colorScheme = if (bg.luminance() > 0.5f) {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.16f),
            onPrimaryContainer = text,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = secondary.copy(alpha = 0.16f),
            onSecondaryContainer = text,
            tertiary = accent,
            onTertiary = Color.White,
            background = bg,
            onBackground = text,
            surface = card,
            onSurface = text,
            surfaceVariant = card.copy(alpha = 0.92f),
            onSurfaceVariant = muted,
            outline = border,
            outlineVariant = Color.Black.copy(alpha = 0.12f),
            error = Color(0xFFE11D48),
            onError = Color.White
        )
    } else {
        darkColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.22f),
            onPrimaryContainer = text,
            secondary = secondary,
            onSecondary = Color(0xFF061322),
            secondaryContainer = secondary.copy(alpha = 0.18f),
            onSecondaryContainer = text,
            tertiary = accent,
            onTertiary = Color.White,
            background = bg,
            onBackground = text,
            surface = card,
            onSurface = text,
            surfaceVariant = card.copy(alpha = 0.78f),
            onSurfaceVariant = muted,
            outline = border,
            outlineVariant = Color.White.copy(alpha = 0.10f),
            error = Color(0xFFFB7185),
            onError = Color.White
        )
    }

    // Generous, readable typography tailored for landscape Android tablets & phones
    val typography = Typography(
        displayMedium = TextStyle(
            fontFamily = chosenDisplay,
            fontWeight = FontWeight.Bold,
            fontSize = (36f * s).sp,
            lineHeight = (42f * s).sp,
            letterSpacing = (-0.5).sp
        ),
        displaySmall = TextStyle(
            fontFamily = chosenDisplay,
            fontWeight = FontWeight.Bold,
            fontSize = (28f * s).sp,
            lineHeight = (34f * s).sp,
            letterSpacing = 0.2.sp
        ),
        headlineMedium = TextStyle(
            fontFamily = chosenDisplay,
            fontWeight = FontWeight.Bold,
            fontSize = (22f * s).sp,
            lineHeight = (28f * s).sp,
            letterSpacing = 0.1.sp
        ),
        headlineSmall = TextStyle(
            fontFamily = chosenBody,
            fontWeight = FontWeight.Bold,
            fontSize = (19f * s).sp,
            lineHeight = (25f * s).sp
        ),
        titleLarge = TextStyle(
            fontFamily = chosenBody,
            fontWeight = FontWeight.SemiBold,
            fontSize = (17f * s).sp,
            lineHeight = (23f * s).sp
        ),
        titleMedium = TextStyle(
            fontFamily = chosenBody,
            fontWeight = baseWeight,
            fontSize = (15f * s).sp,
            lineHeight = (21f * s).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = chosenBody,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * s).sp,
            lineHeight = (22f * s).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = chosenBody,
            fontWeight = FontWeight.Normal,
            fontSize = (13.5f * s).sp,
            lineHeight = (19f * s).sp
        ),
        bodySmall = TextStyle(
            fontFamily = chosenBody,
            fontWeight = FontWeight.Normal,
            fontSize = (12.5f * s).sp,
            lineHeight = (17f * s).sp
        ),
        labelLarge = TextStyle(
            fontFamily = chosenBody,
            fontWeight = FontWeight.SemiBold,
            fontSize = (14f * s).sp,
            letterSpacing = 0.2.sp
        ),
        labelMedium = TextStyle(
            fontFamily = chosenBody,
            fontWeight = FontWeight.Medium,
            fontSize = (12.5f * s).sp,
            letterSpacing = 0.2.sp
        ),
        labelSmall = TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (11.5f * s).sp
        )
    )

    CompositionLocalProvider(LocalDraevxStyle provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
