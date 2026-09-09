package com.ryan.wanandroid.common.core.router

/**
 * 一个简单的路由参数键值对。
 *
 * 优化说明：这是一个纯粹的不可变值对象（两个 final 字段 + 构造函数），
 * 是 `data class` 最典型的适用场景——自动获得 equals()/hashCode()/toString()/
 * copy()，比 Java 手写的普通类更简洁，也更符合"值对象"的语义。
 */
data class Param(val key: String, val value: String)