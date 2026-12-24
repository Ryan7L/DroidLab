package per.goweii.wanandroid.core.theme

import android.content.res.Configuration
import android.graphics.Color
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.widget.ImageView
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.R

class SkinTest {
    @Test
    fun unknownSkinFallsBackToBaseTheme() {
        assertEquals(Skin.DEFAULT, Skin.from(null))
        assertEquals(Skin.DEFAULT, Skin.from(Skin.KEY_DEFAULT))
        assertEquals(Skin.DEFAULT, Skin.from("unknown"))
        assertEquals(Skin.RED, Skin.from("red"))
    }

    @Test
    fun skinAndNightModeResolveIndependently() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext
        instrumentation.runOnMainSync {
            for (night in listOf(false, true)) {
                val config = Configuration(app.resources.configuration)
                val mode = if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
                config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or mode
                val base = app.createConfigurationContext(config)
                val surface = base.getColor(if (night) R.color.gray_900 else R.color.white)
                for (skin in Skin.entries) {
                    val context = ContextThemeWrapper(base, R.style.AppTheme_Normal)
                    skin.overlay?.let { context.theme.applyStyle(it, true) }
                    val primary = base.getColor(when (skin) {
                        Skin.DEFAULT -> if (night) R.color.blue_300 else R.color.blue_500
                        Skin.RED -> R.color.skin_red_primary
                        Skin.GREEN -> R.color.skin_green_primary
                        Skin.PINK -> R.color.skin_pink_primary
                        Skin.GOLD -> R.color.skin_gold_primary
                    })
                    val label = "skin=$skin night=$night"
                    assertEquals(label, primary, context.themeColor(androidx.appcompat.R.attr.colorPrimary))
                    assertEquals(label, surface, context.themeColor(com.google.android.material.R.attr.colorSurface))
                    assertEquals(label, if (night) surface else primary,
                        context.themeColor(R.attr.colorHeaderBackground))
                    assertTrue(label, Color.alpha(context.themeColor(com.google.android.material.R.attr.colorOnPrimary)) > 200)
                    val brand = if (skin == Skin.GOLD && !night) {
                        base.getColor(R.color.skin_gold_content)
                    } else primary
                    assertEquals(label, brand, context.themeColor(R.attr.colorIconBrand))

                    val inflater = LayoutInflater.from(context)
                    val tab = inflater.inflate(R.layout.tab_item_main, null)
                    val title = tab.findViewById<TextView>(R.id.tv_tab_name)
                    assertEquals(label, context.themeColor(R.attr.colorTextTertiary), title.currentTextColor)
                    title.isSelected = true
                    assertEquals(label, brand, title.currentTextColor)
                    val cover = inflater.inflate(R.layout.rv_item_article_share_cover, null)
                    val icon = cover.findViewById<ImageView>(R.id.iv_none)
                    assertTrue(label, Color.alpha(icon.imageTintList!!.defaultColor) > 0)
                    assertEquals(label, Color.TRANSPARENT, cover.backgroundTintList!!.defaultColor)
                    cover.isSelected = true
                    assertEquals(label, primary,
                        cover.backgroundTintList!!.getColorForState(cover.drawableState, 0))
                }
            }
        }
    }
}
