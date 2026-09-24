package com.ryan.wanandroid.common.ext

import com.daimajia.swipe.SwipeLayout

inline fun SwipeLayout.setSwipeListener(
    crossinline onStartOpen:(layout:SwipeLayout)-> Unit = {},
    crossinline onOpen:(layout:SwipeLayout)-> Unit = {},
    crossinline onStartClose:(layout:SwipeLayout)-> Unit = {},
    crossinline onClose:(layout:SwipeLayout)-> Unit = {},
    crossinline onUpdate:(layout:SwipeLayout,leftOffset:Int,topOffset:Int)-> Unit = {_,_,_->},
    crossinline onHandRelease:(layout:SwipeLayout,xvel:Float,yvel:Float)-> Unit = {_,_,_->}
){
    addSwipeListener(object : SwipeLayout.SwipeListener{
        override fun onStartOpen(layout: SwipeLayout) {
            onStartOpen(layout)
        }
        
        override fun onOpen(layout: SwipeLayout) {
            onOpen(layout)
        }
        
        override fun onStartClose(layout: SwipeLayout) {
            onStartClose(layout)
        }
        
        override fun onClose(layout: SwipeLayout) {
            onClose(layout)
        }
        
        override fun onUpdate(
            layout: SwipeLayout,
            leftOffset: Int,
            topOffset: Int
        ) {
            onUpdate(layout,leftOffset,topOffset)
        }
        
        override fun onHandRelease(
            layout: SwipeLayout,
            xvel: Float,
            yvel: Float
        ) {
            onHandRelease(layout,xvel,yvel)
        }
        
    })
}