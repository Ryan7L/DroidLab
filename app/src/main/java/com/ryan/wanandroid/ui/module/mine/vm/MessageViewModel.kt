package com.ryan.wanandroid.ui.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.google.gson.stream.MalformedJsonException
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.dto.MessageDto
import com.ryan.wanandroid.model.dto.PageDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.MessageModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.http.request.MineRequest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

//TODO:_msgDeleteEvent实际上有问题，后续修改
class MessageViewModel: BaseViewModel() {

    private val _msgState = MutableStateFlow<Result<PageModel<MessageModel>>?>(null)

    private val _msgDeleteEvent = MutableSharedFlow<Result<MessageModel>>()

    private val _unReadMsgState = MutableStateFlow<Result<PageModel<MessageModel>>?>(null)


    val msgState = _msgState.asStateFlow()

    val msgDeleteEvent = _msgDeleteEvent.asSharedFlow()

    val unReadMsgState = _unReadMsgState.asStateFlow()


    fun getMessageReadList(page: Int) {
        addToRxLife(MineRequest.getMessageReadList(page, object : RequestListener<PageDto<MessageDto>> {
            override fun onStart() {}
            override fun onSuccess(code: Int, data: PageDto<MessageDto>) {
                viewModelScope.launch {
                    _msgState.value = Result.success(data.toModel { it.toModel() })
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _msgState.value = Result.failure(Exception(msg))
                }
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }

    fun delete(item: MessageModel) {

        addToRxLife(MineRequest.deleteMessage(item.id, object : RequestListener<Any> {
            override fun onStart() {}
            override fun onSuccess(code: Int, data: Any) {
                viewModelScope.launch {
                    _msgDeleteEvent.emit(Result.success(item))
                }

            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _msgDeleteEvent.emit(Result.failure(Exception(msg)))

                }

            }

            override fun onError(handle: ExceptionHandle) {
                if (handle.exception is MalformedJsonException) {
                    viewModelScope.launch {
                        _msgDeleteEvent.emit(Result.success(item))
                    }
                }
            }

            override fun onFinish() {}
        }))
    }

    fun getMessageUnreadList(page: Int) {
        addToRxLife(MineRequest.getMessageUnreadList(page, object : RequestListener<PageDto<MessageDto>> {
            override fun onStart() {}
            override fun onSuccess(code: Int, data: PageDto<MessageDto>) {
                viewModelScope.launch {
                    _unReadMsgState.value = Result.success(data.toModel { it.toModel() })
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _unReadMsgState.value = Result.failure(Exception(msg))
                }
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }


}