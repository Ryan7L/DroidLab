package com.ryan.devdroid.common.utils

import android.app.Activity
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.view.View
import com.ryan.wanandroid.utils.ConfigUtils

/**
 * @author CuiZhen
 * @date 2020/4/5
 */
object GrayFilterHelper {
    
    
    fun refresh() {
        ActivityStackManager.activityStack.forEach {
            it.get()?.let { activity -> refresh(activity) }
        }
    }
    
    private fun refresh(activity: Activity) {
        val config = ConfigUtils.getInstance().config
        if (config.isEnableAtNow && config.isGrayFilter) {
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