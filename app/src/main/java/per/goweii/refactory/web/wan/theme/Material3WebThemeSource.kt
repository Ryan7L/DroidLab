package per.goweii.refactory.web.wan.theme

import android.content.Context
import android.content.res.Configuration
import androidx.core.content.ContextCompat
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
 */
class Material3WebThemeSource : WebThemeSource {

    /**
     * 解析当前 [context] 对应的深浅色标记与语义色板；
     * 传入 Application Context 时会回落至静态默认色，建议传入当前 Activity Context。
     */
    override fun resolve(context: Context): WebTheme {
        val colors = WebThemeColors(
            surface = resolveColor(context, MaterialR.attr.colorSurface, R.color.white),
            onSurface = resolveColor(context, MaterialR.attr.colorOnSurface, R.color.gray_750),
            surfaceContainerLow = resolveColor(context, R.attr.colorPanel, R.color.white),
            surfaceContainer = resolveColor(
                context,
                MaterialR.attr.colorSurfaceVariant,
                R.color.gray_50,
            ),
            onSurfaceVariant = resolveColor(context, R.attr.colorTextSecondary, R.color.gray_600),
            primary = resolveColor(context, AppCompatR.attr.colorPrimary, R.color.blue_500),
            onPrimary = resolveColor(context, MaterialR.attr.colorOnPrimary, R.color.white),
            primaryContainer = resolveColor(context, R.attr.colorPrimaryAlpha, R.color.blue_500_a60),
            onPrimaryContainer = resolveColor(context, R.attr.colorTextBrand, R.color.blue_500),
            outlineVariant = resolveColor(context, R.attr.colorDivider, R.color.gray_100),
        )
        return WebTheme(
            isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES,
            colors = colors,
        )
    }

    /** 优先从当前 Theme 属性读取颜色，未定义时回退到默认静态色资源。 */
    private fun resolveColor(context: Context, attrRes: Int, fallbackColorRes: Int): Int =
        MaterialColors.getColor(context, attrRes, ContextCompat.getColor(context, fallbackColorRes))
}
