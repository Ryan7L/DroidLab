package per.goweii.wanandroid.core.theme

import androidx.annotation.StringRes
import androidx.annotation.StyleRes
import per.goweii.wanandroid.R

enum class Skin(
    val key: String?,
    @StyleRes val overlay: Int?,
    @StringRes val labelRes: Int,
    private val legacyKeys: List<String> = emptyList(),
) {
    DEFAULT(null, null, R.string.skin_default, listOf("blue")),
    TEAL(
        "teal",
        R.style.ThemeOverlay_DroidLab_Skin_Teal,
        R.string.skin_teal,
        listOf("green"),
    ),
    AMBER(
        "amber",
        R.style.ThemeOverlay_DroidLab_Skin_Amber,
        R.string.skin_amber,
        listOf("gold"),
    ),
    VIOLET(
        "violet",
        R.style.ThemeOverlay_DroidLab_Skin_Violet,
        R.string.skin_violet,
        listOf("red"),
    ),
    ROSE(
        "rose",
        R.style.ThemeOverlay_DroidLab_Skin_Rose,
        R.string.skin_rose,
        listOf("pink"),
    );
    
    companion object {
        const val KEY_DEFAULT = "default"
        
        fun from(key: String?): Skin {
            if (key.isNullOrBlank() || key == KEY_DEFAULT) return DEFAULT
            return entries.firstOrNull { it.key == key || key in it.legacyKeys } ?: DEFAULT
        }
    }
}
