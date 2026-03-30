package com.ryan.wanandroid.utils.ext

import com.ryan.wanandroid.http.RequestListener
import per.goweii.rxhttp.core.RxLife
import per.goweii.rxhttp.request.exception.ExceptionHandle

fun <T> request(rxLife: RxLife, call: (RequestListener<T>) -> Unit): RequestBuilder<T> {
    val builder = RequestBuilder<T>()
    call(builder)
    return builder
}
class RequestBuilder<T> : RequestListener<T> {

    private var startBlock: (() -> Unit)? = null
    private var successBlock: ((data: T) -> Unit)? = null
    private var failedBlock: (( msg:String) -> Unit)? = null
    private var errorBlock: ((ExceptionHandle) -> Unit)? = null
    private var finishBlock: (() -> Unit)? = null

    fun onStart(block: () -> Unit): RequestBuilder<T> {
        startBlock = block
        return this
    }

    fun onSuccess(block: ( T) -> Unit): RequestBuilder<T> {
        successBlock = block
        return this
    }

    fun onFailed(block: (String) -> Unit): RequestBuilder<T> {
        failedBlock = block
        return this
    }

    fun onError(block: (ExceptionHandle) -> Unit): RequestBuilder<T> {
        errorBlock = block
        return this
    }

    fun onFinish(block: () -> Unit): RequestBuilder<T> {
        finishBlock = block
        return this
    }

    // 实现 RequestListener，转发给各 block
    override fun onStart() { startBlock?.invoke() }
    override fun onSuccess(code: Int, data: T) { successBlock?.invoke( data) }
    override fun onFailed(code: Int, msg: String) { failedBlock?.invoke( msg) }
    override fun onError(handle: ExceptionHandle) { errorBlock?.invoke(handle) }
    override fun onFinish() { finishBlock?.invoke() }
}