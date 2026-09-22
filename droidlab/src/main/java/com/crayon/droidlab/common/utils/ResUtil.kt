package com.crayon.droidlab.common.utils

import android.content.Context
import android.graphics.Color
import androidx.annotation.AttrRes
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.content.withStyledAttributes

object ResUtil {
    
    fun getThemeColor(context: Context, @AttrRes id: Int): Int {
        var color = 0
        context.withStyledAttributes(null,intArrayOf(id)){
            color = this.getColor(0,Color.TRANSPARENT)
        }
        return color
    }
    fun getDrawable(@DrawableRes id: Int,context: Context) = ContextCompat.getDrawable(context, id)
}