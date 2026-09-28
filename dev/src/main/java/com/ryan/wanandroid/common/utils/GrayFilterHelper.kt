package com.ryan.wanandroid.common.utils

import android.app.Activity
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.view.View

/**
 * @author CuiZhen
 * @date 2020/4/5
 */
object GrayFilterHelper {
    
    
    fun refresh() {
        com.ryan.dev.common.utils.ActivityStackManager.activityStack.forEach {
            it.get()?.let { activity -> refresh(activity) }
        }
    }
    
    private fun refresh(activity: Activity) {
        val themeModel = ThemeManager.themeModel
        if (themeModel.enableAtNow && themeModel.grayEnable) {
            enable(activity)
        } else {
            disable(activity)
        }
    }
    
    private fun enable(activity: Activity) {
        val colorMatrix = ColorMatrix()
        colorMatrix.setSaturation(0f)
        val paint = Paint()
        paint.colorFilter = ColorMatrixColorFilter(colorMatrix)
        activity.window.decorView.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
    }
    
    private fun disable(activity: Activity) {
        activity.window.decorView.setLayerType(View.LAYER_TYPE_NONE, null)
    }
    
    
}