package com.ryan.wanandroid.common.ext

import com.ryan.wanandroid.common.utils.AppContextHolder
import com.ryan.wanandroid.common.utils.AppManager

/**
 * 复制字符串到剪贴板
 *
 */
fun String.copy(){
    AppManager.app.copy(this)
}

/**
 * 将字符串中连续 [count] 个及以上的空白字符、制表符、回车符、换行符统一替换为单个空格。
 *
 * 正则说明：
 * - `\s{count,}` 匹配连续 [count] 个及以上的空白字符（含空格、制表符等）
 * - `\t` 匹配制表符
 * - `\r` 匹配回车符
 * - `\n` 匹配换行符
 *
 * @param count 触发替换的最少连续空白字符数，默认为 1（即替换所有空白）
 * @return 处理后的字符串；若原字符串为 null 则返回空字符串
 */
fun String?.removeAllBlank(count: Int = 1): String {
    this ?: return ""
    return Regex("\\s{$count,}|\t|\r|\n").replace(this, " ")
}