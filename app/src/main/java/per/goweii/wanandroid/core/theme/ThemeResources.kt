@file:JvmName("ThemeResources")

package per.goweii.wanandroid.core.theme

import android.content.Context
import android.content.res.ColorStateList
import android.util.TypedValue
import android.view.View
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat

@ColorInt
fun View.themeColor(@AttrRes attr: Int): Int = context.themeColor(attr)

@ColorInt
fun Context.themeColor(@AttrRes attr: Int): Int {
    val value = requireColor(attr)
    return if (value.isColorInt()) value.data else ContextCompat.getColor(this, value.resourceId)
}

fun Context.themeColors(@AttrRes attr: Int): ColorStateList {
    val value = requireColor(attr)
    return if (value.isColorInt()) ColorStateList.valueOf(value.data)
    else checkNotNull(ContextCompat.getColorStateList(this, value.resourceId))
}

private fun TypedValue.isColorInt() =
    type in TypedValue.TYPE_FIRST_COLOR_INT..TypedValue.TYPE_LAST_COLOR_INT

private fun Context.requireColor(@AttrRes attr: Int) = TypedValue().also {
    check(theme.resolveAttribute(attr, it, true) && (it.isColorInt() || it.resourceId != 0)) {
        "Missing theme color: ${resources.getResourceName(attr)}"
    }
}
