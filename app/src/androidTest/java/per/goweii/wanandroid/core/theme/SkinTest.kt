package per.goweii.wanandroid.core.theme

import android.content.res.Configuration
import android.widget.ImageView
import android.graphics.Color
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.R

class SkinTest {
    @Test
    fun unknownSkinFallsBackToBaseThemeAndLegacyKeysMapCleanly() {
        assertEquals(Skin.DEFAULT, Skin.from(null))
        assertEquals(Skin.DEFAULT, Skin.from(Skin.KEY_DEFAULT))
        assertEquals(Skin.DEFAULT, Skin.from("unknown"))
        assertEquals(Skin.TEAL, Skin.from("teal"))
        assertEquals(Skin.TEAL, Skin.from("green"))
        assertEquals(Skin.AMBER, Skin.from("amber"))
        assertEquals(Skin.AMBER, Skin.from("gold"))
        assertEquals(Skin.VIOLET, Skin.from("violet"))
        assertEquals(Skin.VIOLET, Skin.from("red"))
        assertEquals(Skin.ROSE, Skin.from("rose"))
        assertEquals(Skin.ROSE, Skin.from("pink"))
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
                for (skin in Skin.entries) {
                    val context = ContextThemeWrapper(base, R.style.AppTheme_Normal)
                    skin.overlay?.let { context.theme.applyStyle(it, true) }
                    val primary = base.getColor(when (skin) {
                        Skin.DEFAULT -> if (night) R.color.blue_dark_primary else R.color.blue_light_primary
                        Skin.TEAL -> if (night) R.color.teal_dark_primary else R.color.teal_light_primary
                        Skin.AMBER -> if (night) R.color.amber_dark_primary else R.color.amber_light_primary
                        Skin.VIOLET -> if (night) R.color.violet_dark_primary else R.color.violet_light_primary
                        Skin.ROSE -> if (night) R.color.rose_dark_primary else R.color.rose_light_primary
                    })
                    val surface = base.getColor(when (skin) {
                        Skin.DEFAULT -> if (night) R.color.blue_dark_surface else R.color.blue_light_surface
                        Skin.TEAL -> if (night) R.color.teal_dark_surface else R.color.teal_light_surface
                        Skin.AMBER -> if (night) R.color.amber_dark_surface else R.color.amber_light_surface
                        Skin.VIOLET -> if (night) R.color.violet_dark_surface else R.color.violet_light_surface
                        Skin.ROSE -> if (night) R.color.rose_dark_surface else R.color.rose_light_surface
                    })
                    val label = "skin=$skin night=$night"
                    assertEquals(label, primary, context.themeColor(androidx.appcompat.R.attr.colorPrimary))
                    assertEquals(label, surface, context.themeColor(com.google.android.material.R.attr.colorSurface))
                    assertEquals(label, surface, context.themeColor(R.attr.colorSplashBackground))
                    assertTrue(label, Color.alpha(context.themeColor(com.google.android.material.R.attr.colorOnPrimary)) > 200)

                    val inflater = LayoutInflater.from(context)
                    val tab = inflater.inflate(R.layout.tab_item_main, null)
                    val title = tab.findViewById<TextView>(R.id.tv_tab_name)
                    assertEquals(
                        label,
                        context.themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant),
                        title.currentTextColor,
                    )
                    title.isSelected = true
                    assertEquals(
                        label,
                        context.themeColor(com.google.android.material.R.attr.colorOnSurface),
                        title.currentTextColor,
                    )
                    val cover = inflater.inflate(R.layout.item_article_share_cover, null)
                    val noneLabel = cover.findViewById<TextView>(R.id.tv_none)
                    assertTrue(label, Color.alpha(noneLabel.currentTextColor) > 0)
                    assertTrue(label, cover.background != null)
                    cover.isSelected = true
                    assertTrue(label, cover.isSelected)
                }
            }
        }
    }
}
