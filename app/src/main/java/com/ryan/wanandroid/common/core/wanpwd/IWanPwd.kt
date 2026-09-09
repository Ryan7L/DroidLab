package com.ryan.wanandroid.common.core.wanpwd

/**
 * 口令（暗号）的统一契约。
 *
 * 优化说明：
 * 1. Java 版用 [Runnable] 作为"点击后执行的动作"的载体，本质是借用 JDK 自带的
 *    函数式接口来模拟"函数值"。Kotlin 原生支持函数类型，这里直接用 `() -> Unit`，
 *    语义更准确（无参、无返回值），也不会让人误以为和线程调度有关。
 * 2. 三个只读属性替代 Java 里的 getShowText()/getBtnText()/getRunnable() 三个方法，
 *    调用方直接用属性语法 `wanPwd.showText`，更符合 Kotlin 习惯。
 */
interface IWanPwd {
    /** 点击操作按钮后执行的动作；某些口令可能没有可执行动作，因此可空 */
    val action: (() -> Unit)?

    /** 弹窗展示的提示文案 */
    val showText: String

    /** 操作按钮文案 */
    val btnText: String
}