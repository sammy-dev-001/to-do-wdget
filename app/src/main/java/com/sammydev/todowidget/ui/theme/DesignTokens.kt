package com.sammydev.todowidget.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.glance.unit.ColorProvider

/**
 * Centralized design tokens for WidgIt to maintain consistency across activities and widgets.
 */
object DesignTokens {
    // Core Backgrounds
    val AppBackground = Color(0xFF000000) // Pure Black
    val SheetBackground = Color(0xFF000000)
    val CardBackground = Color(0xFF0D0D0E)
    val PillBackground = Color(0xFF1E293B)
    val EditorBackground = Color(0xFF060D1B)
    val ToolbarBackground = Color(0xFF0B1426)
    val WidgetBackgroundTransparent = Color.Transparent

    // Accents
    val AccentTeal = Color(0xFF00F5D4)
    val AccentTealMuted = Color(0x3300F5D4)
    val AccentBlue = Color(0xFF3B82F6)
    val AccentGreen = Color(0xFF10B981)
    val DeleteRed = Color(0xFFEF4444)
    val DeleteRedMuted = Color(0xFF4A1515)

    // Premium Gradients
    val SheetGradientColors = listOf(Color(0xFF060D1F), Color(0xFF130E2B), Color(0xFF040812))
    val CardSurfaceGradient = listOf(Color(0xFF181D2E), Color(0xFF0F1424))
    val CardBorderGradient = listOf(Color(0x4DFFFFFF), Color(0x0DFFFFFF))
    val PrimaryActionGradient = listOf(Color(0xFF3B82F6), Color(0xFF8B5CF6))

    // Text & Lines
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF94A3B8)
    val TextDone = Color(0xFF64748B)
    val BorderColor = Color(0xFF1E293B)
    val TrackColor = Color(0xFF1E293B)

    // Glance ColorProviders
    object Glance {
        val AppBackground = ColorProvider(DesignTokens.AppBackground)
        val WidgetBackgroundTransparent = ColorProvider(DesignTokens.WidgetBackgroundTransparent)
        val AccentTeal = ColorProvider(DesignTokens.AccentTeal)
        val AccentTealMuted = ColorProvider(DesignTokens.AccentTealMuted)
        val AccentBlue = ColorProvider(DesignTokens.AccentBlue)
        val TextPrimary = ColorProvider(DesignTokens.TextPrimary)
        val TextSecondary = ColorProvider(DesignTokens.TextSecondary)
        val TextDone = ColorProvider(DesignTokens.TextDone)
        val BorderColor = ColorProvider(DesignTokens.BorderColor)
        val TrackColor = ColorProvider(DesignTokens.TrackColor)
        val DeleteRed = ColorProvider(DesignTokens.DeleteRed)
        val EditorBackground = ColorProvider(DesignTokens.EditorBackground)
    }
}
