package com.ryan.wanandroid.common.utils

import android.content.Context
import android.content.res.Resources
import android.graphics.Color
import android.view.View
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.annotation.ColorRes
import androidx.annotation.DimenRes
import androidx.annotation.DrawableRes
import androidx.annotation.FloatRange
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.ryan.dev.common.utils.ActivityStackManager
import com.ryan.dev.common.utils.AppManager

object ResUtils {

    private val context: Context
        get() = (ActivityStackManager.currentActivity ?: AppManager.app)

    private val resources: Resources
        get() = context.resources


    fun getDrawable(@DrawableRes id: Int) = ContextCompat.getDrawable(context, id)

    fun getString(@StringRes id: Int) = resources.getString(id)
    fun getString(@StringRes id: Int,vararg formatArgs: Any) = resources.getString(id,formatArgs)

    fun getColor(@ColorRes id: Int) = ContextCompat.getColor(context, id)

    fun getThemeColor(context: Context, @AttrRes id: Int): Int {
        var color = 0
        context.obtainStyledAttributes(intArrayOf(id)).use {
            color = it.getColor(0, Color.TRANSPARENT)
        }
        return color
    }

    fun getThemeColor(view: View, @AttrRes id: Int) = getThemeColor(view.context, id)

    fun getDimen(@DimenRes id: Int) =resources.getDimension(id)
    
    /**
     * 根据渐变比例计算两个颜色之间的过渡色
     *
     * @param colorFrom 起始颜色
     * @param colorTo   目标颜色
     * @param fraction  渐变比例，取值范围 [0, 1]
     */
    @JvmStatic
    fun changingColor(
        @ColorInt colorFrom: Int,
        @ColorInt colorTo: Int,
        @FloatRange(from = 0.0, to = 1.0) fraction: Float
    ): Int {
        val redStart = Color.red(colorFrom)
        val blueStart = Color.blue(colorFrom)
        val greenStart = Color.green(colorFrom)
        val alphaStart = Color.alpha(colorFrom)
        
        val redEnd = Color.red(colorTo)
        val blueEnd = Color.blue(colorTo)
        val greenEnd = Color.green(colorTo)
        val alphaEnd = Color.alpha(colorTo)
        
        val redDifference = redEnd - redStart
        val blueDifference = blueEnd - blueStart
        val greenDifference = greenEnd - greenStart
        val alphaDifference = alphaEnd - alphaStart
        
        val redCurrent = (redStart + fraction * redDifference).toInt()
        val blueCurrent = (blueStart + fraction * blueDifference).toInt()
        val greenCurrent = (greenStart + fraction * greenDifference).toInt()
        val alphaCurrent = (alphaStart + fraction * alphaDifference).toInt()
        
        return Color.argb(alphaCurrent, redCurrent, greenCurrent, blueCurrent)
    }
}
