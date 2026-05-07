package com.ryan.wanandroid.utils.ext

import com.chad.library.adapter4.BaseQuickAdapter
import com.ryan.wanandroid.widget.loadmore.LoadMoreHelper
import java.util.WeakHashMap
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

var  BaseQuickAdapter<*,*>.loadMoreHelper: LoadMoreHelper? by ExtraProperty()




class ExtraProperty<T> : ReadWriteProperty<Any, T?> {
    
    private val valuesMap = WeakHashMap<Any, T>()
    
    @Suppress("UNCHECKED_CAST")
    override fun getValue(
        thisRef: Any,
        property: KProperty<*>
    ): T? {
        return valuesMap[thisRef]
    }
    
    override fun setValue(
        thisRef: Any,
        property: KProperty<*>,
        value: T?
    ) {
        if (value == null) {
            valuesMap.remove(thisRef)
        } else {
            valuesMap[thisRef] = value
        }
    }
}
