package com.ryan.wanandroid.module.mine.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.droidlab.utils.listener.SimpleCallback
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.db.executor.ReadRecordExecutor
import com.ryan.wanandroid.db.model.ReadRecordModel
import com.ryan.wanandroid.module.mine.view.ReadRecordView

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class ReadRecordPresenter : BasePresenter<ReadRecordView>() {

    private var mReadRecordExecutor: ReadRecordExecutor? = null

    override fun attach(baseView: ReadRecordView) {
        super.attach(baseView)
        mReadRecordExecutor = ReadRecordExecutor()
    }

    override fun detach() {
        mReadRecordExecutor?.destroy()
        super.detach()
    }

    fun getList(offset: Int, perPageCount: Int) {
        mReadRecordExecutor?.getList(offset, perPageCount,
            object : SimpleCallback<List<ReadRecordModel>> {
                override fun onResult(data: List<ReadRecordModel>) {
                    if (isAttach) baseView.getReadRecordListSuccess(data)
                }
            },
            object : SimpleListener {
                override fun onResult() {
                    if (isAttach) baseView.getReadRecordListFailed()
                }
            }
        )
    }

    fun remove(link: String) {
        mReadRecordExecutor?.remove(link,
            object : SimpleListener {
                override fun onResult() {
                    if (isAttach) baseView.removeReadRecordSuccess(link)
                }
            },
            object : SimpleListener {
                override fun onResult() {
                    if (isAttach) baseView.removeReadRecordFailed()
                }
            }
        )
    }

    fun removeAll() {
        mReadRecordExecutor?.removeAll(
            object : SimpleListener {
                override fun onResult() {
                    if (isAttach) baseView.removeAllReadRecordSuccess()
                }
            },
            object : SimpleListener {
                override fun onResult() {
                    if (isAttach) baseView.removeAllReadRecordFailed()
                }
            }
        )
    }
}