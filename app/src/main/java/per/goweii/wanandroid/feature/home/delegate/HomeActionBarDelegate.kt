package per.goweii.wanandroid.feature.home.delegate

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import androidx.core.view.doOnLayout
import androidx.fragment.app.Fragment
import coil3.load
import coil3.request.allowHardware
import coil3.request.transformations
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.image.CoilBlurTransformation
import per.goweii.wanandroid.core.image.CoilImageLoaderHelper
import per.goweii.wanandroid.core.theme.ThemeModeManager
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.core.util.changingColor
import per.goweii.wanandroid.databinding.FragmentHomeBinding

/**
 * 首页顶栏远程配置渲染：标题、背景（纯色/图片）与图标/状态栏颜色。
 *
 * 由 HomeFragment 在 initView 创建、onDestroyView 释放；只持有当前 Fragment 的视图与
 * 宿主状态栏回调，不进入 ViewModel 或全局单例。
 */
class HomeActionBarDelegate(
    private val fragment: Fragment,
    private val binding: FragmentHomeBinding,
    private val onStatusIconsChanged: () -> Unit,
) {
    /** 宿主读取：背景图采样得到的深色图标标记；`null` 表示使用默认主题判断。 */
    var darkStatusIcons: Boolean? = null
        private set

    private var backgroundVersion = 0

    /** 使进行中的背景加载失效（视图销毁时调用）。 */
    fun invalidateBackground() {
        backgroundVersion++
    }

    fun updateByConfig(config: AppEvent.HomeActionBarConfig) {
        if (config.homeTitle == null) {
            binding.abc.titleView.setText(R.string.homepage)
        } else {
            binding.abc.titleView.text = config.homeTitle
        }
        val version = ++backgroundVersion
        setHeaderContentColor(binding.abc.themeColor(R.attr.colorHeaderContent))
        changeActionBarBgColor(config.actionBarBgColor)
        if (!config.actionBarBgImageUrl.isNullOrEmpty()) {
            CoilImageLoaderHelper.loadBitmap(
                context = fragment.requireContext(),
                data = config.actionBarBgImageUrl,
                allowHardware = false,
                onSuccess = { bitmap: Bitmap ->
                    if (fragment.view != null && version == backgroundVersion) {
                        binding.topBar.background = BitmapDrawable(fragment.resources, bitmap)
                        binding.topBar.doOnLayout { bar ->
                            if (version != backgroundVersion || fragment.view == null) return@doOnLayout
                            // BitmapDrawable 填满整个顶栏，采样状态栏所在的图像区域。
                            val y = (bitmap.height * bar.paddingTop / (2 * bar.height.coerceAtLeast(1)))
                                .coerceIn(0, bitmap.height - 1)
                            val lightSamples = (0 until 16).count { index ->
                                EdgeToEdgeUtils.isLight(bitmap.getPixel(bitmap.width * (2 * index + 1) / 32, y))
                            }
                            darkStatusIcons = lightSamples >= 8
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
        } else {
            setSecondFloorDefBgColor()
        }
    }

    private fun changeActionBarBgColor(colorStr: String?) {
        if (!colorStr.isNullOrEmpty()) {
            try {
                val color = Color.parseColor(colorStr)
                binding.topBar.setBackgroundColor(color)
                darkStatusIcons = EdgeToEdgeUtils.isLight(color)
                onStatusIconsChanged()
                changeActionBarMode(isColorLight(color))
                return
            } catch (_: IllegalArgumentException) {
            }
        }
        binding.topBar.setBackgroundColor(binding.abc.themeColor(R.attr.colorHeaderBackground))
        darkStatusIcons = null
        onStatusIconsChanged()
    }

    private fun setSecondFloorDefBgColor() {
        val base = binding.ivSecondFloorBackground.themeColor(androidx.appcompat.R.attr.colorPrimary)
        val darkened = base.changingColor(Color.BLACK, 0.5f)
        binding.ivSecondFloorBackground.setImageDrawable(ColorDrawable(darkened))
    }

    private fun isColorLight(color: Int): Boolean {
        val ctx = fragment.context
        if (ctx != null && ThemeModeManager.isDarkMode(ctx)) {
            return androidx.core.graphics.ColorUtils.calculateLuminance(color) > 0.1f
        }
        return EdgeToEdgeUtils.isLight(color)
    }

    private fun setHeaderContentColor(color: Int) {
        binding.abc.titleView.setTextColor(color)
        binding.abc.leftView.setTextColor(color)
        binding.abc.rightView.setTextColor(color)
        binding.abc.setRightIconTint(color)
        binding.abc.setLeftIconTint(color)
    }

    private fun changeActionBarMode(darkIcon: Boolean) {
        val attr = if (darkIcon) R.attr.colorIconDark else R.attr.colorIconLight
        setHeaderContentColor(binding.abc.themeColor(attr))
    }
}
