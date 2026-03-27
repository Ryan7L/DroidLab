package com.ryan.wanandroid.model.model

sealed class HostIntercept(val name: String, val id: Int) {
    object Nothing : HostIntercept("不拦截", 0)
    object OnlyWhite : HostIntercept("仅白名单", 1)
    object InterceptBlack : HostIntercept("拦截黑名单", 2)

    companion object {
        private val map by lazy {
            listOf(Nothing, OnlyWhite, InterceptBlack).associateBy { it.id }
        }

        fun fromValue(id: Int): HostIntercept = map[id] ?: Nothing
        fun getName(id: Int): String = fromValue(id).name
    }
}