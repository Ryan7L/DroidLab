package per.goweii.wanandroid.feature.home.delegate

import android.graphics.drawable.ColorDrawable
import android.content.res.ColorStateList
import android.graphics.drawable.BitmapDrawable
import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toDrawable
import androidx.core.graphics.get
import androidx.core.graphics.toColorInt
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import coil3.load
import coil3.request.allowHardware
import coil3.request.transformations
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.image.CoilBlurTransformation
import per.goweii.wanandroid.core.image.ImageLoader
import per.goweii.wanandroid.core.theme.ThemeModeManager
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.databinding.FragmentHomeBinding

/**
 * 首页 M3 顶栏远程配置渲染：标题、背景（默认 M3 `colorSurface` 或远程纯色/图片）与图标/状态栏颜色。
 *
 * 由 [per.goweii.wanandroid.feature.home.fragment.HomeFragment] 在 `initView` 创建、`onDestroyView` 释放；
 * 只持有当前 Fragment 的视图与宿主状态栏回调，不进入 ViewModel 或全局单例。
 */
class HomeActionBarDelegate(
    private val fragment: Fragment,
    private val binding: FragmentHomeBinding,
    private val onStatusIconsChanged: () -> Unit,
) {
    /** 宿主读取：顶栏色/图采样得到的深色图标标记；`null` 表示使用默认 M3 `colorSurface` 亮度判断。 */
    var darkStatusIcons: Boolean? = null
        private set

    private var backgroundVersion = 0

    /** 使进行中的背景加载失效（视图销毁时调用）。 */
    fun invalidateBackground() {
        backgroundVersion++
    }

    fun updateByConfig(config: AppEvent.HomeActionBarConfig) {
        if (config.homeTitle == null) {
            binding.flBrandBadge.isVisible = true
            binding.tvTitle.setText(R.string.home_brand_title)
        } else {
            // 远程配置允许下发空标题（例如节日顶栏背景图已自带艺术字），此时同步隐藏品牌徽章避免遮挡。
            binding.flBrandBadge.isVisible = config.homeTitle.isNotBlank()
            binding.tvTitle.text = config.homeTitle
        }
        val version = ++backgroundVersion
        setHeaderContentColor(binding.topBar.themeColor(com.google.android.material.R.attr.colorOnSurface))
        changeActionBarBgColor(config.actionBarBgColor)
        if (!config.actionBarBgImageUrl.isNullOrEmpty()) {
            ImageLoader.loadBitmap(
                context = fragment.requireContext(),
                data = config.actionBarBgImageUrl,
                allowHardware = false,
                onSuccess = { bitmap: Bitmap ->
                    if (fragment.view != null && version == backgroundVersion) {
                        binding.topBar.background = bitmap.toDrawable(fragment.resources)
                        binding.topBar.doOnLayout { bar ->
                            if (version != backgroundVersion || fragment.view == null) return@doOnLayout
                            val y = (bitmap.height * bar.paddingTop / (2 * bar.height.coerceAtLeast(1)))
                                .coerceIn(0, bitmap.height - 1)
                            val lightSamples = (0 until 16).count { index ->
                                EdgeToEdgeUtils.isLight(bitmap[bitmap.width * (2 * index + 1) / 32, y])
                            }
                            val light = lightSamples >= 8
                            darkStatusIcons = light
                            changeActionBarMode(light)
                            onStatusIconsChanged()
                        }
                    }
                },
            )
        }
        if (!config.secondFloorBgImageUrl.isNullOrEmpty()) {
            binding.ivSecondFloorBackground.load(config.secondFloorBgImageUrl) {
                allowHardware(false)
                transformations(CoilBlurTransformation(config.secondFloorBgImageBlurPercent))
            }
            (binding.srl.getRefreshHeader() as? per.goweii.wanandroid.ui.widget.refresh.ShiciRefreshHeader)
                ?.setColor(Color.WHITE)
        } else {
            setSecondFloorDefBgColor()
        }
    }

    private fun changeActionBarBgColor(colorStr: String?) {
        if (!colorStr.isNullOrEmpty()) {
            try {
                val color = colorStr.toColorInt()
                binding.topBar.setBackgroundColor(color)
                darkStatusIcons = EdgeToEdgeUtils.isLight(color)
                onStatusIconsChanged()
                changeActionBarMode(isColorLight(color))
                return
            } catch (_: IllegalArgumentException) {
            }
        }
        val surface = binding.topBar.themeColor(com.google.android.material.R.attr.colorSurface)
        binding.topBar.setBackgroundColor(surface)
        darkStatusIcons = EdgeToEdgeUtils.isLight(surface)
        onStatusIconsChanged()
    }

    private fun setSecondFloorDefBgColor() {
        val surfaceLow = binding.ivSecondFloorBackground.themeColor(
            com.google.android.material.R.attr.colorSurfaceContainerLow,
        )
        binding.ivSecondFloorBackground.setImageDrawable(surfaceLow.toDrawable())
        val inkColor = binding.srl.themeColor(
            com.google.android.material.R.attr.colorOnSurfaceVariant,
        )
        (binding.srl.getRefreshHeader() as? per.goweii.wanandroid.ui.widget.refresh.ShiciRefreshHeader)
            ?.setColor(inkColor)
    }

    private fun isColorLight(color: Int): Boolean {
        val ctx = fragment.context
        if (ctx != null && ThemeModeManager.isDarkMode(ctx)) {
            return ColorUtils.calculateLuminance(color) > 0.1f
        }
        return EdgeToEdgeUtils.isLight(color)
    }

    private fun setHeaderContentColor(color: Int) {
        val tint = ColorStateList.valueOf(color)
        binding.tvTitle.setTextColor(color)
        binding.btnScan.imageTintList = tint
        binding.btnSearch.imageTintList = tint
    }

    private fun changeActionBarMode(darkIcon: Boolean) {
        val color = if (darkIcon) "#FF1A1C1E".toColorInt() else Color.WHITE
        setHeaderContentColor(color)
    }
}
