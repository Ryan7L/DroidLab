package per.goweii.wanandroid.core.web.theme

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.crayon.web.theme.WebTheme
import com.crayon.web.theme.WebThemeColors
import com.crayon.web.theme.WebThemeSource
import com.google.android.material.color.MaterialColors
import per.goweii.wanandroid.R
import androidx.appcompat.R as AppCompatR
import com.google.android.material.R as MaterialR

/**
 * 从当前页面 themed context 解析 DroidLab 的 DayNight + 五套皮肤语义色，
 * 供 WebView 浏览页与阅读页注入一致的 CSS 主题变量。
 *
 * 注意：`WebThemeCss.toCssHex` 会丢弃 alpha 通道输出 `#RRGGBB`，
 * 因此所有可能含透明度的颜色必须先与对应背景合成不透明色后再返回给 `:web-core`。
 */
class Material3WebThemeSource : WebThemeSource {
    
    /**
     * 解析当前 [context] 对应的深浅色标记与语义色板；
     * 传入 Application Context 时会回落至静态默认色，建议传入当前 Activity Context。
     */
    override fun resolve(context: Context): WebTheme {
        val isDark =
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
        
        val surface = opaqueOver(
            resolveColor(context, MaterialR.attr.colorSurface, R.color.blue_light_surface),
            if (isDark) Color.BLACK else Color.WHITE,
        )
        val surfaceContainer = opaqueOver(
            resolveColor(
                context,
                MaterialR.attr.colorSurfaceVariant,
                R.color.blue_light_surfaceVariant
            ),
            surface,
        )
        val surfaceContainerLow = ColorUtils.blendARGB(
            surface,
            surfaceContainer,
            if (isDark) 0.55f else 0.65f,
        )
        val onSurface = opaqueOver(
            resolveColor(context, MaterialR.attr.colorOnSurface, R.color.blue_light_onSurface),
            surface,
        )
        val onSurfaceVariant = opaqueOver(
            resolveColor(
                context,
                MaterialR.attr.colorOnSurfaceVariant,
                R.color.blue_light_onSurfaceVariant
            ),
            surface,
        )
        val rawPrimary = opaqueOver(
            resolveColor(context, AppCompatR.attr.colorPrimary, R.color.blue_light_primary),
            surface,
        )
        val primary = ensureContrast(
            foreground = rawPrimary,
            background = surface,
            target = onSurface,
            minContrast = 4.5,
        )
        val onPrimary = opaqueOver(
            resolveColor(context, MaterialR.attr.colorOnPrimary, R.color.blue_light_onPrimary),
            rawPrimary,
        )
        
        // Material 3 语义的 primaryContainer 为低饱和柔和容器色（用于行内 <code>、::selection 等），
        // 不能直接传带透明度的 colorPrimaryAlpha（去 alpha 后会变成不透明主色导致字底同色不可见）。
        val primaryContainer = ColorUtils.blendARGB(
            surface,
            rawPrimary,
            if (isDark) 0.24f else 0.14f,
        )
        val preferredOnPrimaryContainer = if (isDark) {
            ColorUtils.blendARGB(rawPrimary, Color.WHITE, 0.35f)
        } else {
            ColorUtils.blendARGB(rawPrimary, onSurface, 0.35f)
        }
        val onPrimaryContainer = ensureContrast(
            foreground = preferredOnPrimaryContainer,
            background = primaryContainer,
            target = if (isDark) Color.WHITE else onSurface,
            minContrast = 4.5,
        )
        
        val outlineVariant = if (isDark) {
            ColorUtils.blendARGB(surfaceContainer, onSurface, 0.18f)
        } else {
            opaqueOver(
                resolveColor(
                    context,
                    MaterialR.attr.colorOutlineVariant,
                    R.color.blue_light_outlineVariant
                ),
                surface,
            )
        }
        
        val colors = WebThemeColors(
            surface = surface,
            onSurface = onSurface,
            surfaceContainerLow = surfaceContainerLow,
            surfaceContainer = surfaceContainer,
            onSurfaceVariant = onSurfaceVariant,
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            outlineVariant = outlineVariant,
        )
        return WebTheme(isDark = isDark, colors = colors)
    }
    
    /** 将可能含透明度的颜色合成到不透明底色上，避免 `WebThemeCss.toCssHex` 丢弃 alpha 后色值失真。 */
    @ColorInt
    private fun opaqueOver(@ColorInt color: Int, @ColorInt background: Int): Int {
        val opaqueBg = ColorUtils.setAlphaComponent(background, 255)
        return if (Color.alpha(color) == 255) {
            color
        } else {
            ColorUtils.compositeColors(color, opaqueBg)
        }
    }
    
    /** 若前景色在底色上对比度不足 [minContrast]，向 [target] 逐步混色直至满足 WCAG AA。 */
    @ColorInt
    private fun ensureContrast(
        @ColorInt foreground: Int,
        @ColorInt background: Int,
        @ColorInt target: Int,
        minContrast: Double,
    ): Int {
        if (ColorUtils.calculateContrast(foreground, background) >= minContrast) {
            return foreground
        }
        var ratio = 0.15f
        while (ratio <= 1.0f) {
            val candidate = ColorUtils.blendARGB(foreground, target, ratio)
            if (ColorUtils.calculateContrast(candidate, background) >= minContrast) {
                return candidate
            }
            ratio += 0.15f
        }
        return target
    }
    
    /** 优先从当前 Theme 属性读取颜色，未定义时回退到默认静态色资源。 */
    @ColorInt
    private fun resolveColor(context: Context, attrRes: Int, fallbackColorRes: Int): Int =
        MaterialColors.getColor(context, attrRes, ContextCompat.getColor(context, fallbackColorRes))
}
