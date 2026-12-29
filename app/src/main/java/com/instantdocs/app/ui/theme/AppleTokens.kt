package com.instantdocs.app.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.instantdocs.app.R

/**
 * Semantic dynamic color tokens mapped directly from Apple's iOS UIKit
 * Human Interface Guidelines (Light, Dark Base, and Dark Elevated), paired
 * with an accessible brand orange accent derived from Instant Docs' `icon.jpg`.
 */
@Immutable
data class AppleColors(
    val systemBackground: Color,
    val secondarySystemBackground: Color,
    val tertiarySystemBackground: Color,
    val systemGroupedBackground: Color,
    val secondarySystemGroupedBackground: Color,
    val tertiarySystemGroupedBackground: Color,
    val label: Color,
    val secondaryLabel: Color,
    val tertiaryLabel: Color,
    val quaternaryLabel: Color,
    val separator: Color,
    val opaqueSeparator: Color,
    val systemFill: Color,
    val secondarySystemFill: Color,
    val tertiarySystemFill: Color,
    val quaternarySystemFill: Color,
    val systemGray: Color,
    val systemGray2: Color,
    val systemGray3: Color,
    val systemGray4: Color,
    val systemGray5: Color,
    val systemGray6: Color,
    val systemBlue: Color,
    val systemGreen: Color,
    val systemOrange: Color,
    val systemRed: Color,
    val destructiveText: Color,
    val systemIndigo: Color,
    val systemTeal: Color,
    val accent: Color,
    val accentFill: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val barChrome: Color,
    val segmentedThumb: Color,
    val scrim: Color,
)

val LightAppleColors =
    AppleColors(
        systemBackground = Color(0xFFFFFFFF),
        secondarySystemBackground = Color(0xFFF2F2F7),
        tertiarySystemBackground = Color(0xFFFFFFFF),
        systemGroupedBackground = Color(0xFFF2F2F7),
        secondarySystemGroupedBackground = Color(0xFFFFFFFF),
        tertiarySystemGroupedBackground = Color(0xFFF2F2F7),
        label = Color(0xFF000000),
        secondaryLabel = Color(0x993C3C43),
        tertiaryLabel = Color(0x4D3C3C43),
        quaternaryLabel = Color(0x2E3C3C43),
        separator = Color(0x4A3C3C43),
        opaqueSeparator = Color(0xFFC6C6C8),
        systemFill = Color(0x33787880),
        secondarySystemFill = Color(0x28787880),
        tertiarySystemFill = Color(0x1E767680),
        quaternarySystemFill = Color(0x14747480),
        systemGray = Color(0xFF8E8E93),
        systemGray2 = Color(0xFFAEAEB2),
        systemGray3 = Color(0xFFC7C7CC),
        systemGray4 = Color(0xFFD1D1D6),
        systemGray5 = Color(0xFFE5E5EA),
        systemGray6 = Color(0xFFF2F2F7),
        systemBlue = Color(0xFF007AFF),
        systemGreen = Color(0xFF34C759),
        systemOrange = Color(0xFFFF9500),
        systemRed = Color(0xFFFF3B30),
        destructiveText = Color(0xFFD70015),
        systemIndigo = Color(0xFF5856D6),
        systemTeal = Color(0xFF30B0C7),
        // Derived from icon.jpg (#FF5101), calibrated for >= 4.5:1 AA on white & #F2F2F7.
        accent = Color(0xFFC93B00),
        accentFill = Color(0xFFC93B00),
        onAccent = Color(0xFFFFFFFF),
        accentSoft = Color(0x1CC93B00),
        barChrome = Color(0xEBF9F9F9),
        segmentedThumb = Color(0xFFFFFFFF),
        scrim = Color(0x52000000),
    )

