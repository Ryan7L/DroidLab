package per.goweii.wanandroid.core.theme

import androidx.annotation.StringRes
import androidx.annotation.StyleRes
import per.goweii.wanandroid.R

enum class Skin(
    val key: String?,
    @StyleRes val overlay: Int?,
    @StringRes val labelRes: Int,
) {
    DEFAULT(null, null, R.string.skin_default),
    RED("red", R.style.ThemeOverlay_DroidLab_Skin_Red, R.string.skin_red),
    GREEN("green", R.style.ThemeOverlay_DroidLab_Skin_Green, R.string.skin_green),
    PINK("pink", R.style.ThemeOverlay_DroidLab_Skin_Pink, R.string.skin_pink),
    GOLD("gold", R.style.ThemeOverlay_DroidLab_Skin_Gold, R.string.skin_gold);

    companion object {
        const val KEY_DEFAULT = "default"

        fun from(key: String?): Skin = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}
