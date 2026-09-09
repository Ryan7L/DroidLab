package com.ryan.wanandroid.common.core.glide.progress

import androidx.annotation.WorkerThread

/**
 * 图片加载进度监听接口
 *
 * 使用 `fun interface`（SAM 转换）替代 Java 单方法接口，
 * 调用方可以直接用 Lambda 表达式实现，例如：
 * `OnProgressListener { progress -> ... }`
 *
 * @author Cuizhen
 * @date 2018/9/17
 */
fun interface OnProgressListener {
    @WorkerThread
    fun onProgress(progress: Float)
}