val DarkAppleColors =
    AppleColors(
        systemBackground = Color(0xFF000000),
        secondarySystemBackground = Color(0xFF1C1C1E),
        tertiarySystemBackground = Color(0xFF2C2C2E),
        systemGroupedBackground = Color(0xFF000000),
        secondarySystemGroupedBackground = Color(0xFF1C1C1E),
        tertiarySystemGroupedBackground = Color(0xFF2C2C2E),
        label = Color(0xFFFFFFFF),
        secondaryLabel = Color(0x99EBEBF5),
        tertiaryLabel = Color(0x4DEBEBF5),
        quaternaryLabel = Color(0x2EEBEBF5),
        separator = Color(0x99545458),
        opaqueSeparator = Color(0xFF38383A),
        systemFill = Color(0x5C787880),
        secondarySystemFill = Color(0x52787880),
        tertiarySystemFill = Color(0x3D767680),
        quaternarySystemFill = Color(0x2E747480),
        systemGray = Color(0xFF8E8E93),
        systemGray2 = Color(0xFF636366),
        systemGray3 = Color(0xFF48484A),
        systemGray4 = Color(0xFF3A3A3C),
        systemGray5 = Color(0xFF2C2C2E),
        systemGray6 = Color(0xFF1C1C1E),
        systemBlue = Color(0xFF0A84FF),
        systemGreen = Color(0xFF30D158),
        systemOrange = Color(0xFFFF9F0A),
        systemRed = Color(0xFFFF453A),
        destructiveText = Color(0xFFFF453A),
        systemIndigo = Color(0xFF5E5CE6),
        systemTeal = Color(0xFF40C8E0),
        accent = Color(0xFFFF6B2B),
        accentFill = Color(0xFFD43F00),
        onAccent = Color(0xFFFFFFFF),
        accentSoft = Color(0x26FF6B2B),
        barChrome = Color(0xEB1C1C1E),
        segmentedThumb = Color(0xFF636366),
        scrim = Color(0x80000000),
    )

val DarkElevatedAppleColors =
    DarkAppleColors.copy(
        systemBackground = Color(0xFF1C1C1E),
        secondarySystemBackground = Color(0xFF2C2C2E),
        tertiarySystemBackground = Color(0xFF3A3A3C),
        systemGroupedBackground = Color(0xFF1C1C1E),
        secondarySystemGroupedBackground = Color(0xFF2C2C2E),
        tertiarySystemGroupedBackground = Color(0xFF3A3A3C),
        // Apple's high-contrast dark red (4.94:1 on #2C2C2E elevated sheets/alerts).
        destructiveText = Color(0xFFFF6961),
        barChrome = Color(0xEB2C2C2E),
    )

val AppleFontFamily =
    FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_medium, FontWeight.Medium),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
        Font(R.font.inter_bold, FontWeight.Bold),
    )

/**
 * Apple HIG iOS Dynamic Type Default ("Large") scale.
 * Values are expressed in `sp` so Android system font scaling adapts automatically.
 */
@Immutable
data class AppleTypography(
    val largeTitle: TextStyle =
        TextStyle(
            fontFamily = AppleFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 34.sp,
            lineHeight = 41.sp,
            letterSpacing = (-0.37).sp,
        ),
    val title1: TextStyle =
        TextStyle(
            fontFamily = AppleFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            lineHeight = 34.sp,
            letterSpacing = (-0.26).sp,
        ),
    val title2: TextStyle =
        TextStyle(
            fontFamily = AppleFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            letterSpacing = (-0.26).sp,
        ),
    val title3: TextStyle =
        TextStyle(
            fontFamily = AppleFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = 25.sp,
            letterSpacing = (-0.20).sp,
        ),
    val headline: TextStyle =
        TextStyle(
            fontFamily = AppleFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 17.sp,
            lineHeight = 22.sp,
            letterSpacing = (-0.43).sp,
        ),
    val body: TextStyle =
        TextStyle(
            fontFamily = AppleFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 17.sp,
            lineHeight = 22.sp,
            letterSpacing = (-0.43).sp,
        ),
    val callout: TextStyle =
        TextStyle(
            fontFamily = AppleFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 21.sp,
            letterSpacing = (-0.32).sp,
        ),
    val subheadline: TextStyle =
        TextStyle(
            fontFamily = AppleFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            letterSpacing = (-0.23).sp,
        ),
    val footnote: TextStyle =
        TextStyle(
            fontFamily = AppleFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            letterSpacing = (-0.08).sp,
        ),
    val caption1: TextStyle =
        TextStyle(
            fontFamily = AppleFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.sp,
        ),
    val caption2: TextStyle =
        TextStyle(
            fontFamily = AppleFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            letterSpacing = 0.06.sp,
        ),
)

