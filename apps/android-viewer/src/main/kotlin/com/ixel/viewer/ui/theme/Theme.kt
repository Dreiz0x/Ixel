package com.ixel.viewer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// ─────────────────────────────────────────────────────────────────────────────
// IXEL Brand Colors — from the brand identity
// ─────────────────────────────────────────────────────────────────────────────

object IxelColors {
    // Primary palette
    val ObsidianBlack = Color(0xFF07100E)
    val DeepForest = Color(0xFF0C1A16)
    val ForestSurface = Color(0xFF122019)
    val BorderSubtle = Color(0xFF1C2F28)
    val BorderBright = Color(0xFF2A4039)

    // Text
    val TextPrimary = Color(0xFFC8DDD6)
    val TextDim = Color(0xFF4A6A5E)
    val TextMuted = Color(0xFF253830)

    // Accent — IXEL teal/green
    val IxelGreen = Color(0xFF00E5A0)
    val IxelGreenDim = Color(0x1A00E5A0)
    val IxelGreenGlow = Color(0x2E00E5A0)

    // Issue severity colors — from IXEL mythology
    val CriticalRed = Color(0xFFE05252)       // Unresolved — brilla en rojo
    val CriticalRedDim = Color(0x1FE05252)
    val WarningCopper = Color(0xFFE07820)     // Deuda técnica cobriza — IXEL marca la falla con luz cobriza
    val WarningCopperDim = Color(0x1FE07820)
    val InfoYellow = Color(0xFFE0C520)        // Info — amarillo suave
    val InfoYellowDim = Color(0x1AE0C520)

    // Obsidian shield — the Android viewer
    val ObsidianShield = Color(0xFF0D1512)

    // Node colors for graph
    val NodeClass = Color(0xFF4A90E2)
    val NodeInterface = Color(0xFF9B59B6)
    val NodeObject = Color(0xFFE07820)
    val NodeFunction = Color(0xFF00E5A0)
    val NodeProperty = Color(0xFFE0C520)
}

// ─────────────────────────────────────────────────────────────────────────────
// Typography — Syne for display, system for body (Syne via downloadable fonts)
// ─────────────────────────────────────────────────────────────────────────────

val IxelTypography = androidx.compose.material3.Typography(
    displayLarge = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        letterSpacing = 0.05.sp
    ),
    displayMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        letterSpacing = 0.05.sp
    ),
    headlineLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        letterSpacing = 0.1.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.12.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        letterSpacing = 0.15.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 9.sp,
        letterSpacing = 0.2.sp
    )
)

// ─────────────────────────────────────────────────────────────────────────────
// Color scheme
// ─────────────────────────────────────────────────────────────────────────────

private val IxelDarkColorScheme = darkColorScheme(
    primary = IxelColors.IxelGreen,
    onPrimary = IxelColors.ObsidianBlack,
    primaryContainer = IxelColors.IxelGreenDim,
    onPrimaryContainer = IxelColors.IxelGreen,
    secondary = IxelColors.WarningCopper,
    onSecondary = IxelColors.ObsidianBlack,
    background = IxelColors.ObsidianBlack,
    onBackground = IxelColors.TextPrimary,
    surface = IxelColors.DeepForest,
    onSurface = IxelColors.TextPrimary,
    surfaceVariant = IxelColors.ForestSurface,
    onSurfaceVariant = IxelColors.TextDim,
    outline = IxelColors.BorderSubtle,
    outlineVariant = IxelColors.BorderBright,
    error = IxelColors.CriticalRed,
    onError = IxelColors.ObsidianBlack,
    errorContainer = IxelColors.CriticalRedDim,
)

@Composable
fun IxelTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = IxelDarkColorScheme,
        typography = IxelTypography,
        content = content
    )
}
