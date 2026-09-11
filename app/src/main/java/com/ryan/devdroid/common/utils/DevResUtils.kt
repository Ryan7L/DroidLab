package com.ryan.devdroid.common.utils

import android.content.Context
import android.content.res.Resources
import android.graphics.Color
import androidx.annotation.AttrRes
import com.ryan.wanandroid.common.utils.AppContextHolder

object DevResUtils {
    
    private val context: Context
        get() = AppContextHolder.resumedActivity ?: AppContextHolder.applicationContext
    
    private val resource: Resources
        get() = context.resources
    
    fun getThemeColor(context: Context,@AttrRes id: Int): Int{
       val attrs =  context.obtainStyledAttributes(intArrayOf(id))
       return runCatching {
           attrs.getColor(0, Color.TRANSPARENT)
       }.getOrDefault(0).also {
           attrs.recycle()
       }
       
    }
}