object AppleSpacing {
    val screenMargin = 16.dp
    val sectionGap = 24.dp
    val itemGap = 12.dp
    val compactGap = 8.dp
    val microGap = 4.dp
    val minTouchTarget = 44.dp
    val navBarHeight = 44.dp
    val searchBarHeight = 36.dp
    val segmentedHeight = 32.dp
    val toolbarHeight = 49.dp
    val primaryButtonHeight = 50.dp
    val hairline = 0.5.dp
    val grabberWidth = 36.dp
    val grabberHeight = 5.dp
    val alertWidth = 270.dp
}

object AppleRadii {
    val grouped = RoundedCornerShape(10.dp)
    val search = RoundedCornerShape(10.dp)
    val segmentedTrack = RoundedCornerShape(9.dp)
    val segmentedThumb = RoundedCornerShape(7.dp)
    val button = RoundedCornerShape(12.dp)
    val thumbnail = RoundedCornerShape(6.dp)
    val categoryBadge = RoundedCornerShape(7.dp)
    val alert = RoundedCornerShape(14.dp)
    val actionSheet = RoundedCornerShape(14.dp)
    val sheetTop = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val pill = RoundedCornerShape(50)
}

object AppleMotion {
    /** Critically damped spring for standard UI transitions (no overshoot). */
    fun <T> standardSpring(): SpringSpec<T> =
        spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 400f,
        )

    /** Slightly under-damped spring for gesture-driven sheets and releases. */
    fun <T> sheetSpring(): SpringSpec<T> =
        spring(
            dampingRatio = 0.85f,
            stiffness = 380f,
        )

    /** Crisp spring matching SwiftUI spring(response: 0.25, dampingFraction: 0.8). */
    fun <T> pressSpring(): SpringSpec<T> =
        spring(
            dampingRatio = 0.8f,
            stiffness = 630f,
        )

    /** Short cross-fade duration used when system animations are disabled / Reduce Motion. */
    const val REDUCED_FADE_MS = 160
}

val LocalAppleColors = staticCompositionLocalOf { LightAppleColors }
val LocalAppleTypography = staticCompositionLocalOf { AppleTypography() }
val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalIsDarkTheme = staticCompositionLocalOf { false }

object AppleTheme {
    val colors: AppleColors
        @Composable get() = LocalAppleColors.current

    val typography: AppleTypography
        @Composable get() = LocalAppleTypography.current

    val reduceMotion: Boolean
        @Composable get() = LocalReduceMotion.current

    val isDark: Boolean
        @Composable get() = LocalIsDarkTheme.current
}

/**
 * Checks Android's global animator duration scale to honor user Reduce Motion
 * / Remove Animations accessibility settings.
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
}

@Composable
fun AppleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    reduceMotion: Boolean = rememberReduceMotion(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkAppleColors else LightAppleColors
    CompositionLocalProvider(
        LocalAppleColors provides colors,
        LocalAppleTypography provides AppleTypography(),
        LocalReduceMotion provides reduceMotion,
        LocalIsDarkTheme provides darkTheme,
        content = content,
    )
}

/**
 * Switches modal sheets, alerts, and action sheets to iOS's elevated surface
 * palette in Dark Mode so stacked layers read with genuine depth.
 */
@Composable
fun AppleElevatedSurface(content: @Composable () -> Unit) {
    val elevated = if (LocalIsDarkTheme.current) DarkElevatedAppleColors else LightAppleColors
    CompositionLocalProvider(LocalAppleColors provides elevated, content = content)
}
