package com.crayon.web.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebThemeCssTest {

    private val lightTheme = WebTheme(
        isDark = false,
        colors = WebThemeColors(
            surface = 0xFFF8F9FC.toInt(),
            onSurface = 0xFF161C2A.toInt(),
            surfaceContainerLow = 0xFFF3F5FA.toInt(),
            surfaceContainer = 0xFFEBEFF9.toInt(),
            onSurfaceVariant = 0xFF4D5870.toInt(),
            primary = 0xFF2359B1.toInt(),
            onPrimary = 0xFFFFFFFF.toInt(),
            primaryContainer = 0xFFDCE7FF.toInt(),
            onPrimaryContainer = 0xFF19335E.toInt(),
            outlineVariant = 0xFFD5DCEB.toInt(),
        ),
    )

    @Test
    fun `reader css exposes material tokens without app prefix`() {
        val css = WebThemeCss.readerDocumentCss(
            theme = lightTheme,
            typography = ReaderTypography.from(17, 1f),
        )

        assertTrue(css.contains("color-scheme: light;"))
        assertTrue(css.contains("--web-surface: #F8F9FC;"))
        assertTrue(css.contains("--web-on-surface: #161C2A;"))
        assertTrue(css.contains("--web-primary: #2359B1;"))
        assertTrue(css.contains("--reader-body-size: 17.0px;"))
        assertFalse(css.contains("--wan-"))
        assertFalse(css.contains("!important"))
    }

    @Test
    fun `dark reader css uses dark scheme and syntax palette`() {
        val dark = lightTheme.copy(
            isDark = true,
            colors = lightTheme.colors.copy(
                surface = 0xFF111520.toInt(),
                onSurface = 0xFFEAEDF7.toInt(),
                primary = 0xFFAEC7FF.toInt(),
            ),
        )

        val css = WebThemeCss.readerDocumentCss(dark, ReaderTypography.from(17, 1f))

        assertTrue(css.contains("color-scheme: dark;"))
        assertTrue(css.contains("--web-surface: #111520;"))
        assertTrue(css.contains("--reader-code-keyword: #C792EA;"))
    }

    @Test
    fun `typography applies reader size and system font scale`() {
        val typography = ReaderTypography.from(
            readerFontSizeSp = 17,
            systemFontScale = 1.3f,
        )

        assertEquals(22.1f, typography.bodySizePx, 0.001f)
        assertEquals(16.9f, typography.codeSizePx, 0.001f)
        assertEquals(17f, ReaderTypography.from(17, 1f).bodySizePx, 0.001f)
    }
}
