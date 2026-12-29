package com.instantdocs.app

import androidx.compose.ui.graphics.Color
import com.instantdocs.app.ui.theme.AppleTypography
import com.instantdocs.app.ui.theme.DarkAppleColors
import com.instantdocs.app.ui.theme.DarkElevatedAppleColors
import com.instantdocs.app.ui.theme.LightAppleColors
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class AppleDesignTokensTest {
    private fun linearize(channel: Float): Double =
        if (channel <= 0.03928f) {
            channel / 12.92
        } else {
            ((channel + 0.055) / 1.055).pow(2.4)
        }

    private fun luminance(color: Color): Double =
        0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)

    private fun contrast(
        fg: Color,
        bg: Color,
    ): Double {
        val l1 = maxOf(luminance(fg), luminance(bg))
        val l2 = minOf(luminance(fg), luminance(bg))
        return (l1 + 0.05) / (l2 + 0.05)
    }

    @Test
    fun lightModeTextAndAccentMeetWcagAA() {
        assertTrue(contrast(LightAppleColors.label, LightAppleColors.secondarySystemGroupedBackground) >= 4.5)
        assertTrue(contrast(LightAppleColors.accent, LightAppleColors.secondarySystemGroupedBackground) >= 4.5)
        assertTrue(contrast(LightAppleColors.accent, LightAppleColors.systemGroupedBackground) >= 4.5)
        assertTrue(contrast(LightAppleColors.onAccent, LightAppleColors.accentFill) >= 4.5)
        assertTrue(contrast(LightAppleColors.destructiveText, LightAppleColors.secondarySystemGroupedBackground) >= 4.5)
    }

    @Test
    fun darkModeTextAndAccentMeetWcagAA() {
        assertTrue(contrast(DarkAppleColors.label, DarkAppleColors.secondarySystemGroupedBackground) >= 4.5)
        assertTrue(contrast(DarkAppleColors.accent, DarkAppleColors.systemGroupedBackground) >= 4.5)
        assertTrue(contrast(DarkAppleColors.accent, DarkAppleColors.secondarySystemGroupedBackground) >= 4.5)
        assertTrue(contrast(DarkAppleColors.onAccent, DarkAppleColors.accentFill) >= 4.5)
        assertTrue(contrast(DarkAppleColors.destructiveText, DarkAppleColors.secondarySystemGroupedBackground) >= 4.5)
    }

    @Test
    fun darkElevatedModeTextAndAccentMeetWcagAA() {
        assertTrue(
            contrast(DarkElevatedAppleColors.label, DarkElevatedAppleColors.secondarySystemGroupedBackground) >= 4.5,
        )
        assertTrue(
            contrast(DarkElevatedAppleColors.accent, DarkElevatedAppleColors.secondarySystemGroupedBackground) >= 4.5,
        )
        assertTrue(
            contrast(
                DarkElevatedAppleColors.destructiveText,
                DarkElevatedAppleColors.secondarySystemGroupedBackground,
            ) >=
                4.5,
        )
    }

    @Test
    fun typographyNeverDropsBelowMinimumReadableSize() {
        val t = AppleTypography()
        val sizes =
            listOf(
                t.largeTitle.fontSize.value,
                t.title1.fontSize.value,
                t.title2.fontSize.value,
                t.title3.fontSize.value,
                t.headline.fontSize.value,
                t.body.fontSize.value,
                t.callout.fontSize.value,
                t.subheadline.fontSize.value,
                t.footnote.fontSize.value,
                t.caption1.fontSize.value,
                t.caption2.fontSize.value,
            )
        assertTrue("All HIG text styles must be >= 11sp", sizes.all { it >= 11f })
    }
}
