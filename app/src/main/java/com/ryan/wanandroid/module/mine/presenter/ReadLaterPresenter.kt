package com.ryan.wanandroid.module.mine.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.droidlab.utils.listener.SimpleCallback
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.db.executor.ReadLaterExecutor
import com.ryan.wanandroid.db.model.ReadLaterModel
import com.ryan.wanandroid.module.mine.view.ReadLaterView

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class ReadLaterPresenter : BasePresenter<ReadLaterView>() {

    private var mReadLaterExecutor: ReadLaterExecutor? = null

    override fun attach(baseView: ReadLaterView) {
        super.attach(baseView)
        mReadLaterExecutor = ReadLaterExecutor()
    }

    override fun detach() {
        mReadLaterExecutor?.destroy()
        super.detach()
    }

    fun getList(offset: Int, perPageCount: Int) {
        mReadLaterExecutor?.getList(offset, perPageCount,
            { data -> if (isAttach) baseView.getReadLaterListSuccess(data) },
            { if (isAttach) baseView.getReadLaterListFailed() }
        )
    }

    fun remove(link: String) {
        mReadLaterExecutor?.remove(link,
            object : SimpleListener {
                override fun onResult() {
                    if (isAttach) baseView.removeReadLaterSuccess(link)
                }
            },
            object : SimpleListener {
                override fun onResult() {
                    if (isAttach) baseView.removeReadLaterFailed()
                }
            }
        )
    }

    fun removeAll() {
        mReadLaterExecutor?.removeAll(
            object : SimpleListener {
                override fun onResult() {
                    if (isAttach) baseView.removeAllReadLaterSuccess()
                }
            },
            object : SimpleListener {
                override fun onResult() {
                    if (isAttach) baseView.removeAllReadLaterFailed()
                }
            }
        )
    }
}