package com.ryan.dev.common.startup

import android.content.Context
import androidx.startup.Initializer
import com.ryan.dev.ui.refreshheader.PoetryRefreshHeader
import com.scwang.smart.refresh.footer.ClassicsFooter
import com.scwang.smart.refresh.layout.SmartRefreshLayout

class SmartRefreshLayoutInitializer : Initializer<Unit> {
    override fun create(context: Context) {
        SmartRefreshLayout.setDefaultRefreshHeaderCreator { context, _ ->
            PoetryRefreshHeader(
                context
            )
        }
        SmartRefreshLayout.setDefaultRefreshFooterCreator { context, _ -> ClassicsFooter(context) }
    }
    
    override fun dependencies(): List<Class<out Initializer<*>?>?>  =  listOf(AppManagerInitializer::class.java)
}